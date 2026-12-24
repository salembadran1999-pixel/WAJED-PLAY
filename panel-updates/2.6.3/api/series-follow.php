<?php
declare(strict_types=1);
require_once __DIR__.'/../services/AdminAuth.php';
require_once __DIR__.'/../services/DeviceAuthService.php';
require_once __DIR__.'/../services/ExperienceJobs.php';
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');
function wx_reply(int $code,array $data):never{http_response_code($code);echo json_encode($data,JSON_UNESCAPED_UNICODE);exit;}
if(($_SERVER['REQUEST_METHOD']??'')!=='POST')wx_reply(405,['ok'=>false]);
try{
    $db=AdminAuth::database();$token=DeviceAuthService::bearerToken();$device=$token?DeviceAuthService::authenticate($db,$token):null;
    if(!$device)wx_reply(401,['ok'=>false]);
    $q=$db->prepare("SELECT 1 FROM packages WHERE id=? AND status='active' AND (expires_at IS NULL OR expires_at='' OR expires_at>CURRENT_TIMESTAMP)");$q->execute([$device['package_id']]);if(!$q->fetchColumn())wx_reply(403,['ok'=>false]);
    $raw=file_get_contents('php://input',false,null,0,2049);if(!$raw||strlen($raw)>2048)wx_reply(400,['ok'=>false]);
    $v=json_decode($raw,true,8,JSON_THROW_ON_ERROR);$source=$v['source']??'';$id=$v['series_id']??'';$action=$v['action']??'';
    if($action==='list'){
        ExperienceJobs::schema($db);
        // Return identifiers only; the app intersects them with its current entitled catalogue.
        $q=$db->prepare('SELECT source,series_id FROM wx_follows WHERE installation_id=? LIMIT 100');
        $q->execute([$device['installation_id']]);wx_reply(200,['ok'=>true,'items'=>$q->fetchAll(PDO::FETCH_ASSOC)]);
    }
    if(!is_string($source)||!preg_match('/^[a-f0-9]{64}$/D',$source)||!is_string($id)||!preg_match('/^[0-9]{1,20}$/D',$id)||!in_array($action,['status','follow','unfollow'],true))wx_reply(400,['ok'=>false]);
    ExperienceJobs::schema($db);$key=hash('sha256',$source.'|tv|'.$id);
    $q=$db->prepare("SELECT title FROM xi_items WHERE id=? AND source=? AND kind='tv' AND active=1");$q->execute([$key,$source]);$name=$q->fetchColumn();
    if(!$name)wx_reply(200,['ok'=>true,'available'=>false,'following'=>false]);
    $deviceId=$device['installation_id'];
    $db->beginTransaction();
    if($action==='follow'){
        $q=$db->prepare('SELECT COUNT(*) FROM wx_follows WHERE installation_id=?');$q->execute([$deviceId]);if((int)$q->fetchColumn()>=100){$db->rollBack();wx_reply(409,['ok'=>false]);}
        $db->prepare('INSERT OR IGNORE INTO wx_follow_series(source,series_id,title) VALUES(?,?,?)')->execute([$source,$id,$name]);
        $db->prepare('INSERT OR IGNORE INTO wx_follows(installation_id,source,series_id) VALUES(?,?,?)')->execute([$deviceId,$source,$id]);
    }elseif($action==='unfollow')$db->prepare('DELETE FROM wx_follows WHERE installation_id=? AND source=? AND series_id=?')->execute([$deviceId,$source,$id]);
    $q=$db->prepare('SELECT 1 FROM wx_follows WHERE installation_id=? AND source=? AND series_id=?');$q->execute([$deviceId,$source,$id]);$following=(bool)$q->fetchColumn();$db->commit();
    wx_reply(200,['ok'=>true,'available'=>true,'following'=>$following]);
}catch(Throwable $e){if(isset($db)&&$db->inTransaction())$db->rollBack();wx_reply(503,['ok'=>false]);}
