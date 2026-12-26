<?php
declare(strict_types=1);
// No real database, network, or production guard is used.
function check(bool $ok,string $label):void{if(!$ok)throw new RuntimeException($label);}
$base=dirname(__DIR__);$fixture=dirname($base).'/2.6.9/tests/fixtures';$temp=sys_get_temp_dir().'/wajed-unified-test-'.bin2hex(random_bytes(6));
mkdir($temp,0700);mkdir($temp.'/services');mkdir($temp.'/config');mkdir($temp.'/database');
function removeTree(string $p):void{foreach(array_diff(scandir($p),['.','..']) as $n){$f=$p.'/'.$n;if(is_dir($f))removeTree($f);else unlink($f);}rmdir($p);}
try {
    foreach(glob($fixture.'/services/*.php') as $f)copy($f,$temp.'/services/'.basename($f));
    foreach(['HostProbeLock','UnifiedHostRuntime','UnifiedHostEngine','HostDiagnostics'] as $name)copy($base.'/services/'.$name.'.php',$temp.'/services/'.$name.'.php');
    foreach(['HostManagement','StreamCompatibility','VerificationReports'] as $name)copy(dirname($base).'/2.6.8/services/'.$name.'.php',$temp.'/services/'.$name.'.php');
    copy($fixture.'/config/features.php',$temp.'/config/features.php');
    require_once $temp.'/services/UnifiedHostEngine.php';
    require_once $temp.'/services/HostDiagnostics.php';
    require_once $temp.'/services/HostHealthService.php';
    require_once $temp.'/services/HostIncidentService.php';
    require_once $temp.'/services/HostBulkFailoverService.php';
    $path=$temp.'/database/wajed.sqlite';
    $db=new PDO('sqlite:'.$path,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
    $db->exec('PRAGMA foreign_keys=ON');$db->exec('PRAGMA busy_timeout=1000');
    $db->exec(file_get_contents($fixture.'/schema.sql'));
    UnifiedHostRuntime::verifySchema($db);
    UnifiedHostRuntime::reserve($db);
    check((int)$db->query("SELECT COUNT(*) FROM sqlite_master WHERE name='wajed_unified_runs'")->fetchColumn()===0,'diagnose does not create schema');
    $bad=new PDO('sqlite::memory:',null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
    $bad->exec('CREATE TABLE hosts(id INTEGER PRIMARY KEY)');
    try{UnifiedHostRuntime::verifySchema($bad);throw new LogicException('invalid schema accepted');}catch(UnifiedHostFault $e){$f=UnifiedHostRuntime::failure($e);check($f['reason']==='sqlite_missing_column'&&$f['object']==='hosts.name','missing column safe diagnosis');}
    unset($bad);
    $runtime=new UnifiedHostRuntime($temp,'diagnose','fixture');
    $failure=UnifiedHostRuntime::failure(new RuntimeException('DO_NOT_LOG_SECRET password=example'));
    check($runtime->emit('startup','error',$failure),'safe file logger works');
    check(!str_contains((string)file_get_contents($temp.'/unified-engine-hf1.log'),'DO_NOT_LOG_SECRET'),'no raw exception message');
    $openFailure=null;try{HostProbeLock::acquire($temp.'/missing/host-monitor.lock');}catch(HostProbeOpenFailure $e){$openFailure=UnifiedHostRuntime::failure($e);}
    check($openFailure['reason']==='lock_open_failed'&&$openFailure['object']==='host-monitor.lock','open failure distinct from contention');
    $db->exec('CREATE TABLE extra_canary(id INTEGER PRIMARY KEY)');
    // Guard: both acceptance and denial, hash-independent exit contract, missing fails closed.
    file_put_contents($temp.'/guard-ok.php','<?php exit(is_file($argv[1])?0:1);');
    file_put_contents($temp.'/guard-deny.php','<?php exit(1);');
    check(UnifiedHostEngine::guard($temp.'/guard-ok.php',$path),'guard success');
    check(!UnifiedHostEngine::guard($temp.'/guard-deny.php',$path),'guard deny');
    check(UnifiedHostEngine::guardResult($temp.'/guard-deny.php',$path)['reason']==='guard_rejected','detailed guard denial');
    check(!UnifiedHostEngine::guard($temp.'/missing.php',$path),'missing guard denies');
    UnifiedHostEngine::guardStatus($temp.'/database','blocked');
    check(UnifiedHostEngine::readGuard($temp.'/database')['state']==='blocked','guard failure recorded outside DB');
    check((int)$db->query("SELECT COUNT(*) FROM sqlite_master WHERE name='wajed_unified_runs'")->fetchColumn()===0,'guard status does not mutate DB');
    UnifiedHostEngine::guardStatus($temp.'/database','ok');
    check(UnifiedHostEngine::readGuard($temp.'/database')['state']==='ok','guard status update');
    // Shared locks with both original worker names. Contention releases previously acquired locks.
    $legacy=HostProbeLock::acquire($temp.'/database/wajed-smart-host-monitor.lock');
    try{HostProbeLock::allWorkers($temp.'/database');throw new LogicException('legacy lock conflict accepted');}catch(HostProbeBusy $e){}
    $free=HostProbeLock::acquire($temp.'/database/host-monitor.lock');HostProbeLock::release($free);
    HostProbeLock::release($legacy);
    $locks=HostProbeLock::allWorkers($temp.'/database');
    try{HostProbeLock::acquire($temp.'/database/host-monitor.lock');throw new LogicException('overlap accepted');}catch(HostProbeBusy $e){}
    foreach(array_reverse($locks) as $fp)HostProbeLock::release($fp);
    // DNS retries only temporary failure, never an address policy rejection.
    $n=0;$dns=HostDiagnostics::dnsWithRetry(static function()use(&$n){$n++;return ['state'=>$n===1?'curl_6':'ok','ms'=>1,'ip'=>$n===1?null:'8.8.8.8'];});
    check($n===2&&$dns['state']==='ok'&&count($dns['attempts'])===2,'bounded retry resolves');
    $n=0;$dns=HostDiagnostics::dnsWithRetry(static function()use(&$n){$n++;return ['state'=>'private_address','ms'=>1,'ip'=>null];});
    check($n===1&&$dns['state']==='private_address','private IP not retried');
    $n=0;$dns=HostDiagnostics::dnsWithRetry(static function()use(&$n){$n++;return ['state'=>'curl_6','ms'=>1,'ip'=>null];});check($n===2&&$dns['state']==='curl_6','retry capped');
    // Synthetic source and fallback; private loopback addresses guarantee no HTTP request from VPS.
    $db->exec("INSERT INTO hosts(id,name,base_url,status,priority) VALUES(1,'Source','http://127.0.0.1','active',1),(2,'Fallback','http://127.0.0.2','active',2)");
    $db->exec("INSERT INTO packages(id,name,code_hash,status) VALUES(1,'Fixture A','fake1','active'),(2,'Fixture B','fake2','active'),(3,'Fixture C','fake3','active'),(4,'Fixture D','fake4','active')");
    $db->exec("INSERT INTO package_hosts(package_id,host_id) VALUES(1,1),(1,2),(2,1),(2,2),(3,1),(3,2),(4,1),(4,2)");
    $db->exec("INSERT INTO host_routing_settings(id,enabled,network_failover_enabled,client_failover_enabled,network_min_customers,routing_mode) VALUES(1,1,1,0,2,'SHADOW')");
    $db->exec("INSERT INTO panel_settings(setting_key,setting_value) VALUES('feature_WAJED_ENABLE_SMART_ROUTING','1'),('feature_WAJED_ENABLE_CONNECTION_REPORTS','1')");
    $db->exec("INSERT INTO device_sessions(installation_id,package_id,host_id,country_code,isp_asn,status,last_seen_at) VALUES('fake-a',1,1,'EG',100,'active',CURRENT_TIMESTAMP),('fake-b',2,1,'EG',200,'active',CURRENT_TIMESTAMP),('fake-c',3,1,'EG',100,'active',CURRENT_TIMESTAMP),('fake-d',4,1,'EG',200,'active',CURRENT_TIMESTAMP)");
    $db->exec("INSERT INTO host_connection_reports(host_id,installation_id,country_code,isp_asn,result,check_type,error_type,latency_ms) VALUES(1,'fake-a','EG',100,'failure','playback','dns',null),(1,'fake-b','EG',200,'failure','playback','dns',null),(2,'fake-a','EG',100,'success','playback',null,100),(2,'fake-b','EG',200,'success','playback',null,100),(1,'fake-c','EG',100,'failure','playback','dns',null),(1,'fake-d','EG',200,'failure','playback','dns',null),(2,'fake-c','EG',100,'success','playback',null,100),(2,'fake-d','EG',200,'success','playback',null,100)");
    $fp=HostProbeLock::acquire($temp.'/database/wajed-probe-1.lock');
    try{HostDiagnostics::run($db,1);throw new LogicException('parallel same host accepted');}catch(HostProbeBusy $e){}
    try{HostDiagnostics::testAccount($db,1,'fixture','fixture',true);throw new LogicException('parallel account test accepted');}catch(HostProbeBusy $e){}
    HostProbeLock::release($fp);
    $ticket=VerificationReports::issue($db,1,1,'http://127.0.0.1','fake1');
    check(VerificationReports::accept($db,['ticket'=>$ticket,'auth'=>'ok','catalogue'=>'loaded','reason'=>'none']),'fixture report accepted');
    StreamCompatibility::saveDirect($db,1,true);
    HostDiagnostics::ensure($db);$db->exec("ALTER TABLE wajed_host_probe ADD COLUMN extra_note TEXT DEFAULT 'compatible'");
    $cycle=UnifiedHostEngine::run($db,static fn()=>HostHealthService::refresh($db),static fn()=>HostIncidentService::refresh($db),static fn()=>HostBulkFailoverService::apply($db),static function()use($db){HostDiagnostics::monitor($db);return HostDiagnostics::heartbeat($db);});
    check($cycle['state']==='ok'&&$cycle['routing_ok']&&$cycle['diagnostics_ok']&&$cycle['processed']===2,'real legacy services and diagnostic cycle complete');
    check((int)$db->query("SELECT COUNT(*) FROM host_incidents WHERE status='open' AND host_id=1")->fetchColumn()>0,'real incident detected');
    check((int)$db->query("SELECT COUNT(*) FROM host_routing_shadow_decisions")->fetchColumn()>0,'legacy SHADOW proposed alternative');
    check((int)$db->query('SELECT COUNT(*) FROM device_sessions WHERE host_id=1')->fetchColumn()===4,'SHADOW no assignment moved');
    check((int)$db->query('SELECT COUNT(*) FROM host_failover_events')->fetchColumn()===0,'no real failover in SHADOW');
    check($db->query('SELECT routing_mode FROM host_routing_settings')->fetchColumn()==='SHADOW','mode preserved');
    check(StreamCompatibility::directEnabled($db,1),'direct settings preserved');
    check(VerificationReports::last($db,1,'http://127.0.0.1')['auth']==='ok','device report preserved');
    check((int)$db->query('SELECT COUNT(*) FROM host_connection_reports')->fetchColumn()===8,'playback reports preserved');
    check(HostDiagnostics::last($db,1,'http://127.0.0.1')['report']['dns']['state']==='private_address','no network to private host');
    check(HostDiagnostics::monitor($db)===0,'fresh probes not repeated');
    try{HostDiagnostics::run($db,1,true);throw new LogicException('cooldown ignored');}catch(HostProbeRecent $e){}
    $called=[];$cycle=UnifiedHostEngine::run($db,static function()use(&$called){$called[]='health';throw new RuntimeException('fixture failure');},static function()use(&$called){$called[]='incidents';},static function()use(&$called){$called[]='failover';return [];},static function()use(&$called){$called[]='diagnostics';return ['state'=>'ok','processed'=>0];});
    check($cycle['state']==='partial'&&!$cycle['routing_ok']&&$cycle['diagnostics_ok']&&$called===['health','diagnostics'],'dependency failure skips routing; independent diagnostics continue');
    check(count(UnifiedHostEngine::recent($db))===2,'runs persisted');
    check(count(UnifiedHostEngine::events($db))===10,'stage log persisted');
    $errors=array_values(array_filter(UnifiedHostEngine::events($db),static fn($e)=>$e['state']==='error'));
    check(json_decode($errors[0]['detail'],true)['reason']==='php_exception','failure classification persisted');
    check(!str_contains($errors[0]['detail'],'fixture failure'),'stage exception text not persisted');
    // Account cache cooldown: second call fails without network or undefined variable warning.
    HostDiagnostics::testAccount($db,1,'fixture','fixture',true);
    set_error_handler(static function($severity,$message){throw new ErrorException($message,0,$severity);});
    try{HostDiagnostics::testAccount($db,1,'fixture','fixture',true);throw new LogicException('account cooldown ignored');}catch(RuntimeException $e){check(str_contains($e->getMessage(),'15'),'account cooldown fixed');}finally{restore_error_handler();}
    $second=new PDO('sqlite:'.$path,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);$second->exec('PRAGMA busy_timeout=1');$second->exec('BEGIN IMMEDIATE');
    $db->exec('PRAGMA busy_timeout=1');
    try{UnifiedHostRuntime::reserve($db);throw new LogicException('write lock conflict accepted');}catch(PDOException $e){check(UnifiedHostRuntime::isBusy($e),'SQLite contention classified');}
    $second->exec('ROLLBACK');unset($second);UnifiedHostRuntime::reserve($db);
    check((int)$db->query('SELECT COUNT(*) FROM extra_canary')->fetchColumn()===0,'reservation left data unchanged');
    echo "HF1 tests passed (schema, guard, log redaction, lock errors, write reservation, legacy SHADOW, cooldown, explicit columns, partial result).\n";
}finally{unset($db);removeTree($temp);}
