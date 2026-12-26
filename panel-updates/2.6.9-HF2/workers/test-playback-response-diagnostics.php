<?php
declare(strict_types=1);
$deps=dirname(__DIR__,2).'/2.6.9-HF1/services';
require_once $deps.'/HostManagement.php';
require_once $deps.'/StreamCompatibility.php';
require_once __DIR__.'/../services/PlaybackResponseDiagnostics.php';
$checks=0;
$check=static function(bool $ok,string $label)use(&$checks):void{if(!$ok)throw new RuntimeException('FAIL: '.$label);$checks++;};
$check(StreamCompatibility::redirect('http://host.example:80/live/u/p/1.ts','https://host.example/live/u/p/1.ts')!==null,'same-host HTTPS upgrade');
$check(StreamCompatibility::redirect('http://host.example:80/live/u/p/1.ts','https://cdn.example/live/u/p/1.ts')===null,'cross-host redirect rejected');
$check(StreamCompatibility::redirect('https://host.example/live/u/p/1.ts','http://host.example/live/u/p/1.ts')===null,'HTTPS downgrade rejected');
$check(StreamCompatibility::redirect('http://host.example/live/u/p/1.ts','https://host.example:8443/live/u/p/1.ts')===null,'unapproved port rejected');
foreach([['live','../1','ts'],['movie','1','exe'],['news','1','mp4'],['series','x/y','mp4']] as [$kind,$id,$ext]){
    try{PlaybackResponseDiagnostics::validateInput('u','p',$kind,$id,$ext);$check(false,'invalid probe input rejected');}
    catch(InvalidArgumentException $e){$check(true,'invalid probe input rejected');}
}
echo "HF2 playback diagnostics policy tests passed: {$checks} checks.\n";
