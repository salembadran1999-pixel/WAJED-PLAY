<?php
declare(strict_types=1);

final class HostProbeBusy extends RuntimeException {}
final class HostProbeRecent extends RuntimeException {}
/** File locks use the physical database directory, shared by CLI and IIS. No DB write transaction during network calls. */
final class HostProbeLock {
    public static function databaseDirectory(PDO $db):?string {
        foreach($db->query('PRAGMA database_list')->fetchAll(PDO::FETCH_ASSOC) as $row){
            if($row['name']==='main' && (string)$row['file']!=='')return dirname((string)$row['file']);
        }
        return null; // in-memory SQLite fixture: not shared with other processes
    }
    public static function acquire(string $path) {
        $fp=@fopen($path,'c');
        if($fp===false)throw new RuntimeException('تعذر فتح قفل المراقبة');
        if(!flock($fp,LOCK_EX|LOCK_NB)){fclose($fp);throw new HostProbeBusy('الاختبار جارٍ بالفعل، حاول لاحقاً');}
        return $fp;
    }
    public static function release($fp):void {flock($fp,LOCK_UN);fclose($fp);}
    public static function forHost(PDO $db,int $id,callable $work):mixed {
        if($id<1)throw new InvalidArgumentException('هوست غير صالح');
        $dir=self::databaseDirectory($db);
        if($dir===null)return $work();
        $fp=self::acquire($dir.'/wajed-probe-'.$id.'.lock');
        try{return $work();}finally{self::release($fp);}
    }
    /** Acquire in a fixed order, including both legacy locks. */
    public static function allWorkers(string $dir):array {
        $locks=[];
        try{
            foreach(['host-monitor.lock','wajed-smart-host-monitor.lock','wajed-unified-host-engine.lock'] as $name)$locks[]=self::acquire($dir.'/'.$name);
            return $locks;
        }catch(Throwable $e){foreach(array_reverse($locks) as $fp)self::release($fp);throw $e;}
    }
}
