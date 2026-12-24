<?php
declare(strict_types=1);

/** One global, public presentation state; no subscription or credentials are exposed. */
final class PanelServiceStatus {
    public const MODES = ['normal','maintenance','update'];
    private const KEY = 'app_service_status_v1';

    public static function read(PDO $db, ?int $now = null): array {
        $now = $now ?? time();
        $q=$db->prepare('SELECT setting_value FROM panel_settings WHERE setting_key=?');
        $q->execute([self::KEY]);
        $raw=$q->fetchColumn();
        if ($raw===false || $raw==='') return self::normal($now);
        $data=json_decode((string)$raw,true,8,JSON_THROW_ON_ERROR);
        if (!is_array($data)) throw new RuntimeException('Invalid service status');
        $mode=(string)($data['mode']??'normal');
        $until=(int)($data['ends_at']??0);
        if ($mode==='normal' || $until<=$now || (int)($data['starts_at']??0)>$now) return self::normal($now);
        if (!in_array($mode,self::MODES,true)) throw new RuntimeException('Invalid service mode');
        return ['mode'=>$mode,'message'=>(string)($data['message']??''),'ends_at'=>$until,'server_time'=>$now];
    }
    public static function scheduled(PDO $db):?array {
        $q=$db->prepare('SELECT setting_value FROM panel_settings WHERE setting_key=?');$q->execute([self::KEY]);
        $d=json_decode((string)$q->fetchColumn(),true);
        return is_array($d)&&($d['mode']??'normal')!=='normal'&&(int)($d['starts_at']??0)>time()?$d:null;
    }
    private static function normal(int $now):array {
        return ['mode'=>'normal','message'=>'','ends_at'=>0,'server_time'=>$now];
    }
    /** Stop immediately and cancel any future scheduled start, without reading old data. */
    public static function stop(PDO $db):void {
        self::persist($db,['mode'=>'normal','message'=>'','starts_at'=>0,'ends_at'=>0]);
    }
    public static function save(PDO $db,string $mode,string $message,int $minutes, int $start=0):void {
        if(!in_array($mode,self::MODES,true))throw new InvalidArgumentException('Invalid mode');
        if($mode==='normal'){self::stop($db);return;}
        if($minutes<1||$minutes>10080)throw new InvalidArgumentException('Invalid duration');
        $message=trim($message);
        if(!preg_match('//u',$message)||strlen($message)>1200||mb_strlen($message,'UTF-8')>240)throw new InvalidArgumentException('Invalid message');
        if($start===0)$start=time();
        if($start<time()-60||$start>time()+365*86400)throw new InvalidArgumentException('Invalid start');
        self::persist($db,['mode'=>$mode,'message'=>$message,'starts_at'=>$start,'ends_at'=>$start+$minutes*60]);
    }
    private static function persist(PDO $db,array $data):void {
        // Single setting, single atomic write: no mixed mode/end-time snapshot.
        $q=$db->prepare('INSERT INTO panel_settings(setting_key,setting_value) VALUES(?,?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP');
        if(!$q->execute([self::KEY,json_encode($data,JSON_UNESCAPED_UNICODE|JSON_THROW_ON_ERROR)]))throw new RuntimeException('Unable to save service status');
    }
}
