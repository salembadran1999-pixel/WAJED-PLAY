<?php
declare(strict_types=1);
require_once dirname(__DIR__).'/services/HostDiagnostics.php';
function check(bool $ok,string $label):void{if(!$ok)throw new RuntimeException($label);}
$db=new PDO('sqlite::memory:',null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
$db->exec('PRAGMA foreign_keys=ON');
$db->exec("CREATE TABLE hosts(id INTEGER PRIMARY KEY,base_url TEXT,status TEXT);CREATE TABLE packages(id INTEGER PRIMARY KEY,status TEXT,expires_at TEXT,code_hash TEXT);CREATE TABLE package_hosts(package_id INTEGER,host_id INTEGER,is_enabled INTEGER);INSERT INTO hosts VALUES(1,'https://example.com','active');INSERT INTO packages VALUES(1,'active','','hash');INSERT INTO package_hosts VALUES(1,1,1)");
$issue=fn()=>VerificationReports::issue($db,1,1,'https://example.com','hash');
$report=fn($t,$auth='ok',$catalogue='loaded')=>['ticket'=>$t,'auth'=>$auth,'catalogue'=>$catalogue,'reason'=>'none'];
$t=$issue();check(strlen($t)===64,'random ticket');check($db->query('SELECT token_hash FROM wajed_verify_ticket')->fetchColumn()===hash('sha256',$t),'hashed receipt only');
check(!VerificationReports::accept($db,$report($t,'failed','loaded')),'invalid state');
check(VerificationReports::accept($db,$report($t)),'accept valid report');check(!VerificationReports::accept($db,$report($t)),'prevent replay');
check(VerificationReports::last($db,1,'https://example.com')['auth']==='ok','stored success');
$old=$issue();$new=$issue();
check(VerificationReports::accept($db,$report($new,'failed','not_checked')),'failed report accepted');
check(VerificationReports::accept($db,$report($old)),'older report consumed');
check(VerificationReports::last($db,1,'https://example.com')['auth']==='failed','older report does not override newer');
check(VerificationReports::last($db,1,'https://example.com')['last_ok_at']!==null,'preserves prior successful result');
$t=$issue();$db->exec("UPDATE hosts SET base_url='https://other.example'");check(!VerificationReports::accept($db,$report($t)),'url changed');$db->exec("UPDATE hosts SET base_url='https://example.com'");
$t=$issue();$db->exec("UPDATE packages SET status='disabled'");check(!VerificationReports::accept($db,$report($t)),'disabled subscription refused');$db->exec("UPDATE packages SET status='active'");
$t=$issue();$db->exec("UPDATE package_hosts SET is_enabled=0");check(!VerificationReports::accept($db,$report($t)),'disabled assignment refused');$db->exec("UPDATE package_hosts SET is_enabled=1");
$t=$issue();$db->exec("UPDATE packages SET code_hash='changed'");check(!VerificationReports::accept($db,$report($t)),'changed activation code refused');$db->exec("UPDATE packages SET code_hash='hash'");
$t=$issue();$db->exec('UPDATE wajed_verify_ticket SET expires_at=1');check(!VerificationReports::accept($db,$report($t)),'expired ticket refused');
check(VerificationReports::last($db,1,'https://other.example')===null,'report not shared between urls');
check($db->query('SELECT status FROM packages')->fetchColumn()==='active','diagnostics did not change subscription');
check(HostDiagnostics::probe('http://127.0.0.1',[],true)['dns']['state']==='private_address','no private probe');
try{HostDiagnostics::testAccount($db,1,'','',false);throw new LogicException('empty credentials accepted');}catch(RuntimeException $e){}
$db->exec("UPDATE hosts SET base_url='http://127.0.0.1'");
try{HostDiagnostics::testAccount($db,1,'test','test',false);throw new LogicException('insecure HTTP without consent accepted');}catch(RuntimeException $e){}
HostDiagnostics::testAccount($db,1,'test','test',true);$a=HostDiagnostics::lastAccount($db,1,'http://127.0.0.1');
check($a['report']['state']==='private_address'&&!$a['report']['account_ok'],'private test blocked');
check(HostDiagnostics::monitor($db)===1,'monitor processed private rejection without network');
check(HostDiagnostics::heartbeat($db)['state']==='ok','monitor heartbeat');
check(HostDiagnostics::last($db,1,'http://127.0.0.1')['report']['source']==='worker','monitor source');
echo "Smart host diagnostics tests OK\n";
