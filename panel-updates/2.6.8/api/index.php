<?php
declare(strict_types=1);

ini_set('display_errors', '0');
// PHP/FastCGI may send the default error_log output to STDERR. On IIS
// that can replace an otherwise valid JSON reply with an HTTP 500.
// Capture sanitized diagnostics locally for this request only.
ini_set('display_startup_errors', '0');
ini_set('log_errors', '0');
$goldenRequestId = bin2hex(random_bytes(8));
$goldenStage = 'bootstrap';
$goldenDone = false;
$goldenBufferLevel = ob_get_level();
ob_start();

function golden_event(string $event, array $fields = []): void {
    // All callers pass fixed event codes, numeric IDs or sanitized metadata.
    // Never log exception messages, request bodies, host URLs or credentials.
    $row = ['time'=>gmdate('c'),'request_id'=>$GLOBALS['goldenRequestId'],
        'stage'=>$GLOBALS['goldenStage'],'event'=>$event] + $fields;
    $line = json_encode($row, JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
    if (!is_string($line)) return;
    $path = dirname(__DIR__).'/database/wajed-activation.log';
    $handle = @fopen($path, 'c+b');
    if ($handle === false) return;
    try {
        // Diagnostic failures must not block authentication.
        if (!@flock($handle, LOCK_EX | LOCK_NB)) return;
        $stat = @fstat($handle);
        if (is_array($stat) && $stat['size'] >= 1048576) {
            if (!@ftruncate($handle, 0)) return;
        }
        if (@fseek($handle, 0, SEEK_END) === 0) @fwrite($handle, $line.PHP_EOL);
        @flock($handle, LOCK_UN);
    } finally { @fclose($handle); }
}

function golden_exception(Throwable $error, string $event): void {
    golden_event($event, ['type'=>get_class($error),
        'file'=>basename($error->getFile()),'line'=>$error->getLine()]);
}

set_error_handler(static function(int $severity, string $message, string $file, int $line): bool {
    if ((error_reporting() & $severity) !== 0) {
        golden_event('php_warning', ['severity'=>$severity,'file'=>basename($file),'line'=>$line]);
        if (in_array($severity,[E_USER_ERROR,E_RECOVERABLE_ERROR],true)) {
            throw new ErrorException('PHP runtime failure',0,$severity,$file,$line);
        }
    }
    return true; // no raw PHP warning can leak into JSON or FastCGI STDERR
});
set_exception_handler(static function(Throwable $error): void {
    golden_exception($error, 'uncaught_exception');
    golden_reply(500, ['ok'=>false,'error'=>'request_failed']);
});
register_shutdown_function(static function(): void {
    if ($GLOBALS['goldenDone']) return;
    $last = error_get_last();
    if (is_array($last) && in_array($last['type'], [E_ERROR,E_PARSE,E_CORE_ERROR,E_COMPILE_ERROR,E_USER_ERROR,E_RECOVERABLE_ERROR], true)) {
        golden_event('php_fatal',['severity'=>$last['type'],'file'=>basename($last['file']),'line'=>$last['line']]);
        golden_reply(500,['ok'=>false,'error'=>'request_failed']);
    }
});

/**
 * Backward-compatible GOLDEN Host Manager API.
 * Preserves the existing WAJED PLAY Android contract:
 * POST /api/index.php?route=resolve
 * GET  /api/index.php?route=health
 */
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store, private');
header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: no-referrer');


function golden_reply(int $status, array $data): never {
    while (ob_get_level() > $GLOBALS['goldenBufferLevel']) {
        if (!ob_end_clean()) break;
    }
    if ($status >= 400) $data['request_id']=$GLOBALS['goldenRequestId'];
    $body = json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
    if (!is_string($body)) {
        $status=500;
        $body='{"ok":false,"error":"response_encoding_failed"}';
    }
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    header('X-WAJED-Request-ID: '.$GLOBALS['goldenRequestId']);
    $GLOBALS['goldenDone']=true;
    echo $body;
    exit;
}

function golden_input(): array {
    $raw = file_get_contents('php://input',false,null,0,8193);
    if (!is_string($raw) || strlen($raw) > 8192) {
        golden_reply(413, ['ok' => false, 'error' => 'request_too_large']);
    }
    $data = json_decode($raw, true);
    if (!is_array($data)) {
        golden_reply(400, ['ok' => false, 'error' => 'invalid_json']);
    }
    return $data;
}


try {
    require_once dirname(__DIR__) . '/services/ActivationService.php';
    require_once dirname(__DIR__) . '/services/StreamCompatibility.php';
    $dbPath = dirname(__DIR__) . '/database/wajed.sqlite';
    if (!is_file($dbPath)) golden_reply(503, ['ok' => false, 'error' => 'panel_not_initialized']);
    $pdo = new PDO('sqlite:' . $dbPath, null, null, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES => false,
    ]);
    $pdo->exec('PRAGMA foreign_keys=ON');
    $pdo->exec('PRAGMA busy_timeout=5000');
} catch (Throwable $error) {
    golden_exception($error, 'bootstrap_failure');
    golden_reply(503, ['ok' => false, 'error' => 'database_unavailable']);
}

$route = strtolower(trim((string)($_GET['route'] ?? '')));
$method = strtoupper((string)($_SERVER['REQUEST_METHOD'] ?? 'GET'));

if ($method === 'GET' && $route === 'health') {
    golden_reply(200, ['ok' => true, 'service' => 'WAJED Host Manager', 'integration' => 'WAJED PLAY', 'version' => 2, 'direct_auth_v1' => true, 'activation_hotfix' => '2.6.6-hf1', 'verification_report_v1'=>is_file(dirname(__DIR__).'/services/VerificationReports.php'), 'host_diagnostics'=>'2.6.8']);
}
if ($method === 'POST' && $route === 'report_verification') {
    $goldenStage='device_report';
    try {
        require_once dirname(__DIR__).'/services/VerificationReports.php';
        if(!VerificationReports::accept($pdo,golden_input())) golden_reply(403,['ok'=>false,'error'=>'report_rejected']);
        golden_reply(200,['ok'=>true]);
    } catch(Throwable $e) { golden_exception($e,'report_failure');golden_reply(503,['ok'=>false,'error'=>'report_unavailable']); }
}
if ($method !== 'POST' || $route !== 'resolve') {
    golden_reply(404, ['ok' => false, 'error' => 'endpoint_not_found']);
}

$goldenStage = 'input';
$input = golden_input();
foreach (['activation_code','username','password'] as $field) {
    if (isset($input[$field]) && !is_string($input[$field])) golden_reply(422,['ok'=>false,'error'=>'invalid_fields']);
}
$activationCode = ActivationService::normalize((string)($input['activation_code'] ?? ''));
$username = trim((string)($input['username'] ?? ''));
$password = (string)($input['password'] ?? '');

if ($activationCode === '' || $username === '' || $password === '') {
    golden_reply(422, ['ok' => false, 'error' => 'missing_fields']);
}
if (strlen($activationCode) > 24 || strlen($username) > 128 || strlen($password) > 256 || !ActivationService::isValid($activationCode)) {
    golden_reply(422, ['ok' => false, 'error' => 'invalid_fields']);
}

try {
    $goldenStage = 'rate_limit';
    $pdo->exec("CREATE TABLE IF NOT EXISTS wx_resolve_limits(bucket TEXT PRIMARY KEY,window INTEGER NOT NULL,hits INTEGER NOT NULL)");
    $bucket=hash('sha256',(string)($_SERVER['REMOTE_ADDR']??'unknown'));$window=intdiv(time(),60);
    $pdo->beginTransaction();
    $pdo->prepare("INSERT INTO wx_resolve_limits VALUES(?,?,1) ON CONFLICT(bucket) DO UPDATE SET hits=CASE WHEN window=excluded.window THEN hits+1 ELSE 1 END,window=excluded.window")->execute([$bucket,$window]);
    $lim=$pdo->prepare('SELECT hits FROM wx_resolve_limits WHERE bucket=?');$lim->execute([$bucket]);$hits=(int)$lim->fetchColumn();
    if(random_int(1,100)===1)$pdo->prepare('DELETE FROM wx_resolve_limits WHERE window<?')->execute([$window-60]);
    $pdo->commit();
    if($hits>60){header('Retry-After: 60');golden_reply(429,['ok'=>false,'error'=>'too_many_requests']);}
    $goldenStage = 'activation_code';
    $codeHash = ActivationService::hashCode($activationCode);
    $stmt = $pdo->prepare('SELECT id,name,status,validity_days,activated_at,expires_at FROM packages WHERE code_hash=? LIMIT 1');
    $stmt->execute([$codeHash]);
    $package = $stmt->fetch();

    if (!$package) golden_reply(401, ['ok' => false, 'error' => 'invalid_activation_code']);
    if (($package['status'] ?? '') !== 'active') golden_reply(403, ['ok' => false, 'error' => 'subscription_disabled']);
    $expiry = trim((string)($package['expires_at'] ?? ''));
    if ($expiry !== '' && strtotime($expiry) !== false && strtotime($expiry) < time()) {
        golden_reply(403, ['ok' => false, 'error' => 'subscription_expired']);
    }

    $goldenStage = 'assigned_hosts';
    $stmt = $pdo->prepare(
        'SELECT h.id,h.name,h.base_url,ph.is_primary,ph.priority
         FROM package_hosts ph
         JOIN hosts h ON h.id=ph.host_id
         WHERE ph.package_id=? AND ph.is_enabled=1 AND h.status=\'active\'
         ORDER BY ph.is_primary DESC,ph.priority ASC,h.priority ASC,h.id ASC'
    );
    $stmt->execute([(int)$package['id']]);
    $hosts = $stmt->fetchAll();
    if (!$hosts) golden_reply(503, ['ok' => false, 'error' => 'no_enabled_hosts']);

    $excludedRaw = $input['excluded_host_ids'] ?? [];
    $excluded = [];
    if (is_array($excludedRaw)) {
        foreach (array_slice($excludedRaw, 0, 30) as $value) {
            if (is_numeric($value) && (int)$value > 0) $excluded[(int)$value] = true;
        }
    }

    $selected = null;
    $verification = 'panel_verified';
    $lastReason = '';
    $requestDeadline = microtime(true)+22;
    foreach ($hosts as $host) {
        if (isset($excluded[(int)$host['id']])) continue;
        $goldenStage = 'host_profile';
        $profile = StreamCompatibility::get($pdo, (int)$host['id']);
        // Only a valid package plus an active assigned host can reach this branch.
        // Direct mode is intentionally never inferred from an HTTP denial.
        if (StreamCompatibility::directEnabled($pdo,(int)$host['id'])) {
            if (!StreamCompatibility::directMode(true,$input['direct_auth_v1']??null)) {
                $lastReason='app_update_required';
                continue;
            }
            if (StreamCompatibility::base((string)$host['base_url'])===null) {
                $lastReason='invalid_host';
                continue;
            }
            $goldenStage = 'direct_route';
            $selected=$host;
            $selectedCompatibility=$profile;
            $verification='client_required';
            StreamCompatibility::record($pdo,(int)$host['id'],'client_auth_required');
            golden_event('direct_route_issued',['host_id'=>(int)$host['id']]);
            break;
        }
        if (microtime(true)>=$requestDeadline) {$lastReason='timeout';break;}
        $goldenStage = 'upstream_auth';
        [$authenticated,$reason,$routeUsed] = StreamCompatibility::authenticate((string)$host['base_url'], $username, $password, $profile,$requestDeadline);
        $lastReason=$reason;
        StreamCompatibility::record($pdo,(int)$host['id'],$reason);
        if ($authenticated) {
            $selected = $host;
            $selectedCompatibility = $profile;
            // The chosen API endpoint is already verified for this connection.
            if ($profile['api'] === 'auto' && $routeUsed !== '') $selectedCompatibility['api_hint'] = $routeUsed;
            break;
        }
        golden_event('upstream_rejected',['host_id'=>(int)$host['id'],
            'result'=>preg_match('/^[a-z0-9_]{1,64}$/D',$reason) ? $reason : 'unknown']);
    }

    if ($selected === null) {
        if ($lastReason==='app_update_required') golden_reply(409,['ok'=>false,'error'=>'app_update_required']);
        if ($lastReason==='http_403') golden_reply(403,['ok'=>false,'error'=>'xtream_http_403']);
        if ($lastReason==='timeout'||$lastReason==='curl_28') golden_reply(503,['ok'=>false,'error'=>'xtream_timeout']);
        golden_reply(401, ['ok' => false, 'error' => $excluded ? 'no_available_hosts' : 'xtream_auth_failed_on_assigned_hosts']);
    }

    $goldenStage = 'response';
    $reportTicket='';
    if (($input['verification_report_v1']??null)===true) {
        try {require_once dirname(__DIR__).'/services/VerificationReports.php';
            $reportTicket=VerificationReports::issue($pdo,(int)$package['id'],(int)$selected['id'],(string)$selected['base_url'],$codeHash);
        }catch(Throwable $e){golden_exception($e,'report_ticket_unavailable');}
    }
    golden_reply(200, [
        'ok' => true,
        'verification' => $verification,
        'verification_ticket' => $reportTicket,
        'host_id' => (int)$selected['id'],
        'server_url' => StreamCompatibility::base((string)$selected['base_url']),
        'compatibility' => $selectedCompatibility ?? StreamCompatibility::defaults(),
        'host_name' => (string)$selected['name'],
        'host_role' => (int)$selected['is_primary'] === 1 ? 'primary' : 'backup',
        'package' => [
            'name' => (string)$package['name'],
            'start_date' => $package['activated_at'],
            'expiry_date' => $package['expires_at'],
            'validity_days' => (int)$package['validity_days'],
        ],
    ]);
} catch (Throwable $error) {
    if ($pdo->inTransaction()) { try { $pdo->rollBack(); } catch (Throwable $ignored) {} }
    golden_exception($error, 'resolve_failure');
    golden_reply(500, ['ok' => false, 'error' => 'request_failed']);
}
