<?php
declare(strict_types=1);
require_once __DIR__.'/HostProbeLock.php';
require_once __DIR__.'/UnifiedHostRuntime.php';

/** Orchestrates the original routing services and independent diagnostics. */
final class UnifiedHostEngine {
    public static function guard(string $guard,string $dbPath,int $timeout=20):bool {
        return self::guardResult($guard,$dbPath,$timeout)['reason']==='guard_ok';
    }
    public static function guardResult(string $guard,string $dbPath,int $timeout=20):array {
        if(!is_file($guard)||!is_readable($guard))return ['reason'=>'guard_missing_or_unreadable'];
        if(!function_exists('proc_open'))return ['reason'=>'guard_proc_open_disabled'];
        $null=PHP_OS_FAMILY==='Windows'?'NUL':'/dev/null';
        // Same original guard, same database argument, no shell and no upstream output logged.
        $proc=@proc_open([PHP_BINARY,$guard,$dbPath],[0=>['file',$null,'r'],1=>['file',$null,'w'],2=>['file',$null,'w']],$pipes,null,null,['bypass_shell'=>true]);
        if(!is_resource($proc))return ['reason'=>'guard_spawn_failed'];
        $deadline=microtime(true)+$timeout;$exit=-1;$timedOut=false;$closed=-1;
        try{
            do {
                $status=proc_get_status($proc);
                if(!$status['running']){$exit=(int)$status['exitcode'];break;}
                if(microtime(true)>=$deadline){$timedOut=true;@proc_terminate($proc);break;}
                usleep(100000);
            }while(true);
        }finally{$closed=proc_close($proc);}
        if($timedOut)return ['reason'=>'guard_timeout'];
        if($exit<0)$exit=$closed;
        return ['reason'=>$exit===0?'guard_ok':'guard_rejected','guard_exit'=>$exit];
    }
    /** Windows-safe update of a status-only file. Failure to publish is not a guard rejection. */
    public static function guardStatus(string $dir,string $state):bool {
        if(!in_array($state,['checking','ok','blocked'],true))return false;
        $fp=@fopen($dir.'/wajed-unified-guard.json','c+b');
        if($fp===false)return false;
        try{
            if(!@flock($fp,LOCK_EX|LOCK_NB))return false;
            $json=json_encode(['state'=>$state,'checked_at'=>time()],JSON_THROW_ON_ERROR);
            return @ftruncate($fp,0)&&@rewind($fp)&&@fwrite($fp,$json)===strlen($json)&&@fflush($fp);
        }finally{@flock($fp,LOCK_UN);fclose($fp);}
    }
    public static function readGuard(string $dir):?array {
        $fp=@fopen($dir.'/wajed-unified-guard.json','rb');if($fp===false)return null;
        try{
            if(!@flock($fp,LOCK_SH|LOCK_NB))return null;
            $bytes=stream_get_contents($fp,4097);if($bytes===false||strlen($bytes)>4096)return null;
            $data=json_decode($bytes,true);
            return is_array($data)&&in_array($data['state']??null,['checking','ok','blocked'],true)&&is_int($data['checked_at']??null)?$data:null;
        }finally{@flock($fp,LOCK_UN);fclose($fp);}
    }
    private static function write(PDO $db,string $sql,array $args=[]):void {
        UnifiedHostRuntime::retry(static function()use($db,$sql,$args):void{
            $stmt=$db->prepare($sql);$stmt->execute($args);$stmt->closeCursor();
        });
    }
    public static function ensure(PDO $db):void {
        self::write($db,"CREATE TABLE IF NOT EXISTS wajed_unified_runs(id INTEGER PRIMARY KEY AUTOINCREMENT,started_at INTEGER NOT NULL,completed_at INTEGER,state TEXT NOT NULL,current_stage TEXT NOT NULL,diagnostics_count INTEGER NOT NULL DEFAULT 0,routing_checked INTEGER NOT NULL DEFAULT 0,routing_moved INTEGER NOT NULL DEFAULT 0,routing_waiting INTEGER NOT NULL DEFAULT 0,routing_errors INTEGER NOT NULL DEFAULT 0)");
        self::write($db,"CREATE TABLE IF NOT EXISTS wajed_unified_events(id INTEGER PRIMARY KEY AUTOINCREMENT,run_id INTEGER NOT NULL REFERENCES wajed_unified_runs(id) ON DELETE CASCADE,stage TEXT NOT NULL,state TEXT NOT NULL,started_at INTEGER NOT NULL,completed_at INTEGER,detail TEXT NOT NULL DEFAULT '')");
        self::write($db,'CREATE INDEX IF NOT EXISTS wajed_unified_events_run ON wajed_unified_events(run_id,id)');
    }
    private static function prune(PDO $db):void {
        // Only our own tables; never delete existing application or routing data.
        self::write($db,'DELETE FROM wajed_unified_events WHERE run_id NOT IN (SELECT id FROM wajed_unified_runs ORDER BY id DESC LIMIT 200)');
        self::write($db,'DELETE FROM wajed_unified_runs WHERE id NOT IN (SELECT id FROM wajed_unified_runs ORDER BY id DESC LIMIT 200)');
    }
    private static function step(PDO $db,int $run,string $stage,callable $work,?callable $report=null):array {
        if($report)$report($stage,'started',[]);
        self::write($db,'UPDATE wajed_unified_runs SET current_stage=? WHERE id=?',[$stage,$run]);
        self::write($db,"INSERT INTO wajed_unified_events(run_id,stage,state,started_at) VALUES(?,?,'running',?)",[$run,$stage,time()]);
        $event=(int)$db->lastInsertId();$value=null;
        try{
            $value=$work();$state='ok';$detail='';
            if($stage==='failover'){
                $stats=is_array($value)?$value:[];
                $state=(int)($stats['errors']??0)>0?'error':'ok';
                $detail=json_encode(array_intersect_key(array_map('intval',array_intersect_key($stats,array_flip(['checked','moved','waiting','skipped','incidents','errors']))),array_flip(['checked','moved','waiting','skipped','incidents','errors'])),JSON_THROW_ON_ERROR);
            }elseif($stage==='diagnostics'){
                $state=($value['state']??'partial')==='ok'?'ok':'partial';
                $detail=json_encode(['processed'=>(int)($value['processed']??0)],JSON_THROW_ON_ERROR);
            }
        }catch(Throwable $e){
            if($db->inTransaction())$db->rollBack();
            $state='error';$value=null;
            $failure=UnifiedHostRuntime::failure($e);$detail=json_encode($failure,JSON_THROW_ON_ERROR);
            if($report)$report($stage,'error',$failure);
        }
        self::write($db,'UPDATE wajed_unified_events SET state=?,completed_at=?,detail=? WHERE id=?',[$state,time(),$detail,$event]);
        if($report)$report($stage,$state,['result'=>($detail===''?'ok':(json_decode($detail,true)??'unknown'))]);
        return ['state'=>$state,'value'=>$value];
    }
    private static function skipped(PDO $db,int $run,string $stage):void {
        self::write($db,"INSERT INTO wajed_unified_events(run_id,stage,state,started_at,completed_at,detail) VALUES(?,?,'skipped',?,?,'dependency_failed')",[$run,$stage,time(),time()]);
    }
    /** Caller holds all worker locks and has run SHADOW guard successfully. */
    public static function run(PDO $db,callable $health,callable $incidents,callable $failover,callable $diagnostics,?callable $report=null):array {
        self::ensure($db);
        // Old interrupted runs never masquerade as currently running.
        self::write($db,"UPDATE wajed_unified_runs SET state='interrupted',current_stage='finished',completed_at=strftime('%s','now') WHERE state='running'");
        self::write($db,"UPDATE wajed_unified_events SET state='interrupted',completed_at=strftime('%s','now') WHERE state='running'");
        self::write($db,"INSERT INTO wajed_unified_runs(started_at,state,current_stage) VALUES(?,'running','guard')",[time()]);
        $run=(int)$db->lastInsertId();
        self::write($db,"INSERT INTO wajed_unified_events(run_id,stage,state,started_at,completed_at) VALUES(?,'guard','ok',?,?)",[$run,time(),time()]);
        self::prune($db);
        // Keep dependency order. A failed stage cannot trigger failover using stale data.
        $h=self::step($db,$run,'health',$health,$report);
        $i=['state'=>'skipped'];$f=['state'=>'skipped','value'=>[]];
        if($h['state']==='ok')$i=self::step($db,$run,'incidents',$incidents,$report);else {self::skipped($db,$run,'incidents');if($report)$report('incidents','skipped',['reason'=>'dependency_failed']);}
        if($i['state']==='ok')$f=self::step($db,$run,'failover',$failover,$report);else {self::skipped($db,$run,'failover');if($report)$report('failover','skipped',['reason'=>'dependency_failed']);}
        // VPS diagnostics are never input to failover; separate evidence.
        $d=self::step($db,$run,'diagnostics',$diagnostics,$report);
        $state=$h['state']==='ok'&&$i['state']==='ok'&&$f['state']==='ok'&&$d['state']==='ok'?'ok':'partial';
        $stats=is_array($f['value']??null)?$f['value']:[];
        $count=(int)($d['value']['processed']??0);
        self::write($db,"UPDATE wajed_unified_runs SET completed_at=?,state=?,current_stage='finished',diagnostics_count=?,routing_checked=?,routing_moved=?,routing_waiting=?,routing_errors=? WHERE id=?",[time(),$state,$count,(int)($stats['checked']??0),(int)($stats['moved']??0),(int)($stats['waiting']??0),(int)($stats['errors']??0),$run]);
        return ['state'=>$state,'routing_ok'=>$h['state']==='ok'&&$i['state']==='ok'&&$f['state']==='ok','diagnostics_ok'=>$d['state']==='ok','processed'=>$count,'checked'=>(int)($stats['checked']??0),'moved'=>(int)($stats['moved']??0),'waiting'=>(int)($stats['waiting']??0)];
    }
    public static function recent(PDO $db):array {
        try{return $db->query('SELECT * FROM wajed_unified_runs ORDER BY id DESC LIMIT 20')->fetchAll(PDO::FETCH_ASSOC);}catch(PDOException $e){return [];}
    }
    public static function events(PDO $db):array {
        try{return $db->query('SELECT e.* FROM wajed_unified_events e ORDER BY id DESC LIMIT 60')->fetchAll(PDO::FETCH_ASSOC);}catch(PDOException $e){return [];}
    }
}
