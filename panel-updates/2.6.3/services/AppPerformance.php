<?php
declare(strict_types=1);
final class AppPerformance {
    static function schema(PDO $db):void {
        $db->exec("CREATE TABLE IF NOT EXISTS wx_app_device (installation_id TEXT PRIMARY KEY, seen INTEGER NOT NULL, version TEXT NOT NULL, model TEXT NOT NULL, android INTEGER NOT NULL, tv INTEGER NOT NULL);
        CREATE TABLE IF NOT EXISTS wx_app_event (id INTEGER PRIMARY KEY AUTOINCREMENT, installation_id TEXT NOT NULL, at INTEGER NOT NULL, event TEXT NOT NULL, kind TEXT NOT NULL, error INTEGER NOT NULL, startup_ms INTEGER NOT NULL, first_frame_ms INTEGER NOT NULL, buffer_count INTEGER NOT NULL, buffer_ms INTEGER NOT NULL);
        CREATE INDEX IF NOT EXISTS wx_app_event_at ON wx_app_event(at);
        CREATE INDEX IF NOT EXISTS wx_app_event_device ON wx_app_event(installation_id,event,at)");
    }
    static function cleanText($s,int $max):string{return is_string($s)?substr(preg_replace('/[\x00-\x1F\x7F]/','',$s)??'',0,$max):'';}
    static function number(array $v,string $k,int $max):int{return is_int($v[$k]??null)?max(0,min($max,$v[$k])):0;}
    static function record(PDO $db,string $device,array $v):void {
        $event=$v['event']??'';
        if(!in_array($event,['heartbeat','startup','playback_error','playback_summary'],true))throw new InvalidArgumentException();
        $now=time();$kind=in_array($v['kind']??'',['LIVE','MOVIE','EPISODE'],true)?$v['kind']:'';
        self::schema($db);
        $db->beginTransaction();try{
            $db->prepare('INSERT INTO wx_app_device VALUES(?,?,?,?,?,?) ON CONFLICT(installation_id) DO UPDATE SET seen=excluded.seen,version=excluded.version,model=excluded.model,android=excluded.android,tv=excluded.tv')->execute([$device,$now,self::cleanText($v['version']??'',32),self::cleanText($v['model']??'',80),self::number($v,'android',100),!empty($v['tv'])?1:0]);
            if($event!=='heartbeat'){
                $q=$db->prepare('SELECT 1 FROM wx_app_event WHERE installation_id=? AND event=? AND at>? LIMIT 1');$q->execute([$device,$event,$now-5]);
                if(!$q->fetchColumn())$db->prepare('INSERT INTO wx_app_event(installation_id,at,event,kind,error,startup_ms,first_frame_ms,buffer_count,buffer_ms) VALUES(?,?,?,?,?,?,?,?,?)')->execute([$device,$now,$event,$kind,self::number($v,'error',1000000),self::number($v,'startup_ms',600000),self::number($v,'first_frame_ms',600000),self::number($v,'buffer_count',10000),self::number($v,'buffer_ms',86400000)]);
            }
            // Retain 14 days; amortize cleanup without a separate scheduled task.
            if(random_int(1,200)===1){$db->prepare('DELETE FROM wx_app_event WHERE at<?')->execute([$now-14*86400]);$db->prepare('DELETE FROM wx_app_device WHERE seen<?')->execute([$now-14*86400]);}
            $db->commit();
        }catch(Throwable $e){$db->rollBack();throw $e;}
    }
}
