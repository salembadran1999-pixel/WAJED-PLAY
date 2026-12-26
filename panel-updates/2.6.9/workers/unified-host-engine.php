<?php
declare(strict_types=1);
if(PHP_SAPI!=='cli'){http_response_code(403);exit;}
require_once __DIR__.'/../services/UnifiedHostEngine.php';

$root=dirname(__DIR__);
$dbPath=$root.'/database/wajed.sqlite';
$guard=PHP_OS_FAMILY==='Windows'
    ? rtrim((string)getenv('ProgramData'),'\\/').'/WAJED/monitor/guard.php'
    : '/var/lib/wajed/monitor/guard.php';
$check=in_array('--check',$argv,true);
if(!is_file($dbPath)||filesize($dbPath)===0){fwrite(STDERR,"Existing panel DB missing or empty.\n");exit(1);}
if(!extension_loaded('pdo_sqlite')||!extension_loaded('curl')){fwrite(STDERR,"PHP CLI SQLite and cURL required.\n");exit(1);}
foreach(['HostHealthService','HostIncidentService','HostBulkFailoverService','HostDiagnostics'] as $name){
    if(!is_file($root.'/services/'.$name.'.php')){fwrite(STDERR,"Required service missing: ".$name."\n");exit(1);}
}
$locks=[];
try{
    // Do not change any SQLite data before the original SHADOW guard passes.
    if(!$check)$locks=HostProbeLock::allWorkers(dirname($dbPath));
    if(!$check)UnifiedHostEngine::guardStatus(dirname($dbPath),'checking');
    if(!UnifiedHostEngine::guard($guard,$dbPath)){
        if(!$check)UnifiedHostEngine::guardStatus(dirname($dbPath),'blocked');
        fwrite(STDERR,"BLOCKED: SHADOW guard failed or missing. No monitoring stages executed.\n");exit(1);
    }
    if(!$check)UnifiedHostEngine::guardStatus(dirname($dbPath),'ok');
    $db=new PDO('sqlite:'.$dbPath,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
    $db->exec('PRAGMA foreign_keys=ON');$db->exec('PRAGMA busy_timeout=5000');
    // Read-only preflight of existing dependencies; no migration of routing or accounts.
    foreach(['hosts','packages','package_hosts','device_sessions','host_connection_reports','host_country_health','host_isp_health','host_incidents','host_failover_events'] as $table){
        $q=$db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?");$q->execute([$table]);
        if(!$q->fetchColumn()){fwrite(STDERR,"Required table missing: ".$table."\n");exit(1);}
    }
    require_once $root.'/services/HostHealthService.php';
    require_once $root.'/services/HostIncidentService.php';
    require_once $root.'/services/HostBulkFailoverService.php';
    require_once $root.'/services/HostDiagnostics.php';
    if($check){echo "Preflight OK: SHADOW guard, existing database and services.\n";exit(0);}
    $stats=UnifiedHostEngine::run($db,
        static fn()=>HostHealthService::refresh($db),
        static fn()=>HostIncidentService::refresh($db),
        static fn()=>HostBulkFailoverService::apply($db),
        static function()use($db):array{HostDiagnostics::monitor($db);return HostDiagnostics::heartbeat($db)??['state'=>'partial','processed'=>0];});
    echo 'WAJED Unified Host Engine: '.json_encode($stats,JSON_THROW_ON_ERROR)."\n";
    exit($stats['state']==='ok'?0:1);
}catch(HostProbeBusy $e){echo "SKIP: another host monitoring worker is running.\n";exit(75);}
catch(Throwable $e){fwrite(STDERR,"Unified host worker failed. Check panel status, PHP CLI, SQLite access, and task permissions.\n");exit(1);}
finally{foreach(array_reverse($locks) as $fp)HostProbeLock::release($fp);}
