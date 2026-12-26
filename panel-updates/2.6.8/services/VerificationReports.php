<?php
declare(strict_types=1);
/** Diagnostics only: a scoped receipt authenticates the report channel, not the upstream provider's claims. */
final class VerificationReports {
    public static function ensure(PDO $db):void {
        $db->exec("CREATE TABLE IF NOT EXISTS wajed_verify_ticket(id INTEGER PRIMARY KEY AUTOINCREMENT,token_hash TEXT NOT NULL UNIQUE,package_id INTEGER NOT NULL REFERENCES packages(id) ON DELETE CASCADE,host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,url_key TEXT NOT NULL,code_hash TEXT NOT NULL,expires_at INTEGER NOT NULL)");
        $db->exec("CREATE INDEX IF NOT EXISTS wajed_verify_ticket_expiry ON wajed_verify_ticket(expires_at)");
        $db->exec("CREATE TABLE IF NOT EXISTS wajed_verify_result(host_id INTEGER PRIMARY KEY REFERENCES hosts(id) ON DELETE CASCADE,url_key TEXT NOT NULL,attempt_id INTEGER NOT NULL,auth TEXT NOT NULL,catalogue TEXT NOT NULL,reason TEXT NOT NULL,checked_at INTEGER NOT NULL,last_ok_at INTEGER)");
    }
    public static function issue(PDO $db,int $packageId,int $hostId,string $url,string $codeHash):string {
        self::ensure($db);
        $db->prepare('DELETE FROM wajed_verify_ticket WHERE expires_at<=?')->execute([time()]);
        // Bound memory/disk even if clients never deliver a report.
        $q=$db->prepare('SELECT COUNT(*) FROM wajed_verify_ticket WHERE package_id=?');$q->execute([$packageId]);
        if((int)$q->fetchColumn()>=100)return '';
        $token=bin2hex(random_bytes(32));
        $db->prepare('INSERT INTO wajed_verify_ticket(token_hash,package_id,host_id,url_key,code_hash,expires_at) VALUES(?,?,?,?,?,?)')->execute([hash('sha256',$token),$packageId,$hostId,hash('sha256',$url),$codeHash,time()+300]);
        return $token;
    }
    public static function accept(PDO $db,array $data):bool {
        $token=$data['ticket']??null;$auth=$data['auth']??null;$catalogue=$data['catalogue']??null;$reason=$data['reason']??'none';
        if(!is_string($token)||!preg_match('/^[a-f0-9]{64}$/D',$token)||!in_array($auth,['ok','failed','not_confirmed'],true)
          ||!in_array($catalogue,['loaded','cache','partial','failed','not_checked'],true)
          ||!in_array($reason,['none','http_403','http_401','timeout','dns','tls','connection','account_or_response','other'],true)
          ||($auth==='failed'&&$catalogue!=='not_checked'))return false;
        self::ensure($db);$db->beginTransaction();
        try{
            $q=$db->prepare("SELECT t.*,p.status AS package_status,p.expires_at AS package_expiry,p.code_hash AS current_code,h.base_url,h.status AS host_status,ph.is_enabled FROM wajed_verify_ticket t JOIN packages p ON p.id=t.package_id JOIN hosts h ON h.id=t.host_id JOIN package_hosts ph ON ph.package_id=t.package_id AND ph.host_id=t.host_id WHERE t.token_hash=? LIMIT 1");
            $q->execute([hash('sha256',$token)]);$row=$q->fetch(PDO::FETCH_ASSOC);
            $now=time();$expiry=$row['package_expiry']??'';
            if(!$row||(int)$row['expires_at']<=$now||$row['package_status']!=='active'||$row['host_status']!=='active'||(int)$row['is_enabled']!==1
              ||($expiry!==''&&$expiry!==null&&(strtotime((string)$expiry)===false||strtotime((string)$expiry)<=$now))
              ||!hash_equals($row['url_key'],hash('sha256',$row['base_url']))||!hash_equals($row['code_hash'],$row['current_code'])){$db->rollBack();return false;}
            $del=$db->prepare('DELETE FROM wajed_verify_ticket WHERE id=?');$del->execute([(int)$row['id']]);
            if($del->rowCount()!==1){$db->rollBack();return false;}
            $db->prepare("INSERT INTO wajed_verify_result VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(host_id) DO UPDATE SET url_key=excluded.url_key,attempt_id=excluded.attempt_id,auth=excluded.auth,catalogue=excluded.catalogue,reason=excluded.reason,checked_at=excluded.checked_at,last_ok_at=CASE WHEN excluded.auth='ok' THEN excluded.checked_at WHEN wajed_verify_result.url_key=excluded.url_key THEN wajed_verify_result.last_ok_at ELSE NULL END WHERE excluded.attempt_id>wajed_verify_result.attempt_id")
              ->execute([(int)$row['host_id'],$row['url_key'],(int)$row['id'],$auth,$catalogue,$reason,$now,$auth==='ok'?$now:null]);
            $db->commit();return true;
        }catch(Throwable $e){if($db->inTransaction())$db->rollBack();throw $e;}
    }
    public static function last(PDO $db,int $hostId,string $url):?array {
        try{$q=$db->prepare('SELECT auth,catalogue,reason,checked_at,last_ok_at FROM wajed_verify_result WHERE host_id=? AND url_key=?');$q->execute([$hostId,hash('sha256',$url)]);return $q->fetch(PDO::FETCH_ASSOC)?:null;}catch(PDOException $e){return null;}
    }
}
