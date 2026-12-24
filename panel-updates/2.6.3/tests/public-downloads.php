<?php
declare(strict_types=1);
require_once __DIR__.'/../services/PublicDownloads.php';
function check(bool $ok,string $msg):void{if(!$ok)throw new RuntimeException($msg);}
$root=dirname(__DIR__);
@mkdir($root.'/database',0700,true);@mkdir($root.'/storage/app-updates',0700,true);
$db= new PDO('sqlite:'.$root.'/database/wajed.sqlite',null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
$db->exec('CREATE TABLE panel_settings(setting_key TEXT PRIMARY KEY,setting_value TEXT,updated_at TEXT DEFAULT CURRENT_TIMESTAMP)');
$db->exec('CREATE TABLE app_releases(id INTEGER PRIMARY KEY,version_name TEXT,version_code INTEGER,package_name TEXT,file_name TEXT,file_size INTEGER,sha256 TEXT,activated_at TEXT,status TEXT)');
$files=[];
foreach([1,2,3] as $i){
    $name=str_repeat(dechex($i),40).'.apk';$bytes=str_repeat((string)$i,1024);
    file_put_contents($root.'/storage/app-updates/'.$name,$bytes);
    $q=$db->prepare('INSERT INTO app_releases VALUES(?,?,?,?,?,?,?,?,?)');
    $q->execute([$i,'1.'.$i,$i,PublicDownloads::PACKAGES[0],$name,strlen($bytes),hash('sha256',$bytes),'2026-12-24',$i===1?'active':'draft']);
}
check(!PublicDownloads::settings($db)['enabled'],'private by default');
check(PublicDownloads::release($db,PublicDownloads::PACKAGES[0])['id']===1,'active only');
try{PublicDownloads::save($db,true,PublicDownloads::PACKAGES[1],'');throw new LogicException('enabled unavailable package');}catch(RuntimeException $e){}
PublicDownloads::save($db,true,PublicDownloads::PACKAGES[0],'12345');
check(PublicDownloads::settings($db)['enabled'],'public enable');
$db->exec("UPDATE app_releases SET status='disabled' WHERE id=1");
$db->exec("UPDATE app_releases SET status='active' WHERE id=2");
check(PublicDownloads::release($db,PublicDownloads::PACKAGES[0])['id']===2,'new active follows automatically');
check(PublicDownloads::range('bytes=3-7',1024)===[3,7],'range');
check(PublicDownloads::range('bytes=-10',1024)===[1014,1023],'suffix');
check(PublicDownloads::range('bytes=1024-',1024)===false,'invalid range');
check(PublicDownloads::range('bytes=0-1,5-6',1024)===false,'multi-range');
check(PublicDownloads::file(['file_name'=>'../private.apk','sha256'=>str_repeat('a',64)])===null,'traversal blocked');
PublicDownloads::initStats($db);PublicDownloads::increment($db,2);
check((int)PublicDownloads::stats($db)['today']===1,'count');
PublicDownloads::save($db,false,PublicDownloads::PACKAGES[0],'12345');
check(!PublicDownloads::settings($db)['enabled'],'stop');
PublicDownloads::save($db,true,PublicDownloads::PACKAGES[0],'12345');
echo "Public download unit tests passed.\n";
