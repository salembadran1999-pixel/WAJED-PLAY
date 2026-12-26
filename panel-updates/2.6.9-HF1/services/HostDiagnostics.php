<?php
declare(strict_types=1);
require_once __DIR__.'/HostManagement.php';
require_once __DIR__.'/StreamCompatibility.php';
require_once __DIR__.'/VerificationReports.php';
require_once __DIR__.'/HostProbeLock.php';

final class HostDiagnostics {
    public static function publicIp(string $ip):bool {
        $flags=defined('FILTER_FLAG_GLOBAL_RANGE')?FILTER_FLAG_GLOBAL_RANGE:(FILTER_FLAG_NO_PRIV_RANGE|FILTER_FLAG_NO_RES_RANGE);
        return filter_var($ip,FILTER_VALIDATE_IP,$flags)!==false;
    }
    /** DNS is resolved by PHP on this VPS. Pin the verified public IP, never follow redirects. */
    private static function resolve(string $host):array {
        $start=microtime(true);$host=trim($host,'[]');
        if (filter_var($host,FILTER_VALIDATE_IP)) $ips=[$host];
        else {
            $rows=@dns_get_record($host,DNS_A|DNS_AAAA) ?: [];
            $ips=[];
            foreach($rows as $row) { $ip=$row['ip']??$row['ipv6']??null;if (is_string($ip)) $ips[]=$ip; }
            if (!$ips) $ips=@gethostbynamel($host)?:[];
        }
        $ips=array_values(array_unique($ips));
        $safe=array_values(array_filter($ips,[self::class,'publicIp']));
        $state=!$ips?'curl_6':(!$safe||count($safe)!==count($ips)?'private_address':'ok');
        // Prefer IPv4 where the VPS has no IPv6 route, without changing actual login behavior.
        usort($safe,static fn($a,$b)=>(int)str_contains($a,':')<=>(int)str_contains($b,':'));
        return ['state'=>$state,'ms'=>(int)round((microtime(true)-$start)*1000),'ip'=>$state==='ok'?$safe[0]:null];
    }
    /** A single retry via the same OS resolver; public DNS comparisons never route traffic. */
    public static function dnsWithRetry(callable $lookup):array {
        $first=$lookup();$attempts=[['state'=>$first['state'],'ms'=>$first['ms']]];
        if($first['state']==='curl_6'){
            usleep(250000);$second=$lookup();$attempts[]=['state'=>$second['state'],'ms'=>$second['ms']];$first=$second;
        }
        $first['attempts']=$attempts;
        return $first;
    }
    private static function request(string $url,string $ip,bool $account=false):array {
        if (!function_exists('curl_init')) return ['state'=>'curl_missing','http'=>0,'ms'=>0,'json'=>false];
        $p=parse_url($url);$host=trim($p['host'],'[]');$port=$p['port']??($p['scheme']==='https'?443:80);
        $body='';$cut=false;
        $c=curl_init($url);
        if ($c===false)return ['state'=>'curl_init_failed','http'=>0,'ms'=>0,'json'=>false];
        try {
            $opts=[CURLOPT_RETURNTRANSFER=>false,CURLOPT_FOLLOWLOCATION=>false,CURLOPT_CONNECTTIMEOUT=>4,CURLOPT_TIMEOUT=>6,
                CURLOPT_SSL_VERIFYPEER=>true,CURLOPT_SSL_VERIFYHOST=>2,CURLOPT_PROXY=>'',
                CURLOPT_USERAGENT=>StreamCompatibility::USER_AGENT,CURLOPT_HTTPHEADER=>['Accept: application/json, */*;q=0.8'],
                CURLOPT_WRITEFUNCTION=>static function($ch,string $chunk)use(&$body,&$cut):int{
                    if(strlen($body)+strlen($chunk)>32768){$cut=true;return 0;}$body.=$chunk;return strlen($chunk);
                }];
            if(defined('CURLOPT_PROTOCOLS_STR'))$opts[CURLOPT_PROTOCOLS_STR]='HTTP,HTTPS';
            else $opts[CURLOPT_PROTOCOLS]=CURLPROTO_HTTP|CURLPROTO_HTTPS;
            if(!filter_var($host,FILTER_VALIDATE_IP))$opts[CURLOPT_RESOLVE]=[$host.':'.$port.':'.(str_contains($ip,':')?'['.$ip.']':$ip)];
            if (!@curl_setopt_array($c,$opts)) return ['state'=>'curl_config_failed','http'=>0,'ms'=>0,'json'=>false];
            @curl_exec($c);
            $n=curl_errno($c);$status=(int)curl_getinfo($c,CURLINFO_RESPONSE_CODE);
            $ms=(int)round((float)curl_getinfo($c,CURLINFO_TOTAL_TIME)*1000);
            $json=!$cut&&is_array(json_decode(trim($body),true));
            $state=($n!==0&&!($cut&&$status>0))?'curl_'.$n:($status>0?'http_'.$status:'no_response');
            return ['state'=>$state,'http'=>$status,'ms'=>$ms,'json'=>$json,'account_ok'=>$account&&$n===0&&$status>=200&&$status<300&&StreamCompatibility::authorized($body)];
        } finally {curl_close($c);}
    }
    public static function probe(string $raw,array $profile,bool $manual=false):array {
        $base=HostManagement::normalize($raw);
        if ($base===null)return ['dns'=>['state'=>'invalid_host','ms'=>0,'ip'=>null],'http'=>null,'api'=>null,'route'=>null];
        $dns=self::dnsWithRetry(static fn()=>self::resolve((string)parse_url($base,PHP_URL_HOST)));
        $out=['dns'=>$dns,'http'=>null,'api'=>null,'route'=>null];
        if($dns['state']!=='ok'){if($manual&&$dns['state']==='curl_6')$out['dns_comparison']=self::compareDns((string)parse_url($base,PHP_URL_HOST));return $out;}
        $out['http']=self::request($base,$dns['ip']);
        $routes=($profile['api']??'auto')==='auto'?['player_api.php','panel_api.php']:[$profile['api']];
        foreach($routes as $route){
            if(!in_array($route,['player_api.php','panel_api.php'],true))continue;
            $out['route']=$route;$out['api']=self::request($base.'/'.$route,$dns['ip']);
            if(!in_array($out['api']['http'],[404,405,410],true))break;
        }
        return $out;
    }
    private static function compareDns(string $host):array {
        // Only public-looking DNS names, never URLs, credentials or private suffixes.
        if(!function_exists('curl_init')||!preg_match('/^[a-z0-9][a-z0-9.-]*\.[a-z]{2,63}$/iD',$host)||preg_match('/\.(local|internal|lan|home|test|invalid|localhost|onion|corp|example)$/iD',$host))return [];
        $out=[];
        foreach(['Cloudflare'=>'https://cloudflare-dns.com/dns-query','Google'=>'https://dns.google/resolve'] as $name=>$endpoint){
            $c=curl_init($endpoint.'?'.http_build_query(['name'=>$host,'type'=>'A']));if(!$c)continue;
            $body='';$start=microtime(true);
            try{
                curl_setopt_array($c,[CURLOPT_FOLLOWLOCATION=>false,CURLOPT_PROXY=>'',CURLOPT_CONNECTTIMEOUT=>2,CURLOPT_TIMEOUT=>3,CURLOPT_SSL_VERIFYPEER=>true,CURLOPT_SSL_VERIFYHOST=>2,CURLOPT_HTTPHEADER=>['Accept: application/dns-json'],CURLOPT_WRITEFUNCTION=>static function($ch,$chunk)use(&$body){if(strlen($body)+strlen($chunk)>16384)return 0;$body.=$chunk;return strlen($chunk);}]);
                $ok=curl_exec($c);$status=(int)curl_getinfo($c,CURLINFO_RESPONSE_CODE);$j=json_decode($body,true);
                $count=0;foreach(($j['Answer']??[]) as $row){if(($row['type']??0)===1&&self::publicIp((string)($row['data']??'')))$count++;}
                $out[$name]=['state'=>$ok&&$status===200&&is_array($j)?($count?'resolved':((int)($j['Status']??-1)===3?'nxdomain':'no_public_a')):'unavailable','ms'=>(int)round((microtime(true)-$start)*1000)];
            }finally{curl_close($c);}
        }return $out;
    }
    public static function ensure(PDO $db):void {
        $db->exec('CREATE TABLE IF NOT EXISTS wajed_host_account_probe(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,url_key TEXT NOT NULL,report_json TEXT NOT NULL,checked_at INTEGER NOT NULL)');
        $db->exec('CREATE TABLE IF NOT EXISTS wajed_host_probe_success(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,url_key TEXT NOT NULL,checked_at INTEGER NOT NULL)');
        $db->exec('CREATE TABLE IF NOT EXISTS wajed_host_monitor(id INTEGER PRIMARY KEY,checked_at INTEGER NOT NULL,processed INTEGER NOT NULL,state TEXT NOT NULL)');
        $db->exec('CREATE TABLE IF NOT EXISTS wajed_host_probe(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,url_key TEXT NOT NULL,report_json TEXT NOT NULL,checked_at INTEGER NOT NULL)');
    }
    public static function last(PDO $db,int $id,string $url):?array {
        try {$q=$db->prepare('SELECT report_json,checked_at FROM wajed_host_probe WHERE host_id=? AND url_key=?');$q->execute([$id,hash('sha256',$url)]);$row=$q->fetch(PDO::FETCH_ASSOC);if(!$row)return null;
            $report=json_decode($row['report_json'],true);return is_array($report)?['report'=>$report,'checked_at'=>(int)$row['checked_at']]:null;
        }catch(PDOException $e){return null;}
    }
    public static function run(PDO $db,int $id,bool $manual=true):void {
        HostProbeLock::forHost($db,$id,static function()use($db,$id,$manual):void{self::runLocked($db,$id,$manual);});
    }
    private static function runLocked(PDO $db,int $id,bool $manual):void {
        $q=$db->prepare('SELECT base_url FROM hosts WHERE id=?');$q->execute([$id]);$url=$q->fetchColumn();$q->closeCursor();
        if(!is_string($url))throw new RuntimeException('الهوست غير موجود');
        self::ensure($db);
        $prior=self::last($db,$id,$url);
        if($prior&&time()-$prior['checked_at']<($manual?15:60))throw new HostProbeRecent('انتظر 15 ثانية قبل تكرار اختبار هذا الهوست');
        $report=self::probe($url,StreamCompatibility::get($db,$id),$manual);$report['source']=$manual?'manual':'worker';
        $q->execute([$id]);$current=$q->fetchColumn();$q->closeCursor();if($current!==$url)throw new HostProbeRecent('تم تغيير الهوست أثناء الفحص، ستتم إعادة الاختبار');
        $db->prepare('INSERT INTO wajed_host_probe(host_id,url_key,report_json,checked_at) VALUES(?,?,?,?) ON CONFLICT(host_id) DO UPDATE SET url_key=excluded.url_key,report_json=excluded.report_json,checked_at=excluded.checked_at')->execute([$id,hash('sha256',$url),json_encode($report,JSON_THROW_ON_ERROR),time()]);
        if(($report['http']['http']??0)>=200&&($report['http']['http']??0)<300)$db->prepare('INSERT INTO wajed_host_probe_success(host_id,url_key,checked_at) VALUES(?,?,?) ON CONFLICT(host_id) DO UPDATE SET url_key=excluded.url_key,checked_at=excluded.checked_at')->execute([$id,hash('sha256',$url),time()]);
    }
    public static function lastSuccess(PDO $db,int $id,string $url):?int {
        try{$q=$db->prepare('SELECT checked_at FROM wajed_host_probe_success WHERE host_id=? AND url_key=?');$q->execute([$id,hash('sha256',$url)]);return ($v=$q->fetchColumn())!==false?(int)$v:null;}catch(PDOException $e){return null;}
    }
    public static function lastAccount(PDO $db,int $id,string $url):?array {
        try{$q=$db->prepare('SELECT report_json,checked_at FROM wajed_host_account_probe WHERE host_id=? AND url_key=?');$q->execute([$id,hash('sha256',$url)]);$r=$q->fetch(PDO::FETCH_ASSOC);return $r?['report'=>json_decode($r['report_json'],true),'checked_at'=>(int)$r['checked_at']]:null;}catch(PDOException $e){return null;}
    }
    public static function testAccount(PDO $db,int $id,string $user,string $pass,bool $allowHttp):void {
        HostProbeLock::forHost($db,$id,static function()use($db,$id,$user,$pass,$allowHttp):void{self::testAccountLocked($db,$id,$user,$pass,$allowHttp);});
    }
    private static function testAccountLocked(PDO $db,int $id,string $user,string $pass,bool $allowHttp):void {
        if($user===''||$pass===''||strlen($user)>256||strlen($pass)>256)throw new RuntimeException('أدخل حساباً تجريبياً صالحاً ومصرحاً به');
        $q=$db->prepare('SELECT base_url FROM hosts WHERE id=?');$q->execute([$id]);$url=$q->fetchColumn();$q->closeCursor();
        if(!is_string($url)||!($base=HostManagement::normalize($url)))throw new RuntimeException('الهوست غير صالح');
        if(parse_url($base,PHP_URL_SCHEME)!=='https'&&!$allowHttp)throw new RuntimeException('HTTP غير مشفر. استخدم HTTPS أو وافق صراحةً على اختبار HTTP.');
        self::ensure($db);$prior=self::lastAccount($db,$id,$url);
        if($prior&&time()-$prior['checked_at']<15)throw new RuntimeException('انتظر 15 ثانية قبل تكرار اختبار الحساب');
        $dns=self::dnsWithRetry(static fn()=>self::resolve((string)parse_url($base,PHP_URL_HOST)));$out=['state'=>$dns['state'],'http'=>0,'ms'=>$dns['ms'],'account_ok'=>false];
        if($dns['state']==='ok'){
          $profile=StreamCompatibility::get($db,$id);$routes=$profile['api']==='auto'?['player_api.php','panel_api.php']:[$profile['api']];
          foreach($routes as $route){
            if(!in_array($route,['player_api.php','panel_api.php'],true))continue;
            $out=self::request($base.'/'.$route.'?'.http_build_query(['username'=>$user,'password'=>$pass],'','&',PHP_QUERY_RFC3986),$dns['ip'],true);$out['route']=$route;
            if(!in_array($out['http'],[404,405,410],true))break;
          }
        }
        $out['dns_attempts']=$dns['attempts']??[];
        $q->execute([$id]);$current=$q->fetchColumn();$q->closeCursor();if($current!==$url)throw new HostProbeRecent('تم تغيير الهوست أثناء الفحص');
        $db->prepare('INSERT INTO wajed_host_account_probe(host_id,url_key,report_json,checked_at) VALUES(?,?,?,?) ON CONFLICT(host_id) DO UPDATE SET url_key=excluded.url_key,report_json=excluded.report_json,checked_at=excluded.checked_at')->execute([$id,hash('sha256',$url),json_encode($out,JSON_THROW_ON_ERROR),time()]);
    }
    public static function monitor(PDO $db,?callable $onFailure=null):int {
        self::ensure($db);$start=time();$n=0;$failed=false;
        $q=$db->prepare("SELECT h.id FROM hosts h LEFT JOIN wajed_host_probe p ON h.id=p.host_id WHERE h.status='active' AND (p.checked_at IS NULL OR p.checked_at<?) ORDER BY COALESCE(p.checked_at,0),h.id LIMIT 3");$q->execute([$start-60]);$ids=$q->fetchAll(PDO::FETCH_COLUMN);$q->closeCursor();
        foreach($ids as $id){if(time()-$start>=40)break;try{self::run($db,(int)$id,false);$n++;}catch(HostProbeBusy|HostProbeRecent $e){/* Another request already checked or is checking this host. */}catch(Throwable $e){$failed=true;if($onFailure)$onFailure((int)$id,$e);}}
        $db->prepare('INSERT INTO wajed_host_monitor(id,checked_at,processed,state) VALUES(1,?,?,?) ON CONFLICT(id) DO UPDATE SET checked_at=excluded.checked_at,processed=excluded.processed,state=excluded.state')->execute([time(),$n,$failed?'partial':'ok']);return $n;
    }
    public static function heartbeat(PDO $db):?array {
        try{return $db->query('SELECT checked_at,processed,state FROM wajed_host_monitor WHERE id=1')->fetch(PDO::FETCH_ASSOC)?:null;}catch(PDOException $e){return null;}
    }
    public static function label(?array $data,bool $api=false):string {
        if(!$data)return 'لم يُختبر';
        $s=$data['state']??'';
        return match(true){
            $s==='ok'=>'تم حل الدومين',
            $s==='private_address'=>'عنوان غير عام — لا يتم فحصه من اللوحة',
            $s==='invalid_host'=>'رابط غير صالح',
            $s==='curl_6'=>'تعذر حل الدومين (DNS / cURL 6)',
            $s==='curl_7'=>'تعذر الاتصال (cURL 7)',
            $s==='curl_28'=>'انتهت مهلة الاتصال',
            $s==='curl_35'||$s==='curl_60'=>'تعذر اتصال TLS',
            $s==='curl_missing'=>'PHP cURL غير متاح',
            $s==='http_403'=>'رفض الوصول (HTTP 403)',
            $s==='http_401'=>'يتطلب التحقق (HTTP 401)',
            $api&&($data['http']??0)>=200&&($data['http']??0)<300=>($data['json']??false)?'API يرد بـ JSON — الحساب غير مختبر':'API يرد — استجابة JSON غير مؤكدة',
            ($data['http']??0)>0=>'HTTP '.(int)$data['http'],
            default=>'تعذر الفحص ('.$s.')',
        };
    }
}
