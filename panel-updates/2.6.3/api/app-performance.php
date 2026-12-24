<?php
declare(strict_types=1);
require_once __DIR__.'/../services/AdminAuth.php';
require_once __DIR__.'/../services/DeviceAuthService.php';
require_once __DIR__.'/../services/AppPerformance.php';
header('Content-Type: application/json; charset=utf-8');header('Cache-Control: no-store');header('X-Content-Type-Options: nosniff');
function wxp(int $code,bool $ok):never{http_response_code($code);echo json_encode(['ok'=>$ok]);exit;}
if(($_SERVER['REQUEST_METHOD']??'')!=='POST')wxp(405,false);
try{
    $db=AdminAuth::database();$token=DeviceAuthService::bearerToken();$device=$token?DeviceAuthService::authenticate($db,$token):null;
    if(!$device)wxp(401,false);
    $q=$db->prepare("SELECT 1 FROM packages WHERE id=? AND status='active' AND (expires_at IS NULL OR expires_at='' OR expires_at>CURRENT_TIMESTAMP)");$q->execute([$device['package_id']]);if(!$q->fetchColumn())wxp(403,false);
    $raw=file_get_contents('php://input',false,null,0,4097);
    if(!$raw||strlen($raw)>4096)wxp(400,false);
    $v=json_decode($raw,true,8,JSON_THROW_ON_ERROR);if(!is_array($v))wxp(400,false);
    AppPerformance::record($db,(string)$device['installation_id'],$v);wxp(200,true);
}catch(InvalidArgumentException|JsonException $e){wxp(400,false);}catch(Throwable $e){wxp(503,false);}
