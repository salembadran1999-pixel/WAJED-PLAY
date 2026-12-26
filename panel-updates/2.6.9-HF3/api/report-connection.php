<?php
declare(strict_types=1);

require_once __DIR__ . '/../services/ConnectionReportService.php';
require_once __DIR__ . '/../services/DeviceRegistrationService.php';

header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');

function reportRespond(int $status, array $data): never
{
    http_response_code($status);
    echo json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
    exit;
}

if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
    header('Allow: POST');
    reportRespond(405, ['ok'=>false,'error'=>'method_not_allowed']);
}

$features = require dirname(__DIR__) . '/config/features.php';
if (empty($features['WAJED_ENABLE_CONNECTION_REPORTS'])) {
    reportRespond(503, ['ok'=>false,'error'=>'service_unavailable']);
}

$contentType = strtolower(trim(explode(';', $_SERVER['CONTENT_TYPE'] ?? '')[0]));
if ($contentType !== 'application/json') {
    reportRespond(415, ['ok'=>false,'error'=>'unsupported_media_type']);
}

$token = DeviceAuthService::bearerToken();
if ($token === null) {
    header('WWW-Authenticate: Bearer');
    reportRespond(401, ['ok'=>false,'error'=>'unauthorized']);
}

if ((int)($_SERVER['CONTENT_LENGTH'] ?? 0) > 4096) {
    reportRespond(413, ['ok'=>false,'error'=>'payload_too_large']);
}

$body = file_get_contents('php://input', false, null, 0, 4097);
if ($body === false || strlen($body) > 4096) {
    reportRespond(413, ['ok'=>false,'error'=>'payload_too_large']);
}

try {
    $data = json_decode($body, false, 16, JSON_THROW_ON_ERROR);
} catch (JsonException $e) {
    reportRespond(400, ['ok'=>false,'error'=>'invalid_json']);
}
if (!$data instanceof stdClass) {
    reportRespond(400, ['ok'=>false,'error'=>'invalid_request']);
}

$allowedFields = ['host_id','result','latency_ms','error_type','check_type','media_kind'];
foreach (array_keys(get_object_vars($data)) as $field) {
    if (!in_array($field, $allowedFields, true)) {
        reportRespond(400, ['ok'=>false,'error'=>'unexpected_field']);
    }
}

if (!isset($data->host_id,$data->result) || !is_int($data->host_id) || !is_string($data->result)) {
    reportRespond(400, ['ok'=>false,'error'=>'invalid_request']);
}

$latencyMs = $data->latency_ms ?? null;
$errorType = $data->error_type ?? null;
$checkType = $data->check_type ?? 'api';
$mediaKind = $data->media_kind ?? 'unknown';

if (
    ($latencyMs !== null && !is_int($latencyMs))
    || ($errorType !== null && !is_string($errorType))
    || !is_string($checkType)
    || !in_array($checkType,['api','playback'],true)
    || !is_string($mediaKind)
    || !in_array($mediaKind,['unknown','live','movie','series'],true)
    || ($checkType === 'api' && $mediaKind !== 'unknown')
) {
    reportRespond(400, ['ok'=>false,'error'=>'invalid_request']);
}

$clientIp = DeviceRegistrationService::clientIp();

try {
    $dbPath = dirname(__DIR__) . '/database/wajed.sqlite';
    if (!is_file($dbPath)) throw new RuntimeException('Database unavailable');

    $db = new PDO('sqlite:' . $dbPath, null, null, [
        PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION,
    ]);
    $db->exec('PRAGMA foreign_keys=ON');
    $db->exec('PRAGMA busy_timeout=5000');

    $response = ConnectionReportService::submit(
        $db,
        $token,
        $data->host_id,
        $data->result,
        $latencyMs,
        $errorType,
        $clientIp,
        $checkType,
        $mediaKind
    );

    $status = (int)$response['status'];
    unset($response['status']);

    if ($status === 401) header('WWW-Authenticate: Bearer');
    if ($status === 429) {
        header('Retry-After: ' . (($response['error'] ?? '') === 'report_too_frequent' ? 5 : 60));
    }

    reportRespond($status,$response);
} catch (Throwable $e) {
    error_log('Connection reporting failed: ' . get_class($e));
    reportRespond(503,['ok'=>false,'error'=>'service_unavailable']);
}
