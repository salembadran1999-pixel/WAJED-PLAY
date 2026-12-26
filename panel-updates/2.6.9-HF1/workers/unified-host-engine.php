<?php
declare(strict_types=1);
if(PHP_SAPI!=='cli'){http_response_code(403);exit;}
$root=dirname(__DIR__);
require_once $root.'/services/UnifiedHostRuntime.php';
require_once $root.'/services/UnifiedHostEngine.php';

/** Exit 0 complete, 1 execution error, 2 partial diagnostics, 3 guard denial, 75 lock contention. */
function unifiedMain(string $root,array $argv):int {
    $dbPath=$root.'/database/wajed.sqlite';
    $guardDir=PHP_OS_FAMILY==='Windows'?rtrim((string)getenv('ProgramData'),'\\/').'/WAJED/monitor':'/var/lib/wajed/monitor';
    $mode=in_array('--diagnose',$argv,true)?'diagnose':(in_array('--check',$argv,true)?'check':'run');
    $runtime=new UnifiedHostRuntime($guardDir,$mode,bin2hex(random_bytes(6)));
    $stage='startup';$locks=[];
    try{
        if(!$runtime->emit($stage,'started',['php'=>PHP_VERSION,'platform'=>PHP_OS_FAMILY]))throw new UnifiedHostFault('log_unavailable','log');
        if(!is_file($dbPath)||filesize($dbPath)===0)throw new UnifiedHostFault('database_missing_or_empty','database');
        foreach(['pdo_sqlite','curl'] as $ext)if(!extension_loaded($ext))throw new UnifiedHostFault('php_extension_missing',$ext);
        foreach(['HostHealthService','HostIncidentService','HostBulkFailoverService','HostDiagnostics'] as $name){
            if(!is_file($root.'/services/'.$name.'.php'))throw new UnifiedHostFault('required_service_missing');
        }
        // Never open a writable SQLite connection before SHADOW guard succeeds.
        if($mode!=='check'){
            $stage='locks';$runtime->emit($stage,'started');
            $locks=HostProbeLock::allWorkers(dirname($dbPath),4);
            $runtime->emit($stage,'ok');
        }
        $stage='guard';
        if($mode==='run'&&!UnifiedHostEngine::guardStatus(dirname($dbPath),'checking'))$runtime->emit('guard_status','warning',['reason'=>'status_file_unavailable']);
        $runtime->emit($stage,'started');
        $guard=UnifiedHostEngine::guardResult($guardDir.'/guard.php',$dbPath);
        if($guard['reason']!=='guard_ok'){
            if($mode==='run')UnifiedHostEngine::guardStatus(dirname($dbPath),'blocked');
            $runtime->emit($stage,'blocked',$guard);return 3;
        }
        if($mode==='run'&&!UnifiedHostEngine::guardStatus(dirname($dbPath),'ok'))$runtime->emit('guard_status','warning',['reason'=>'status_file_unavailable']);
        $runtime->emit($stage,'ok',$guard);
        $stage='database';$runtime->emit($stage,'started');
        // Explicit UTF-8/native path passed unchanged. Busy timeout applies to SQLite writes only.
        $db=new PDO('sqlite:'.$dbPath,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
        $db->exec('PRAGMA foreign_keys=ON');$db->exec('PRAGMA busy_timeout=5000');
        $q=$db->query('SELECT sqlite_version()');$sqlite=(string)$q->fetchColumn();$q->closeCursor();
        $runtime->emit($stage,'ok',['sqlite'=>preg_match('/^\d+\.\d+\.\d+$/D',$sqlite)?$sqlite:'unknown']);
        $stage='schema';$runtime->emit($stage,'started');UnifiedHostRuntime::verifySchema($db);$runtime->emit($stage,'ok');
        $stage='services';$runtime->emit($stage,'started');
        if(!is_file($root.'/config/features.php'))throw new UnifiedHostFault('required_config_missing','features.php');
        require_once $root.'/services/HostHealthService.php';
        require_once $root.'/services/HostIncidentService.php';
        require_once $root.'/services/HostBulkFailoverService.php';
        require_once $root.'/services/HostDiagnostics.php';
        foreach([[HostHealthService::class,'refresh'],[HostIncidentService::class,'refresh'],[HostBulkFailoverService::class,'apply'],[HostDiagnostics::class,'monitor']] as $method)if(!is_callable($method))throw new UnifiedHostFault('service_contract_mismatch');
        $runtime->emit($stage,'ok');
        if($mode!=='check'){
            // No rows or schema changed by this reservation; catches access / SQLite locks early.
            $stage='write_reservation';$runtime->emit($stage,'started');UnifiedHostRuntime::retry(static fn()=>UnifiedHostRuntime::reserve($db));$runtime->emit($stage,'ok');
        }
        if($mode!=='run'){$runtime->emit('finished','ok',['monitoring_stages_executed'=>false]);return 0;}
        $stage='bookkeeping';$runtime->emit($stage,'started');
        $report=static function(string $name,string $status,array $extra)use(&$stage,$runtime):void{$stage=$name;$runtime->emit($name,$status,$extra);};
        $stats=UnifiedHostEngine::run($db,
            static fn()=>HostHealthService::refresh($db),
            static fn()=>HostIncidentService::refresh($db),
            static fn()=>HostBulkFailoverService::apply($db),
            static function()use($db,$runtime):array{
                HostDiagnostics::monitor($db,static function(int $id,Throwable $e)use($runtime):void{$runtime->emit('diagnostics','host_error',['host_id'=>$id]+UnifiedHostRuntime::failure($e));});
                return HostDiagnostics::heartbeat($db)??['state'=>'partial','processed'=>0];
            },$report);
        $runtime->emit('finished',$stats['state'],$stats);
        return !$stats['routing_ok']?1:(!$stats['diagnostics_ok']?2:0);
    }catch(HostProbeBusy $e){$runtime->emit($stage,'deferred',UnifiedHostRuntime::failure($e));return 75;}
    catch(Throwable $e){$runtime->emit($stage,'error',UnifiedHostRuntime::failure($e));return UnifiedHostRuntime::isBusy($e)&&in_array($stage,['startup','locks','guard','database','schema','services','write_reservation'],true)?75:1;}
    finally{foreach(array_reverse($locks) as $fp)HostProbeLock::release($fp);}
}
exit(unifiedMain($root,$argv));
