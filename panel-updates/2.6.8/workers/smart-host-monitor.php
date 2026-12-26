<?php
declare(strict_types=1);
if(PHP_SAPI!=='cli'){http_response_code(404);exit;}
require_once __DIR__.'/../services/HostDiagnostics.php';
$path=__DIR__.'/../database/wajed.sqlite';
if(!is_file($path)){fwrite(STDERR,"Existing panel DB not found\n");exit(1);}
$lock=fopen(dirname($path).'/wajed-smart-host-monitor.lock','c');
if(!$lock){fwrite(STDERR,"Cannot open monitor lock\n");exit(1);}
if(!flock($lock,LOCK_EX|LOCK_NB)){fclose($lock);exit(0);}
try{$db=new PDO('sqlite:'.$path,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);$db->exec('PRAGMA busy_timeout=5000');$db->exec('PRAGMA foreign_keys=ON');echo 'WAJED monitor: '.HostDiagnostics::monitor($db)." host(s) checked\n";}
catch(Throwable $e){fwrite(STDERR,"WAJED monitor failed; check PHP CLI, SQLite and permissions.\n");exit(1);}
finally{flock($lock,LOCK_UN);fclose($lock);}
