<?php
declare(strict_types=1);
if(PHP_SAPI!=='cli'){http_response_code(404);exit;}
require_once dirname(__DIR__).'/services/StreamCompatibility.php';
function check($ok,string $label):void{if(!$ok)throw new RuntimeException($label);}
$base='http://example.test/iptv/player_api.php?username=u&password=p';
check(StreamCompatibility::redirect($base,'https://example.test/iptv/player_api.php')==='https://example.test/iptv/player_api.php?username=u&password=p','HTTPS upgrade');
check(StreamCompatibility::redirect($base,'https://other.test/player_api.php')===null,'foreign host');
check(StreamCompatibility::redirect('https://example.test/api','http://example.test/api')===null,'downgrade');
check(StreamCompatibility::redirect($base,'http://example.test:8080/api')===null,'foreign port');
check(StreamCompatibility::authorized('{"user_info":{"auth":"1","status":" Active "}}'),'valid auth');
check(!StreamCompatibility::authorized('{"user_info":{"auth":0,"status":"Active"}}'),'denied auth');
check(!StreamCompatibility::authorized('{"user_info":{"auth":1,"status":"Expired"}}'),'expired status');
check(!StreamCompatibility::authorized('{"user_info":{"auth":1,"status":"Active","exp_date":"1000000000"}}'),'expired date');
$db=new PDO('sqlite::memory:');$db->setAttribute(PDO::ATTR_ERRMODE,PDO::ERRMODE_EXCEPTION);$db->exec('PRAGMA foreign_keys=ON');$db->exec('CREATE TABLE hosts(id INTEGER PRIMARY KEY)');$db->exec('INSERT INTO hosts VALUES(1)');
check(StreamCompatibility::get($db,1)===StreamCompatibility::defaults(),'no existing settings');
StreamCompatibility::save($db,1,['api'=>'panel_api.php','live_style'=>'legacy_extension','live_extension'=>'m3u8']);
check(StreamCompatibility::get($db,1)['api']==='panel_api.php','stored settings');
check(!StreamCompatibility::directEnabled($db,1),'default direct off');
check(!StreamCompatibility::directMode(false,true),'no opt-in');
check(!StreamCompatibility::directMode(true,null),'older app rejected');
check(!StreamCompatibility::directMode(true,'true'),'capability requires boolean');
check(StreamCompatibility::directMode(true,true),'explicit direct capability');
StreamCompatibility::saveDirect($db,1,true);
check(StreamCompatibility::directEnabled($db,1),'admin opt-in persists');
StreamCompatibility::saveDirect($db,1,false);
check(!StreamCompatibility::directEnabled($db,1),'admin can revoke direct mode');
StreamCompatibility::saveDirect($db,1,true);
$db->exec('DELETE FROM hosts WHERE id=1');check(StreamCompatibility::get($db,1)===StreamCompatibility::defaults(),'foreign key cleanup');
check(!StreamCompatibility::directEnabled($db,1),'direct cleanup');
echo "Stream compatibility tests OK\n";
