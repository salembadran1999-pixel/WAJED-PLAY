<?php
declare(strict_types=1);
if(PHP_SAPI!=='cli'){http_response_code(404);exit;}
require_once dirname(__DIR__).'/services/HostDiagnostics.php';
function test(bool $ok,string $label):void {if(!$ok)throw new RuntimeException($label);}
test(HostManagement::normalize(' HTTPS://Example.COM:443/iptv/player_api.php/ ')==='https://example.com/iptv','canonical URL');
test(HostManagement::normalize('http://Example.COM:80/')==='http://example.com','default port');
test(HostManagement::normalize('https://Example.COM:8443/ABC')==='https://example.com:8443/ABC','path and custom port');
test(HostManagement::normalize('https://u:p@example.com')===null,'reject credentials');
test(HostManagement::normalize('http://example.com/?password=x')===null,'reject query');
test(HostManagement::normalize('http://example.com\\evil')===null,'reject backslash');
test(HostManagement::normalize('ftp://example.com')===null,'reject scheme');
$db=new PDO('sqlite::memory:',null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
$db->exec('PRAGMA foreign_keys=ON');
$db->exec("CREATE TABLE hosts(id INTEGER PRIMARY KEY,name TEXT,base_url TEXT UNIQUE,status TEXT DEFAULT 'active',priority INTEGER)");
$db->exec("CREATE TABLE package_hosts(package_id INTEGER,host_id INTEGER REFERENCES hosts(id),priority INTEGER,is_enabled INTEGER,is_primary INTEGER,PRIMARY KEY(package_id,host_id))");
$db->exec('CREATE TABLE packages(id INTEGER PRIMARY KEY)');$db->exec('INSERT INTO packages VALUES(1),(2),(3)');
$id=HostManagement::save($db,0,'Old','http://example.com',1);
$db->exec("UPDATE hosts SET status='disabled' WHERE id=$id");
$db->exec("INSERT INTO package_hosts VALUES(1,$id,1,1,1)");
StreamCompatibility::saveDirect($db,$id,true);
try{HostManagement::save($db,0,'Duplicate','HTTP://EXAMPLE.COM:80/',2);throw new LogicException('duplicate accepted');}
catch(DuplicateHostException $e){test((int)$e->existing['id']===$id,'returns existing host');}
test((int)$db->query('SELECT COUNT(*) FROM hosts')->fetchColumn()===1,'no duplicate inserted');
test($db->query('SELECT status FROM hosts')->fetchColumn()==='disabled','not automatically reactivated');
test((int)$db->query('SELECT COUNT(*) FROM package_hosts')->fetchColumn()===1,'package mapping preserved');
test(StreamCompatibility::directEnabled($db,$id),'direct setting preserved');
$new=HostManagement::save($db,0,'HTTPS','https://example.com',2);
test($new!==$id,'different protocol not merged');
try{HostManagement::save($db,$new,'Conflict','http://example.com/',2);throw new LogicException('edit conflict accepted');}
catch(DuplicateHostException $e){test((int)$e->existing['id']===$id,'edit conflict identifies existing');}
HostManagement::save($db,$id,'Rename','http://example.com',3);
test(StreamCompatibility::directEnabled($db,$id),'edit preserves direct setting');
try{HostManagement::attach($db,2,0,'Ignored','http://example.com/',2);throw new LogicException('disabled host attached');}
catch(RuntimeException $e){test(str_contains($e->getMessage(),'متوقف'),'disabled host not reactivated');}
$db->exec("UPDATE hosts SET status='active' WHERE id=$id");
$link=HostManagement::attach($db,2,0,'Ignored','HTTP://EXAMPLE.COM:80/',2);
test($link['reused']&&(int)$link['host_id']===$id,'reuse on package add');
test((int)$db->query('SELECT COUNT(*) FROM hosts')->fetchColumn()===2,'no new duplicate');
try{HostManagement::attach($db,2,0,'Ignored','http://example.com/',1);throw new LogicException('duplicate link accepted');}
catch(RuntimeException $e){test(str_contains($e->getMessage(),'مرتبط'),'existing link preserved');}
test((int)$db->query("SELECT priority FROM package_hosts WHERE package_id=2")->fetchColumn()===2,'existing priority unchanged');
test(StreamCompatibility::directEnabled($db,$id),'direct setting preserved after linking');
test(!HostDiagnostics::publicIp('127.0.0.1')&&!HostDiagnostics::publicIp('10.0.0.1')&&!HostDiagnostics::publicIp('169.254.169.254')&&!HostDiagnostics::publicIp('::1'),'local/private denied');
test(HostDiagnostics::probe('http://127.0.0.1',[])['dns']['state']==='private_address','no probe to private host');
test(HostManagement::activationLabel('client_auth_required')[1]==='pending','direct is not verified');
test(HostManagement::activationLabel('ok')[1]==='ok','verified activation separate');
test(str_contains(HostManagement::activationLabel('curl_6')[0],'DNS'),'Arabic DNS diagnostic');
test(str_contains(HostDiagnostics::label(['state'=>'http_200','http'=>200,'json'=>true],true),'الحساب غير مختبر'),'HTTP JSON not login success');
HostDiagnostics::ensure($db);
$db->prepare('INSERT INTO wajed_host_probe VALUES(?,?,?,?)')->execute([$id,hash('sha256','http://example.com'),'{"dns":{"state":"ok"}}',time()]);
test(HostDiagnostics::last($db,$id,'http://example.com')!==null,'report persists');
test(HostDiagnostics::last($db,$id,'https://example.com')===null,'stale URL invalidates report');
echo "Host management tests OK\n";
