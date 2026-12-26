<?php
declare(strict_types=1);
function check(bool $value,string $label): void {if(!$value) throw new RuntimeException($label);}
$root=sys_get_temp_dir().'/wajed-hf3-'.bin2hex(random_bytes(6));
mkdir($root.'/services',0700,true);mkdir($root.'/config',0700,true);
try {
    foreach(['ConnectionReportService','PlaybackResponseDiagnostics'] as $name) copy(__DIR__.'/../services/'.$name.'.php',$root.'/services/'.$name.'.php');
    file_put_contents($root.'/services/DeviceAuthService.php','<?php class DeviceAuthService {static function authenticate($db,$token){return $token==="fixture"?["installation_id"=>"fixture","package_id"=>1]:null;}}');
    file_put_contents($root.'/services/GeoIpService.php','<?php class GeoIpService {static function resolve($ip){return ["country_code"=>null,"isp_name"=>null,"isp_asn"=>null];}}');
    file_put_contents($root.'/services/HostSelectionService.php','<?php class HostSelectionService {}');
    file_put_contents($root.'/services/HostManagement.php','<?php class HostManagement {}');
    file_put_contents($root.'/services/StreamCompatibility.php','<?php class StreamCompatibility {const USER_AGENT="WAJED-PLAY BY SALEM BADRAN";}');
    file_put_contents($root.'/config/features.php','<?php return [];');
    require $root.'/services/ConnectionReportService.php';
    require $root.'/services/PlaybackResponseDiagnostics.php';
    $db=new PDO('sqlite::memory:',null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
    $db->exec("CREATE TABLE hosts(id INTEGER PRIMARY KEY,status TEXT);
        CREATE TABLE packages(id INTEGER PRIMARY KEY,status TEXT);
        CREATE TABLE package_hosts(host_id INTEGER,package_id INTEGER,is_enabled INTEGER);
        CREATE TABLE device_sessions(installation_id TEXT PRIMARY KEY,country_code TEXT,isp_name TEXT,isp_asn INTEGER,last_seen_at TEXT);
        CREATE TABLE host_connection_reports(id INTEGER PRIMARY KEY,host_id INTEGER,installation_id TEXT,country_code TEXT,isp_name TEXT,isp_asn INTEGER,result TEXT,check_type TEXT,error_type TEXT,latency_ms INTEGER,created_at TEXT);
        INSERT INTO hosts VALUES(1,'active'); INSERT INTO packages VALUES(1,'active'); INSERT INTO package_hosts VALUES(1,1,1);
        INSERT INTO device_sessions(installation_id) VALUES('fixture');");
    check(PlaybackResponseDiagnostics::last($db,1)===null,'missing optional probe table is safe');
    check(ConnectionReportService::submit($db,'bad',1,'success',null,null,null,'playback','live')['status']===401,'authorization retained');
    check(!$db->query("SELECT 1 FROM sqlite_master WHERE name='wajed_playback_diagnostics'")->fetchColumn(),'no schema write for unauthorized report');
    check(ConnectionReportService::submit($db,'fixture',2,'success',null,null,null,'playback','live')['status']===403,'package authorization retained');
    check(ConnectionReportService::submit($db,'fixture',1,'success',null,null,null,'playback','movie')['status']===201,'typed legacy-compatible report');
    check(ConnectionReportService::playbackSummary($db,1)[0]['media_kind']==='movie','typed summary');
    $db->exec("UPDATE host_connection_reports SET created_at=datetime('now','-10 minutes'); DROP TABLE wajed_playback_diagnostics; CREATE TABLE wajed_playback_diagnostics(broken TEXT);");
    check(ConnectionReportService::submit($db,'fixture',1,'success',null,null,null,'playback','live')['status']===201,'broken optional diagnostics cannot rollback canonical report');
    check((int)$db->query('SELECT COUNT(*) FROM host_connection_reports')->fetchColumn()===2,'canonical reports retained');
    $db->exec("UPDATE host_connection_reports SET created_at=datetime('now','-10 minutes')");
    check(ConnectionReportService::submit($db,'fixture',1,'success')['status']===201,'old client accepted');
    check(ConnectionReportService::submit($db,'fixture',1,'success',null,null,null,'api','series')['status']===400,'invalid API media kind rejected');
    PlaybackResponseDiagnostics::validateInput('fixture','secret','live','123','direct');
    $method=new ReflectionMethod(PlaybackResponseDiagnostics::class,'url');
    check($method->invoke(null,'http://provider.example:8080','fixture','secret','live','123','direct')==='http://provider.example:8080/fixture/secret/123','direct path and port');
    check($method->invoke(null,'http://provider.example:8080','fixture','secret','series','123','mp4')==='http://provider.example:8080/series/fixture/secret/123.mp4','series path');
    echo "HF3 panel regression tests passed\n";
} finally {
    foreach(glob($root.'/services/*') as $f) unlink($f);
    foreach(glob($root.'/config/*') as $f) unlink($f);
    rmdir($root.'/services');rmdir($root.'/config');rmdir($root);
}
