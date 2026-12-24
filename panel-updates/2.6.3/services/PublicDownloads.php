<?php
declare(strict_types=1);
final class PublicDownloads {
    public const URL='https://goldenrq.xyz/golden-host-manager/download.php';
    private const KEY='wajed_public_downloads_v1';
    public const PACKAGES=['com.wajedplay.player','com.wajedplay.player.debug'];
    public static function db():PDO {
        $path=dirname(__DIR__).'/database/wajed.sqlite';
        if(!is_file($path))throw new RuntimeException('Database missing');
        $db=new PDO('sqlite:'.$path,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
        $db->exec('PRAGMA busy_timeout=1500');
        return $db;
    }
    public static function settings(PDO $db):array {
        $q=$db->prepare('SELECT setting_value FROM panel_settings WHERE setting_key=?');
        $q->execute([self::KEY]);$v=json_decode((string)$q->fetchColumn(),true);
        if(!is_array($v))$v=[];
        $package=$v['package']??'com.wajedplay.player';
        $code=(string)($v['code']??'');
        return ['enabled'=>($v['enabled']??false)===true && in_array($package,self::PACKAGES,true),
          'package'=>in_array($package,self::PACKAGES,true)?$package:self::PACKAGES[0],
          'code'=>preg_match('/^[0-9]{4,12}$/D',$code)?$code:''];
    }
    public static function save(PDO $db,bool $enabled,string $package,string $code):void {
        if(!in_array($package,self::PACKAGES,true)||($code!==''&&!preg_match('/^[0-9]{4,12}$/D',$code)))throw new InvalidArgumentException('راجع الحزمة وكود Downloader.');
        if($enabled && !self::release($db,$package))throw new RuntimeException('فعّل إصدارًا صالحًا للحزمة أولاً من تحديثات التطبيق.');
        $q=$db->prepare('INSERT INTO panel_settings(setting_key,setting_value) VALUES(?,?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP');
        $q->execute([self::KEY,json_encode(['enabled'=>$enabled,'package'=>$package,'code'=>$code],JSON_THROW_ON_ERROR)]);
    }
    public static function release(PDO $db,string $package):?array {
        if(!in_array($package,self::PACKAGES,true))return null;
        $q=$db->prepare("SELECT id,version_name,version_code,package_name,file_name,file_size,sha256,activated_at FROM app_releases WHERE status='active' AND package_name=? ORDER BY version_code DESC LIMIT 1");
        $q->execute([$package]);$r=$q->fetch(PDO::FETCH_ASSOC);
        if(!$r||!self::file($r))return null;
        return $r;
    }
    public static function file(array $r,?string $dir=null):?string {
        $name=(string)($r['file_name']??'');
        if(!preg_match('/^[a-f0-9]{40}\.apk$/D',$name)||!preg_match('/^[a-f0-9]{64}$/D',(string)($r['sha256']??'')))return null;
        $dir=realpath($dir??dirname(__DIR__).'/storage/app-updates');
        if($dir===false)return null;
        $path=realpath($dir.DIRECTORY_SEPARATOR.$name);
        if($path===false||dirname($path)!==$dir||!is_file($path)||is_link($dir.DIRECTORY_SEPARATOR.$name)||filesize($path)!==(int)$r['file_size'])return null;
        return $path;
    }
    public static function initStats(PDO $db):void {
        $db->exec('CREATE TABLE IF NOT EXISTS wajed_public_download_daily(day TEXT NOT NULL, release_id INTEGER NOT NULL, starts INTEGER NOT NULL DEFAULT 0,PRIMARY KEY(day,release_id))');
    }
    public static function increment(PDO $db,int $release):void {
        $q=$db->prepare("INSERT INTO wajed_public_download_daily(day,release_id,starts) VALUES(?,?,1) ON CONFLICT(day,release_id) DO UPDATE SET starts=starts+1");
        $q->execute([self::day(),$release]);
    }
    public static function day():string {return (new DateTimeImmutable('now',new DateTimeZone('Africa/Cairo')))->format('Y-m-d');}
    public static function stats(PDO $db):array {
        self::initStats($db);
        $q=$db->prepare('SELECT COALESCE(SUM(starts),0) total, COALESCE(SUM(CASE WHEN day=? THEN starts ELSE 0 END),0) today FROM wajed_public_download_daily');
        $q->execute([self::day()]);return $q->fetch(PDO::FETCH_ASSOC);
    }
    /** False means unsatisfiable; null means an entire response. */
    public static function range(?string $value,int $size):array|false|null {
        if($value===null||$value==='')return null;
        if($size<1||!preg_match('/^bytes=([0-9]{0,15})-([0-9]{0,15})$/D',trim($value),$m)||($m[1]===''&&$m[2]===''))return false;
        if($m[1]===''){$suffix=(int)$m[2];if($suffix===0)return false;return [max(0,$size-$suffix),$size-1];}
        $start=(int)$m[1];$end=$m[2]===''?$size-1:min($size-1,(int)$m[2]);
        return $start>=$size||$start>$end?false:[$start,$end];
    }
}
