<?php
declare(strict_types=1);

final class HostProbeBusy extends RuntimeException {
    public function __construct(string $message='الاختبار جارٍ بالفعل، حاول لاحقاً',public readonly string $slot='host-probe'){parent::__construct($message);}
}
final class HostProbeOpenFailure extends RuntimeException {
    public function __construct(public readonly string $slot){parent::__construct('تعذر فتح قفل المراقبة');}
}
final class HostProbeLockFailure extends RuntimeException {
    public function __construct(public readonly string $slot){parent::__construct('تعذر الحصول على قفل المراقبة');}
}
final class HostProbeRecent extends RuntimeException {}
/** One shared lock per host, and fixed-order locks across the original workers. */
final class HostProbeLock {
    private const WORKERS=['host-monitor.lock','wajed-smart-host-monitor.lock','wajed-unified-host-engine.lock'];
    public static function databaseDirectory(PDO $db):?string {
        $q=$db->query('PRAGMA database_list');$rows=$q->fetchAll(PDO::FETCH_ASSOC);$q->closeCursor();
        foreach($rows as $row)if($row['name']==='main'&&(string)$row['file']!=='')return dirname((string)$row['file']);
        return null;
    }
    private static function slot(string $path):string {
        $name=basename(str_replace('\\','/',$path));return in_array($name,self::WORKERS,true)?$name:'host-probe';
    }
    public static function acquire(string $path) {
        $slot=self::slot($path);$fp=@fopen($path,'c+b');
        if($fp===false)throw new HostProbeOpenFailure($slot);
        $wouldBlock=0;
        if(!@flock($fp,LOCK_EX|LOCK_NB,$wouldBlock)){
            fclose($fp);
            if($wouldBlock)throw new HostProbeBusy('الاختبار جارٍ بالفعل، حاول لاحقاً',$slot);
            // Windows may return false without a valid would-block result. Do not ignore it.
            throw new HostProbeLockFailure($slot);
        }
        return $fp;
    }
    public static function release($fp):void {if(is_resource($fp)){@flock($fp,LOCK_UN);fclose($fp);}}
    public static function forHost(PDO $db,int $id,callable $work):mixed {
        if($id<1)throw new InvalidArgumentException('هوست غير صالح');
        $dir=self::databaseDirectory($db);
        if($dir===null)return $work();
        $fp=self::acquire($dir.'/wajed-probe-'.$id.'.lock');
        try{return $work();}finally{self::release($fp);}
    }
    public static function allWorkers(string $dir,int $attempts=1):array {
        $attempts=max(1,min(5,$attempts));
        for($attempt=1;;$attempt++){
            $locks=[];
            try{
                foreach(self::WORKERS as $name)$locks[]=self::acquire($dir.'/'.$name);
                return $locks;
            }catch(Throwable $e){
                foreach(array_reverse($locks) as $fp)self::release($fp);
                if($attempt>=$attempts||!($e instanceof HostProbeBusy||$e instanceof HostProbeOpenFailure||$e instanceof HostProbeLockFailure))throw $e;
                usleep(300000*$attempt);
            }
        }
    }
}
