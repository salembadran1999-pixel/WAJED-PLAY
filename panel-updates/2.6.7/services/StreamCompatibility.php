<?php
declare(strict_types=1);
/** Per-host options are additive, and absent settings retain ordinary Xtream behavior. */
final class StreamCompatibility {
    public const USER_AGENT='WAJED-PLAY BY SALEM BADRAN';
    public static function defaults():array {return ['api'=>'auto','live_style'=>'auto','live_extension'=>'auto'];}
    public static function validate(array $values):array {
        $allowed=['api'=>['auto','player_api.php','panel_api.php'],'live_style'=>['auto','standard','legacy','legacy_extension','extensionless'],'live_extension'=>['auto','ts','m3u8']];
        $out=[];
        foreach($allowed as $key=>$choices){$value=$values[$key]??'auto';if(!is_string($value)||!in_array($value,$choices,true))throw new InvalidArgumentException('إعداد غير صالح');$out[$key]=$value;}
        return $out;
    }
    public static function get(PDO $db,int $id):array {
        try{$q=$db->prepare('SELECT api,live_style,live_extension FROM wajed_stream_compat WHERE host_id=?');$q->execute([$id]);$r=$q->fetch(PDO::FETCH_ASSOC);return $r?self::validate($r):self::defaults();}
        catch(PDOException $e){return self::defaults();}
    }
    public static function save(PDO $db,int $id,array $values):void {
        $p=self::validate($values);$q=$db->prepare('SELECT 1 FROM hosts WHERE id=?');$q->execute([$id]);if(!$q->fetchColumn())throw new InvalidArgumentException('الهوست غير موجود');
        $db->exec("CREATE TABLE IF NOT EXISTS wajed_stream_compat(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,api TEXT NOT NULL,live_style TEXT NOT NULL,live_extension TEXT NOT NULL,updated_at TEXT NOT NULL)");
        $db->prepare("INSERT INTO wajed_stream_compat VALUES(?,?,?,?,CURRENT_TIMESTAMP) ON CONFLICT(host_id) DO UPDATE SET api=excluded.api,live_style=excluded.live_style,live_extension=excluded.live_extension,updated_at=CURRENT_TIMESTAMP")->execute([$id,$p['api'],$p['live_style'],$p['live_extension']]);
    }
    /** Direct device authentication is an explicit provider-approved opt-in; default off. */
    public static function directEnabled(PDO $db,int $id):bool {
        try {$q=$db->prepare('SELECT enabled FROM wajed_direct_host WHERE host_id=?');$q->execute([$id]);return (int)$q->fetchColumn()===1;}
        catch(PDOException $e){return false;}
    }
    public static function saveDirect(PDO $db,int $id,bool $enabled):void {
        $q=$db->prepare('SELECT 1 FROM hosts WHERE id=?');$q->execute([$id]);if(!$q->fetchColumn())throw new InvalidArgumentException('Unknown host');
        $db->exec("CREATE TABLE IF NOT EXISTS wajed_direct_host(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,enabled INTEGER NOT NULL CHECK(enabled IN (0,1)))");
        $db->prepare("INSERT INTO wajed_direct_host VALUES(?,?) ON CONFLICT(host_id) DO UPDATE SET enabled=excluded.enabled")->execute([$id,(int)$enabled]);
    }
    /** Older apps cannot receive an unverified host. Never switch modes on a 403 automatically. */
    public static function directMode(bool $enabled,mixed $clientCapability):bool {
        return $enabled && $clientCapability === true;
    }
    public static function ensureDiagnostics(PDO $db):void {
        $db->exec("CREATE TABLE IF NOT EXISTS wajed_stream_check(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,result TEXT NOT NULL,checked_at INTEGER NOT NULL)");
    }
    public static function record(PDO $db,int $id,string $result):void {
        try{$q=$db->prepare("INSERT INTO wajed_stream_check(host_id,result,checked_at) VALUES(?,?,?) ON CONFLICT(host_id) DO UPDATE SET result=excluded.result,checked_at=excluded.checked_at WHERE result<>excluded.result OR checked_at<excluded.checked_at-60");$q->execute([$id,$result,time()]);}
        catch(PDOException $e){/* Diagnostic storage must never block normal activation. */}
    }
    public static function lastCheck(PDO $db,int $id):?array {
        try{$q=$db->prepare('SELECT result,checked_at FROM wajed_stream_check WHERE host_id=?');$q->execute([$id]);$row=$q->fetch(PDO::FETCH_ASSOC);return $row?:null;}catch(PDOException $e){return null;}
    }
    public static function base(string $raw):?string {
        $v=rtrim(trim($raw),'/');$p=parse_url($v);
        if(!is_array($p)||!in_array(strtolower($p['scheme']??''),['http','https'],true)||empty($p['host'])||isset($p['user'])||isset($p['pass'])||isset($p['query'])||isset($p['fragment'])||preg_match('/[\x00-\x20\\\\]/',$v))return null;
        return preg_replace('~/(?:player_api|panel_api|get|xmltv)\.php$~i','',$v);
    }
    /** Only same-origin redirects or same-host HTTPS upgrades. Never forward credentials to a new host. */
    public static function redirect(string $from,string $location):?string {
        if($location===''||strlen($location)>2048||preg_match('/[\x00-\x20\\\\]/',$location)||str_starts_with($location,'//'))return null;
        $a=parse_url($from);if(!is_array($a))return null;
        $origin=$a['scheme'].'://'.$a['host'].(isset($a['port'])?':'.$a['port']:'');
        if(str_starts_with($location,'/'))$target=$origin.$location;
        elseif(str_starts_with($location,'?'))$target=$origin.($a['path']??'/').$location;
        elseif(preg_match('~^https?://~i',$location))$target=$location;
        elseif(!str_contains($location,':'))$target=$origin.rtrim(dirname($a['path']??'/'),'/').'/'.$location;
        else return null;
        $b=parse_url($target);if(!is_array($b)||isset($b['user'])||isset($b['pass'])||isset($b['fragment'])||strtolower($a['host']??'')!==strtolower($b['host']??''))return null;
        $as=strtolower($a['scheme']??'');$bs=strtolower($b['scheme']??'');$ap=$a['port']??($as==='https'?443:80);$bp=$b['port']??($bs==='https'?443:80);
        if(!($as===$bs&&$ap===$bp)&&!($as==='http'&&$bs==='https'&&($ap===$bp||($ap===80&&$bp===443))))return null;
        if(!isset($b['query'])&&isset($a['query']))$target.='?'.$a['query'];
        return $target;
    }
    /** Strict authorization: never treat a denied or expired account as compatible. */
    public static function authorized(string $body):bool {
        $clean=trim($body);if(str_starts_with($clean,"\xEF\xBB\xBF"))$clean=trim(substr($clean,3));
        $response=json_decode($clean,true);if(!is_array($response))return false;
        $u=$response['user_info']??($response['data']['user_info']??null);if(!is_array($u))return false;
        $auth=$u['auth']??$response['auth']??null;
        $status=strtolower(trim((string)($u['status']??'')));
        if(!in_array($auth,[1,'1',true,'true'],true)||!in_array($status,['active','trial'],true))return false;
        $exp=$u['exp_date']??null;
        return !(is_numeric($exp)&&(float)$exp>=1000000000&&(float)$exp<=9999999999&&(float)$exp<=time());
    }
    /** Bounded API GET. No TLS bypass, cross-host redirects, cookies or password logging. */
    public static function authenticate(string $base,string $user,string $pass,array $profile,?float $requestDeadline=null):array {
        $base=self::base($base);if($base===null)return [false,'invalid_host',''];
        if(!function_exists('curl_init'))return [false,'curl_missing',''];
        $profile=self::validate($profile);$routes=$profile['api']==='auto'?['player_api.php','panel_api.php']:[$profile['api']];
        $deadline=min(microtime(true)+12,$requestDeadline??INF);
        foreach($routes as $route){
            $url=$base.'/'.$route.'?'.http_build_query(['username'=>$user,'password'=>$pass],'','&',PHP_QUERY_RFC3986);
            for($hop=0;$hop<3;$hop++){
                $remaining=(int)ceil($deadline-microtime(true));if($remaining<=0)return [false,'timeout',''];
                $body='';$location='';$curl=curl_init($url);
                curl_setopt_array($curl,[CURLOPT_RETURNTRANSFER=>false,CURLOPT_FOLLOWLOCATION=>false,CURLOPT_CONNECTTIMEOUT=>min(6,$remaining),CURLOPT_TIMEOUT=>$remaining,CURLOPT_SSL_VERIFYPEER=>true,CURLOPT_SSL_VERIFYHOST=>2,CURLOPT_USERAGENT=>self::USER_AGENT,CURLOPT_HTTPHEADER=>['Accept: application/json, */*;q=0.8'],CURLOPT_ENCODING=>'',CURLOPT_PROTOCOLS=>CURLPROTO_HTTP|CURLPROTO_HTTPS,
                    CURLOPT_HEADERFUNCTION=>static function($ch,string $line)use(&$location):int{if(stripos($line,'Location:')===0)$location=trim(substr($line,9));return strlen($line);},
                    CURLOPT_WRITEFUNCTION=>static function($ch,string $chunk)use(&$body):int{if(strlen($body)+strlen($chunk)>1048576)return 0;$body.=$chunk;return strlen($chunk);}]);
                $ok=curl_exec($curl);$status=(int)curl_getinfo($curl,CURLINFO_RESPONSE_CODE);$err=curl_errno($curl);curl_close($curl);
                if(!$ok)return [false,'curl_'.$err,''];
                if(in_array($status,[301,302,303,307,308],true)){
                    $target=self::redirect($url,$location);if($target===null||$hop===2)return [false,'redirect_rejected',''];$url=$target;continue;
                }
                if(in_array($status,[404,405,410],true))break;
                if($status<200||$status>=300)return [false,'http_'.$status,''];
                return self::authorized($body)?[true,'ok',$route]:[false,'account_or_response_rejected',''];
            }
        }
        return [false,'api_not_found',''];
    }
}
