<?php
declare(strict_types=1);

final class DuplicateHostException extends RuntimeException {
    public function __construct(public readonly array $existing) {
        parent::__construct('هذا الرابط مسجل بالفعل. استخدم الهوست الموجود دون تكراره.');
    }
}
final class HostManagement {
    /** Canonicalize only safe equivalents; http vs https and path case are meaningful. */
    public static function normalize(string $raw): ?string {
        $raw=trim($raw);
        if ($raw==='' || strlen($raw)>2048 || preg_match('/[\x00-\x20\\\\]/',$raw)) return null;
        $p=parse_url($raw);
        if (!is_array($p) || !in_array(strtolower($p['scheme']??''),['http','https'],true)
            || empty($p['host']) || isset($p['user']) || isset($p['pass']) || isset($p['query']) || isset($p['fragment'])) return null;
        $scheme=strtolower($p['scheme']);
        $host=strtolower($p['host']);
        $port=$p['port']??null;
        if ($port!==null && ($port<1 || $port>65535)) return null;
        $path=rtrim($p['path']??'','/');
        // The resolver already strips these terminal endpoint names from its base.
        $path=preg_replace('~/(?:player_api|panel_api|get|xmltv)\.php$~i','',$path);
        $url=$scheme.'://'.$host.(($port!==null && $port!==($scheme==='https'?443:80))?':'.$port:'').rtrim($path,'/');
        return filter_var($url,FILTER_VALIDATE_URL)!==false ? $url : null;
    }
    public static function duplicate(PDO $db,string $url,int $except=0): ?array {
        $key=self::normalize($url);
        if ($key===null) return null;
        $q=$db->prepare('SELECT id,name,base_url,status FROM hosts WHERE id<>? ORDER BY id');
        $q->execute([$except]);
        while ($row=$q->fetch(PDO::FETCH_ASSOC)) {
            if (self::normalize((string)$row['base_url'])===$key) return $row;
        }
        return null;
    }
    public static function save(PDO $db,int $id,string $name,string $raw,int $priority): int {
        $url=self::normalize($raw);
        if ($url===null || trim($name)==='' || strlen($name)>200 || $priority<1 || $priority>9999)
            throw new InvalidArgumentException('راجع اسم الهوست والرابط والأولوية');
        $dup=self::duplicate($db,$url,$id);
        if ($dup!==null) throw new DuplicateHostException($dup);
        if ($id>0) {
            $q=$db->prepare('SELECT 1 FROM hosts WHERE id=?');$q->execute([$id]);
            if (!$q->fetchColumn()) throw new RuntimeException('الهوست غير موجود');
            $db->prepare('UPDATE hosts SET name=?,base_url=?,priority=? WHERE id=?')->execute([trim($name),$url,$priority,$id]);
            return $id;
        }
        $db->prepare('INSERT INTO hosts(name,base_url,priority) VALUES(?,?,?)')->execute([trim($name),$url,$priority]);
        return (int)$db->lastInsertId();
    }
    /** Explicit add-to-package action may reuse an active equivalent host, never re-enable or overwrite it. */
    public static function attach(PDO $db,int $packageId,int $hostId,string $name,string $raw,int $priority): array {
        if ($priority<1||$priority>9999) throw new InvalidArgumentException('أولوية الهوست غير صحيحة.');
        $q=$db->prepare('SELECT 1 FROM packages WHERE id=?');$q->execute([$packageId]);
        if(!$q->fetchColumn())throw new RuntimeException('الباقة غير موجودة.');
        $reused=false;
        if ($hostId<1) {
            $url=self::normalize($raw);
            if($url===null)throw new RuntimeException('اختر هوستًا موجودًا أو أدخل رابطًا صالحًا.');
            $duplicate=self::duplicate($db,$url);
            if($duplicate){$hostId=(int)$duplicate['id'];$reused=true;}
            else $hostId=self::save($db,0,$name,$url,$priority);
        }
        $q=$db->prepare('SELECT name,status FROM hosts WHERE id=?');$q->execute([$hostId]);$host=$q->fetch(PDO::FETCH_ASSOC);
        if(!$host)throw new RuntimeException('الهوست المحدد غير موجود.');
        if($host['status']!=='active')throw new RuntimeException('الهوست موجود لكنه متوقف. فعّله يدويًا من إدارة الهوستات أولًا.');
        $q=$db->prepare('INSERT OR IGNORE INTO package_hosts(package_id,host_id,priority,is_enabled,is_primary) VALUES(?,?,?,1,?)');
        $q->execute([$packageId,$hostId,$priority,$priority===1?1:0]);
        if($q->rowCount()!==1)throw new RuntimeException('الهوست مرتبط بهذه الباقة بالفعل. لم تتغير إعداداته.');
        return ['host_id'=>$hostId,'reused'=>$reused,'name'=>$host['name']];
    }
    public static function activationLabel(?string $code): array {
        return match($code) {
            'ok'=>['تم التحقق من الحساب عبر اللوحة','ok'],
            'client_auth_required'=>['تم توجيه الجهاز للتحقق المباشر — نجاح الحساب غير مؤكد من اللوحة','pending'],
            'http_403'=>['مزود السيرفر رفض اتصال اللوحة (403)','error'],
            'curl_6'=>['تعذر حل اسم الدومين (DNS / cURL 6)','error'],
            'curl_7'=>['تعذر فتح الاتصال بالسيرفر (cURL 7)','error'],
            'curl_28','timeout'=>['انتهت مهلة الاتصال','error'],
            'curl_60','curl_35'=>['مشكلة في شهادة أو اتصال TLS','error'],
            'redirect_rejected'=>['تحويل غير معتمد — راجع عنوان المزود','error'],
            'account_or_response_rejected'=>['المزود رفض الحساب أو أعاد استجابة غير صالحة','error'],
            'api_not_found'=>['مسار API غير موجود','error'],
            'invalid_host'=>['رابط الهوست غير صالح','error'],
            'curl_missing'=>['امتداد cURL غير متاح في PHP','error'],
            null,''=>['لا توجد محاولة تفعيل مسجلة','unknown'],
            default=>['لم ينجح التحقق — راجع رمز النتيجة','error'],
        };
    }
}
