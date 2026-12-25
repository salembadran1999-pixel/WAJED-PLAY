<?php
declare(strict_types=1);

ini_set('display_errors', '0');
ini_set('log_errors', '1');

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
    http_response_code($status);
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_INVALID_UTF8_SUBSTITUTE);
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
    golden_reply(503, ['ok' => false, 'error' => 'database_unavailable']);
}

$route = strtolower(trim((string)($_GET['route'] ?? '')));
$method = strtoupper((string)($_SERVER['REQUEST_METHOD'] ?? 'GET'));

if ($method === 'GET' && $route === 'health') {
    golden_reply(200, ['ok' => true, 'service' => 'WAJED Host Manager', 'integration' => 'WAJED PLAY', 'version' => 2, 'direct_auth_v1' => true]);
}
if ($method !== 'POST' || $route !== 'resolve') {
    golden_reply(404, ['ok' => false, 'error' => 'endpoint_not_found']);
}

$input = golden_input();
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
    $pdo->exec("CREATE TABLE IF NOT EXISTS wx_resolve_limits(bucket TEXT PRIMARY KEY,window INTEGER NOT NULL,hits INTEGER NOT NULL)");
    $bucket=hash('sha256',(string)($_SERVER['REMOTE_ADDR']??'unknown'));$window=intdiv(time(),60);
    $pdo->beginTransaction();
    $pdo->prepare("INSERT INTO wx_resolve_limits VALUES(?,?,1) ON CONFLICT(bucket) DO UPDATE SET hits=CASE WHEN window=excluded.window THEN hits+1 ELSE 1 END,window=excluded.window")->execute([$bucket,$window]);
    $lim=$pdo->prepare('SELECT hits FROM wx_resolve_limits WHERE bucket=?');$lim->execute([$bucket]);$hits=(int)$lim->fetchColumn();
    if(random_int(1,100)===1)$pdo->prepare('DELETE FROM wx_resolve_limits WHERE window<?')->execute([$window-60]);
    $pdo->commit();
    if($hits>60){header('Retry-After: 60');golden_reply(429,['ok'=>false,'error'=>'too_many_requests']);}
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
            $selected=$host;
            $selectedCompatibility=$profile;
            $verification='client_required';
            StreamCompatibility::record($pdo,(int)$host['id'],'client_auth_required');
            break;
        }
        if (microtime(true)>=$requestDeadline) {$lastReason='timeout';break;}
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
        error_log('WAJED Xtream host='.(int)$host['id'].' result='.$reason);
    }

    if ($selected === null) {
        if ($lastReason==='app_update_required') golden_reply(409,['ok'=>false,'error'=>'app_update_required']);
        if ($lastReason==='http_403') golden_reply(403,['ok'=>false,'error'=>'xtream_http_403']);
        if ($lastReason==='timeout'||$lastReason==='curl_28') golden_reply(503,['ok'=>false,'error'=>'xtream_timeout']);
        golden_reply(401, ['ok' => false, 'error' => $excluded ? 'no_available_hosts' : 'xtream_auth_failed_on_assigned_hosts']);
    }

    golden_reply(200, [
        'ok' => true,
        'verification' => $verification,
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
    error_log('WAJED resolve failure: ' . get_class($error));
    golden_reply(500, ['ok' => false, 'error' => 'request_failed']);
}
