<?php
declare(strict_types=1);

require_once __DIR__ . '/DeviceAuthService.php';
require_once __DIR__ . '/GeoIpService.php';
require_once __DIR__ . '/HostSelectionService.php';

final class ConnectionReportService
{
    private const MAX_REPORTS_PER_MINUTE = 30;
    private const API_MIN_INTERVAL = 30;
    private const PLAYBACK_MIN_INTERVAL = 5;
    private const MAX_LATENCY_MS = 60000;

    public static function submit(
        PDO $db,
        string $token,
        int $hostId,
        string $result,
        ?int $latencyMs = null,
        ?string $errorType = null,
        ?string $clientIp = null,
        string $checkType = 'api',
        string $mediaKind = 'unknown'
    ): array {
        if (
            $hostId <= 0
            || !in_array($result, ['success','failure'], true)
            || !in_array($checkType, ['api','playback'], true)
            || !in_array($mediaKind, ['unknown','live','movie','series'], true)
            || ($checkType === 'api' && $mediaKind !== 'unknown')
            || ($latencyMs !== null && ($latencyMs < 0 || $latencyMs > self::MAX_LATENCY_MS))
            || ($errorType !== null && !preg_match('/^[a-z0-9_-]{1,64}$/D', $errorType))
            || ($result === 'success' && $errorType !== null)
        ) {
            return self::failure(400, 'invalid_report');
        }

        $reportId = 0;
        $installationId = '';
        $packageId = 0;
        $geo = ['country_code'=>null,'isp_name'=>null,'isp_asn'=>null];

        $db->exec('BEGIN IMMEDIATE');
        try {
            $device = DeviceAuthService::authenticate($db, $token);
            if (!$device) {
                $db->exec('ROLLBACK');
                return self::failure(401, 'unauthorized');
            }

            $installationId = (string)$device['installation_id'];
            $packageId = (int)$device['package_id'];

            $stmt = $db->prepare("
                SELECT h.id
                FROM hosts h
                JOIN package_hosts ph ON ph.host_id=h.id
                JOIN packages p ON p.id=ph.package_id
                WHERE h.id=? AND p.id=?
                  AND h.status='active'
                  AND p.status='active'
                  AND ph.is_enabled=1
                LIMIT 1
            ");
            $stmt->execute([$hostId, $packageId]);
            if ($stmt->fetchColumn() === false) {
                $db->exec('ROLLBACK');
                return self::failure(403, 'host_not_allowed');
            }

            $stmt = $db->prepare("
                SELECT COUNT(*)
                FROM host_connection_reports
                WHERE installation_id=?
                  AND created_at >= datetime('now','-1 minute')
            ");
            $stmt->execute([$installationId]);
            if ((int)$stmt->fetchColumn() >= self::MAX_REPORTS_PER_MINUTE) {
                $db->exec('ROLLBACK');
                return self::failure(429, 'report_limit_exceeded');
            }

            $minInterval = $checkType === 'playback'
                ? self::PLAYBACK_MIN_INTERVAL
                : self::API_MIN_INTERVAL;

            $stmt = $db->prepare("
                SELECT id
                FROM host_connection_reports
                WHERE installation_id=?
                  AND host_id=?
                  AND check_type=?
                  AND created_at > datetime('now',?)
                LIMIT 1
            ");
            $stmt->execute([
                $installationId,
                $hostId,
                $checkType,
                '-' . $minInterval . ' seconds',
            ]);
            if ($stmt->fetchColumn() !== false) {
                $db->exec('ROLLBACK');
                return self::failure(429, 'report_too_frequent');
            }

            $geo = GeoIpService::resolve($clientIp ?? '');

            $stmt = $db->prepare("
                INSERT INTO host_connection_reports (
                    host_id,installation_id,country_code,isp_name,isp_asn,
                    result,check_type,error_type,latency_ms,created_at
                ) VALUES (?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
            ");
            $stmt->execute([
                $hostId,
                $installationId,
                $geo['country_code'],
                $geo['isp_name'],
                $geo['isp_asn'],
                $result,
                $checkType,
                $errorType,
                $latencyMs,
            ]);
            $reportId = (int)$db->lastInsertId();

            $stmt = $db->prepare("
                UPDATE device_sessions
                SET country_code=COALESCE(?,country_code),
                    isp_name=COALESCE(?,isp_name),
                    isp_asn=COALESCE(?,isp_asn),
                    last_seen_at=CURRENT_TIMESTAMP
                WHERE installation_id=?
            ");
            $stmt->execute([
                $geo['country_code'],
                $geo['isp_name'],
                $geo['isp_asn'],
                $installationId,
            ]);

            $db->exec('COMMIT');
        } catch (Throwable $e) {
            try { $db->exec("ROLLBACK"); } catch (Throwable $rollbackError) { error_log("Connection report rollback failed: " . get_class($rollbackError)); }
            throw $e;
        }

        // Optional telemetry must not roll back a successfully authenticated report.
        if ($checkType === 'playback') {
            try {
            $db->exec("CREATE TABLE IF NOT EXISTS wajed_playback_diagnostics (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
                installation_id TEXT NOT NULL REFERENCES device_sessions(installation_id) ON DELETE CASCADE,
                media_kind TEXT NOT NULL CHECK(media_kind IN ('live','movie','series','unknown')),
                result TEXT NOT NULL CHECK(result IN ('success','failure')),
                error_type TEXT,
                latency_ms INTEGER CHECK(latency_ms >= 0),
                created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
            )");
            $db->exec('CREATE INDEX IF NOT EXISTS wajed_playback_diag_host_kind ON wajed_playback_diagnostics(host_id,media_kind,created_at)');
                $diag = $db->prepare('INSERT INTO wajed_playback_diagnostics(host_id,installation_id,media_kind,result,error_type,latency_ms) VALUES(?,?,?,?,?,?)');
                $diag->execute([$hostId,$installationId,$mediaKind,$result,$errorType,$latencyMs]);
                // Keep diagnostics bounded without touching the canonical connection-report history.
                $db->prepare("DELETE FROM wajed_playback_diagnostics WHERE host_id=? AND id NOT IN (SELECT id FROM wajed_playback_diagnostics WHERE host_id=? ORDER BY id DESC LIMIT 1000)")
                    ->execute([$hostId,$hostId]);
            } catch (Throwable $e) {
                error_log('Optional playback diagnostics unavailable: ' . get_class($e));
            }
        }

        $routing = null;
        $features = require dirname(__DIR__) . '/config/features.php';

        // Failure reports refresh the country/ISP evidence immediately.
        // Success reports are aggregated by the scheduled monitor; the direct
        // per-device success streak is still used for candidate verification.
        if ($result === 'failure' && self::routingTablesAvailable($db)) {
            try {
                require_once __DIR__ . '/HostHealthService.php';
                require_once __DIR__ . '/HostIncidentService.php';
                HostHealthService::refresh($db);
                HostIncidentService::refresh($db);
            } catch (Throwable $e) {
                error_log('Host health refresh failed: ' . get_class($e));
            }
        }

        if (!empty($features['WAJED_ENABLE_SMART_ROUTING']) && self::routingTablesAvailable($db)) {
            try {
                $routingTransactionStarted=false; $db->exec("BEGIN IMMEDIATE"); $routingTransactionStarted=true;
                $freshDevice = DeviceAuthService::authenticate($db, $token); if (!$freshDevice) { $db->exec("ROLLBACK"); $routingTransactionStarted=false; }
                if ($freshDevice) {
                    if ($result === 'success') {
                        HostSelectionService::markClientRecovered(
                            $db,
                            $installationId,
                            $hostId
                        );
                    }

                    $stmt = $db->prepare("
                        SELECT h.id,h.name,h.base_url,ph.priority
                        FROM package_hosts ph
                        JOIN hosts h ON h.id=ph.host_id
                        JOIN packages p ON p.id=ph.package_id
                        WHERE ph.package_id=?
                          AND ph.is_enabled=1
                          AND h.status='active' AND p.status='active'
                        ORDER BY ph.priority ASC,h.id ASC
                    ");
                    $stmt->execute([(int)$freshDevice['package_id']]);
                    $hosts = $stmt->fetchAll(PDO::FETCH_ASSOC);

                    
                    try {
                        $decision = HostSelectionService::select($db, $freshDevice, $hosts);
                        require_once __DIR__ . '/HostBulkFailoverService.php';
                        HostBulkFailoverService::recordPendingForDevice($db,$freshDevice,$decision);
                        $db->exec("COMMIT"); $routingTransactionStarted=false;

                        $selected = $decision['selected_host'] ?? null;
                        $routing = [
                            'failover' => (bool)($decision['failover'] ?? false),
                            'reason' => (string)($decision['reason'] ?? 'no_route_decision'),
                            'country_code' => $decision['country_code'] ?? $geo['country_code'],
                            'isp_asn' => $decision['isp_asn'] ?? $geo['isp_asn'],
                            'selected_host' => $selected ? [
                                'id' => (int)$selected['id'],
                                'name' => (string)$selected['name'],
                                'base_url' => (string)$selected['base_url'],
                                'health_status' => (string)($selected['health_status'] ?? 'unknown'),
                                'average_latency_ms' => $selected['average_latency_ms'] ?? null,
                            ] : null,
                        ];
                    } catch (Throwable $e) {
                        
                        throw $e;
                    }
                }
            } catch (Throwable $e) {
                if (!empty($routingTransactionStarted)) { try { $db->exec("ROLLBACK"); } catch (Throwable $ignored) {} }
                error_log('Smart routing decision failed: ' . get_class($e));
            }
        }

        return [
            'ok' => true,
            'status' => 201,
            'report_id' => $reportId,
            'host_routing' => $routing,
        ];
    }

    public static function playbackSummary(PDO $db, int $hostId): array
    {
        try {
            $exists = $db->query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='wajed_playback_diagnostics'")->fetchColumn();
            if (!$exists) return [];
            $q = $db->prepare("SELECT media_kind,result,error_type,COUNT(*) AS total,MAX(created_at) AS latest
                FROM wajed_playback_diagnostics WHERE host_id=? AND created_at>=datetime('now','-30 days')
                GROUP BY media_kind,result,error_type ORDER BY media_kind,result,error_type");
            $q->execute([$hostId]);
            return $q->fetchAll(PDO::FETCH_ASSOC);
        } catch (Throwable $e) { return []; }
    }

    private static function routingTablesAvailable(PDO $db): bool
    {
        foreach ([
            'host_routing_settings',
            'host_client_incidents',
            'host_connection_reports',
            'host_failover_events',
            'host_country_health',
            'host_isp_health',
            'host_incidents',
        ] as $table) {
            if (!self::tableExists($db, $table)) return false;
        }
        return true;
    }

    private static function tableExists(PDO $db, string $table): bool
    {
        $stmt = $db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?");
        $stmt->execute([$table]);
        return (bool)$stmt->fetchColumn();
    }

    private static function failure(int $status, string $error): array
    {
        return ['ok'=>false,'status'=>$status,'error'=>$error];
    }
}
