<?php
declare(strict_types=1);
require_once __DIR__.'/services/PublicDownloads.php';
header('Cache-Control: no-store, no-transform');
header('X-Content-Type-Options: nosniff');
$method=$_SERVER['REQUEST_METHOD']??'GET';
if(!in_array($method,['GET','HEAD'],true)){header('Allow: GET, HEAD');http_response_code(405);exit;}
try{
    $db=PublicDownloads::db();$s=PublicDownloads::settings($db);
    $r=$s['enabled']?PublicDownloads::release($db,$s['package']):null;
    $path=$r?PublicDownloads::file($r):null;
    if(!$r||!$path){http_response_code(404);exit;}
    // Prevent serving changed/corrupt private files. Existing update authentication is unchanged.
    if(!hash_equals((string)$r['sha256'],(string)hash_file('sha256',$path))){http_response_code(503);exit;}
    $size=(int)$r['file_size'];$etag='"'.$r['sha256'].'"';
    $range=$_SERVER['HTTP_RANGE']??null;
    if(isset($_SERVER['HTTP_IF_RANGE'])&&$_SERVER['HTTP_IF_RANGE']!==$etag)$range=null;
    $bounds=PublicDownloads::range($range,$size);
    header('Accept-Ranges: bytes');header('ETag: '.$etag);
    if($bounds===false){http_response_code(416);header('Content-Range: bytes */'.$size);exit;}
    [$start,$end]=$bounds??[0,$size-1];
    $file=fopen($path,'rb');if(!$file||fseek($file,$start)!==0){http_response_code(503);exit;}
    if($method==='GET'&&$start===0){
        try{PublicDownloads::initStats($db);PublicDownloads::increment($db,(int)$r['id']);}catch(Throwable $e){error_log('WAJED download count: '.get_class($e));}
    }
    unset($db);
    if($bounds!==null){http_response_code(206);header("Content-Range: bytes $start-$end/$size");}
    header('Content-Type: application/vnd.android.package-archive');
    header('Content-Disposition: attachment; filename="WAJED-PLAY-'.(int)$r['version_code'].'.apk"');
    header('Content-Length: '.($end-$start+1));
    if($method==='HEAD'){fclose($file);exit;}
    @set_time_limit(0);@ini_set('zlib.output_compression','0');while(ob_get_level()>0){if(!@ob_end_clean())break;}
    $left=$end-$start+1;
    while($left>0&&!feof($file)&&!connection_aborted()){
        $bytes=fread($file,min(1024*1024,$left));if($bytes===false||$bytes==='')break;
        echo $bytes;$left-=strlen($bytes);flush();
    }
    fclose($file);
}catch(Throwable $e){error_log('WAJED public APK: '.get_class($e));if(!headers_sent())http_response_code(503);}
