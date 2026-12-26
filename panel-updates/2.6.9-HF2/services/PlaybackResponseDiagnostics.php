<?php
declare(strict_types=1);
$deps=__DIR__;
if(!is_file($deps.'/HostManagement.php'))$deps=dirname(__DIR__,2).'/2.6.9-HF1/services';
require_once $deps.'/HostManagement.php';
require_once $deps.'/StreamCompatibility.php';

/** Bounded, credential-redacted media response probe for an explicitly supplied test account. */
final class PlaybackResponseDiagnostics {
    private const UA = StreamCompatibility::USER_AGENT;
    private static function publicIp(string $ip): bool {
        $flags=defined('FILTER_FLAG_GLOBAL_RANGE')?FILTER_FLAG_GLOBAL_RANGE:(FILTER_FLAG_NO_PRIV_RANGE|FILTER_FLAG_NO_RES_RANGE);
        return filter_var($ip,FILTER_VALIDATE_IP,$flags)!==false;
    }
    private static function resolve(string $host): ?string {
        if(filter_var($host,FILTER_VALIDATE_IP)) return self::publicIp($host)?$host:null;
        $rows=@dns_get_record($host,DNS_A|DNS_AAAA)?:[];$ips=[];
        foreach($rows as $row){$ip=$row['ip']??$row['ipv6']??null;if(is_string($ip)&&self::publicIp($ip))$ips[]=$ip;}
        if(!$ips)$ips=array_values(array_filter(@gethostbynamel($host)?:[],[self::class,'publicIp']));
        foreach($ips as $ip) if(!str_contains($ip,':'))return $ip;
        return $ips[0]??null;
    }
    private static function url(string $base,string $user,string $pass,string $kind,string $id,string $ext): string {
        $parts=parse_url($base);$prefix=rtrim((string)($parts['path']??''),'/');
        $path=$prefix.'/'.$kind.'/'.rawurlencode($user).'/'.rawurlencode($pass).'/'.rawurlencode($id).'.'.$ext;
        return $parts['scheme'].'://'.$parts['host'].(isset($parts['port'])?':'.$parts['port']:'').$path;
    }
    private static function fetch(string $url,string $ip): array {
        if(!function_exists('curl_init'))return ['state'=>'curl_missing','http'=>0,'ms'=>0,'bytes'=>0,'content_type'=>''];
        $start=microtime(true);$body='';$location='';$cut=false;$p=parse_url($url);
        $host=trim((string)$p['host'],'[]');$port=$p['port']??(strtolower($p['scheme'])==='https'?443:80);
        $c=curl_init($url);if(!$c)return ['state'=>'curl_init_failed','http'=>0,'ms'=>0,'bytes'=>0,'content_type'=>''];
        try{
            $opts=[CURLOPT_RETURNTRANSFER=>false,CURLOPT_FOLLOWLOCATION=>false,CURLOPT_CONNECTTIMEOUT=>4,CURLOPT_TIMEOUT=>8,
                CURLOPT_SSL_VERIFYPEER=>true,CURLOPT_SSL_VERIFYHOST=>2,CURLOPT_PROXY=>'',CURLOPT_USERAGENT=>self::UA,
                CURLOPT_HTTPHEADER=>['Accept: */*','Range: bytes=0-4095','Cache-Control: no-cache'],
                CURLOPT_HEADERFUNCTION=>static function($ch,string $line)use(&$location):int{if(stripos($line,'Location:')===0)$location=trim(substr($line,9));return strlen($line);},
                CURLOPT_WRITEFUNCTION=>static function($ch,string $chunk)use(&$body,&$cut):int{if(strlen($body)+strlen($chunk)>4096){$cut=true;return 0;}$body.=$chunk;return strlen($chunk);}];
            if(defined('CURLOPT_PROTOCOLS_STR'))$opts[CURLOPT_PROTOCOLS_STR]='HTTP,HTTPS';else $opts[CURLOPT_PROTOCOLS]=CURLPROTO_HTTP|CURLPROTO_HTTPS;
            if(!filter_var($host,FILTER_VALIDATE_IP))$opts[CURLOPT_RESOLVE]=[$host.':'.$port.':'.(str_contains($ip,':')?'['.$ip.']':$ip)];
            curl_setopt_array($c,$opts);@curl_exec($c);$err=curl_errno($c);$http=(int)curl_getinfo($c,CURLINFO_RESPONSE_CODE);
            $type=(string)curl_getinfo($c,CURLINFO_CONTENT_TYPE);$ms=(int)round((microtime(true)-$start)*1000);
            return ['state'=>($err!==0&&!($cut&&$http>0))?'curl_'.$err:($http?'http_'.$http:'no_response'),'http'=>$http,'ms'=>$ms,'bytes'=>strlen($body),
                'content_type'=>substr($type,0,120),'is_hls'=>str_starts_with(ltrim($body),'#EXTM3U'),
                'is_ts'=>strlen($body)>0&&(ord($body[0])===0x47||(strlen($body)>188&&ord($body[188])===0x47)),
                'redirect'=>$location];
        }finally{curl_close($c);}
    }
    public static function ensure(PDO $db):void {
        $db->exec("CREATE TABLE IF NOT EXISTS wajed_playback_probe(host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,probe_key TEXT NOT NULL,media_kind TEXT NOT NULL,report_json TEXT NOT NULL,checked_at INTEGER NOT NULL,PRIMARY KEY(host_id,probe_key))");
    }
    public static function last(PDO $db,int $hostId):?array {
        self::ensure($db);$q=$db->prepare('SELECT media_kind,report_json,checked_at FROM wajed_playback_probe WHERE host_id=? ORDER BY checked_at DESC LIMIT 1');$q->execute([$hostId]);$r=$q->fetch(PDO::FETCH_ASSOC);
        if(!$r)return null;$j=json_decode($r['report_json'],true);return is_array($j)?['media_kind'=>$r['media_kind'],'report'=>$j,'checked_at'=>(int)$r['checked_at']]:null;
    }
    public static function validateInput(string $user,string $pass,string $kind,string $id,string $ext):void {
        if($user===''||$pass===''||strlen($user)>256||strlen($pass)>256)throw new InvalidArgumentException('أدخل حساب اختبار مصرحًا به.');
        if(!in_array($kind,['live','movie','series'],true)||!preg_match('/^[A-Za-z0-9_-]{1,128}$/D',$id)||!in_array($ext,['ts','m3u8','mp4','mkv','avi'],true))throw new InvalidArgumentException('نوع المحتوى أو المعرّف أو الامتداد غير صالح.');
    }
    public static function run(PDO $db,int $hostId,string $user,string $pass,string $kind,string $id,string $ext):array {
        self::validateInput($user,$pass,$kind,$id,$ext);
        $q=$db->prepare('SELECT base_url FROM hosts WHERE id=? AND status=?');$q->execute([$hostId,'active']);$raw=$q->fetchColumn();
        if(!is_string($raw)||!($base=HostManagement::normalize($raw)))throw new RuntimeException('الهوست غير موجود أو غير نشط.');
        $host=(string)parse_url($base,PHP_URL_HOST);$ip=self::resolve($host);
        if(!$ip)throw new RuntimeException('تعذر حل الهوست إلى عنوان عام؛ لم يتم إرسال بيانات الحساب.');
        $url=self::url($base,$user,$pass,$kind,$id,$ext);$result=self::fetch($url,$ip);$redirects=0;
        while(in_array($result['http'],[301,302,303,307,308],true)&&$redirects<2){
            $target=StreamCompatibility::redirect($url,(string)($result['redirect']??''));
            if($target===null){$result['redirect_state']='rejected';break;}
            $url=$target;$result=self::fetch($url,$ip);$redirects++;
        }
        unset($result['redirect']);
        $result['redirects']=$redirects;$result['host_ip']=$ip;
        $result['classification']=match(true){
            ($result['http']??0)===401=>'auth_required',($result['http']??0)===403=>'provider_forbidden',
            ($result['http']??0)===404=>'stream_not_found',
            in_array(($result['http']??0),[200,206],true)&&($result['is_hls']??false)=>'hls_playlist',
            in_array(($result['http']??0),[200,206],true)&&($result['is_ts']??false)=>'mpeg_ts',
            in_array(($result['http']??0),[200,206],true)=>'media_response',default=>$result['state']??'unknown'
        };
        $key=hash('sha256',implode('|',[$kind,$id,$ext,hash('sha256',$user)]));self::ensure($db);
        $db->prepare('INSERT INTO wajed_playback_probe(host_id,probe_key,media_kind,report_json,checked_at) VALUES(?,?,?,?,?) ON CONFLICT(host_id,probe_key) DO UPDATE SET report_json=excluded.report_json,checked_at=excluded.checked_at')
            ->execute([$hostId,$key,$kind,json_encode($result,JSON_THROW_ON_ERROR),time()]);
        return $result;
    }
}
