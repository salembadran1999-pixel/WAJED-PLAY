<?php
declare(strict_types=1);

require_once __DIR__ . '/HostSelectionService.php';
require_once __DIR__ . '/HostRoutingSettings.php';

final class HostBulkFailoverService
{
    public static function apply(PDO $db): array
    {
        $features = require dirname(__DIR__) . '/config/features.php';
        $settings = HostRoutingSettings::get($db);
        $startedAt = date('Y-m-d H:i:s');
        if (
            empty($features['WAJED_ENABLE_SMART_ROUTING'])
            || empty($features['WAJED_ENABLE_CONNECTION_REPORTS'])
            || empty($settings['enabled'])
            || empty($settings['network_failover_enabled'])
        ) {
            $stats = ['checked'=>0,'moved'=>0,'waiting'=>0,'skipped'=>0,'incidents'=>0,'errors'=>0,'last_error'=>null];
            self::recordRun($db,$stats,'disabled',$startedAt);
            return $stats;
        }

        $incidents = $db->query("
            SELECT id,host_id,scope,country_code,isp_asn
            FROM host_incidents
            WHERE status='open' AND scope IN ('country','isp','global')
            ORDER BY CASE scope WHEN 'global' THEN 0 WHEN 'country' THEN 1 ELSE 2 END,id
        ")->fetchAll(PDO::FETCH_ASSOC);

        $stats = ['checked'=>0,'moved'=>0,'waiting'=>0,'skipped'=>0,'incidents'=>count($incidents),'errors'=>0,'last_error'=>null];
        foreach ($incidents as $incident) {
            if (self::coveredByBroaderIncident($db,$incident)) {
                $stats['skipped']++;
                continue;
            }
            $devices = self::devicesForIncident($db,$incident);
            foreach ($devices as $device) {
                $stats['checked']++;
                $packageId = (int)$device['package_id'];
                $stmt = $db->prepare("
                    SELECT h.id,h.name,h.base_url,ph.priority
                    FROM package_hosts ph
                    JOIN hosts h ON h.id=ph.host_id
                    JOIN packages p ON p.id=ph.package_id
                    WHERE ph.package_id=? AND ph.is_enabled=1
                      AND h.status='active' AND p.status='active'
                    ORDER BY ph.priority ASC,h.id ASC
                ");
                $stmt->execute([$packageId]);
                $hosts = $stmt->fetchAll(PDO::FETCH_ASSOC);
                if (!$hosts) {
                    $stats['skipped']++;
                    continue;
                }

                $transactionStarted = false;
                try {
                    $db->exec("BEGIN IMMEDIATE");
$transactionStarted = true;
$fresh = $db->prepare("SELECT host_id FROM device_sessions WHERE installation_id=? AND package_id=? AND status='active' AND host_id=? LIMIT 1");
$fresh->execute([$device["installation_id"],$packageId,$device["host_id"]]);
if ($fresh->fetchColumn() === false) { $db->exec("ROLLBACK"); $transactionStarted=false; $stats["skipped"]++; continue; }
$decision = HostSelectionService::select($db,$device,$hosts);
                    self::recordPendingForDevice($db,$device,$decision);
                    $db->exec("COMMIT"); $transactionStarted=false;
                } catch (Throwable $e) {
                    if ($transactionStarted) { $db->exec("ROLLBACK"); } $stats["errors"]++; $stats["last_error"]=get_class($e);
                    error_log('Bulk host failover failed: ' . get_class($e));
                    $stats['skipped']++;
                    continue;
                }

                if (!empty($decision['failover'])) {
                    $stats['moved']++;
                } elseif (($decision['reason'] ?? '') === 'no_verified_healthy_alternative') {
                    $stats['waiting']++;
                } else {
                    $stats['skipped']++;
                }
            }
        }
        self::recordRun($db,$stats,((int)$stats['errors'] > 0) ? 'error' : 'success',$startedAt);
        return $stats;
    }

    private static function coveredByBroaderIncident(PDO $db,array $incident): bool
    {
        $scope = (string)$incident['scope'];
        if ($scope === 'global') return false;

        $stmt = $db->prepare("
            SELECT 1 FROM host_incidents
            WHERE host_id=? AND status='open' AND scope='global'
            LIMIT 1
        ");
        $stmt->execute([(int)$incident['host_id']]);
        if ($stmt->fetchColumn()) return true;

        if ($scope === 'isp') {
            $stmt = $db->prepare("
                SELECT 1 FROM host_incidents
                WHERE host_id=? AND status='open'
                  AND scope='country' AND country_code=?
                LIMIT 1
            ");
            $stmt->execute([(int)$incident['host_id'],(string)$incident['country_code']]);
            return (bool)$stmt->fetchColumn();
        }
        return false;
    }

    public static function recordPendingForDevice(PDO $db,array $device,array $decision): void
    {
        if (!self::tableExists($db,'host_routing_pending')) return;

        $installationId = (string)($device['installation_id'] ?? '');
        $sourceHostId = (int)($device['host_id'] ?? 0);
        $packageId = (int)($device['package_id'] ?? 0);
        $country = strtoupper((string)($decision['country_code'] ?? $device['country_code'] ?? ''));
        $asn = (int)($decision['isp_asn'] ?? $device['isp_asn'] ?? 0);
        if ($installationId === '' || $sourceHostId <= 0) return;

        $find = $db->prepare("
            SELECT id
            FROM host_incidents
            WHERE host_id=? AND status='open'
              AND (
                    scope='global'
                 OR (scope='country' AND country_code=?)
                 OR (scope='isp' AND country_code=? AND isp_asn=?)
              )
            ORDER BY CASE scope WHEN 'global' THEN 0 WHEN 'country' THEN 1 ELSE 2 END
            LIMIT 1
        ");
        $find->execute([$sourceHostId,$country,$country,$asn > 0 ? $asn : -1]);
        $incidentId = (int)($find->fetchColumn() ?: 0);
        if ($incidentId <= 0) return;

        if (!empty($decision['failover'])) {
            $resolve = $db->prepare("
                UPDATE host_routing_pending
                SET status='resolved',resolved_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
                WHERE incident_id=? AND installation_id=? AND status='open'
            ");
            $resolve->execute([$incidentId,$installationId]);
            return;
        }

        if (($decision['reason'] ?? '') !== 'no_verified_healthy_alternative') return;

        $existing = $db->prepare("
            SELECT id FROM host_routing_pending
            WHERE incident_id=? AND installation_id=? AND status='open'
            ORDER BY id DESC LIMIT 1
        ");
        $existing->execute([$incidentId,$installationId]);
        $pendingId = $existing->fetchColumn();

        if ($pendingId) {
            $update = $db->prepare("
                UPDATE host_routing_pending
                SET package_id=?,source_host_id=?,country_code=?,isp_asn=?,
                    reason='no_verified_healthy_alternative',
                    last_attempt_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
                WHERE id=?
            ");
            $update->execute([
                $packageId ?: null,$sourceHostId,$country ?: null,$asn > 0 ? $asn : null,(int)$pendingId
            ]);
        } else {
            $insert = $db->prepare("
                INSERT INTO host_routing_pending(
                    incident_id,installation_id,package_id,source_host_id,
                    country_code,isp_asn,reason,status
                ) VALUES (?,?,?,?,?,?,'no_verified_healthy_alternative','open')
            ");
            $insert->execute([
                $incidentId,$installationId,$packageId ?: null,$sourceHostId,
                $country ?: null,$asn > 0 ? $asn : null,
            ]);
        }
    }

    private static function recordRun(PDO $db,array $stats,string $status,string $startedAt): void
    {
        if (!self::tableExists($db,'host_routing_runs')) return;
        $stmt = $db->prepare("
            INSERT INTO host_routing_runs (
                status,incidents_checked,devices_checked,devices_moved,
                devices_waiting,devices_skipped,error_message,started_at,completed_at
            ) VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
        ");
        $stmt->execute([
            $status,
            (int)($stats['incidents'] ?? 0),
            (int)$stats['checked'],
            (int)$stats['moved'],
            (int)$stats['waiting'],
            (int)$stats['skipped'],
            $stats['last_error'] ?? null,
            $startedAt,
        ]);
    }

    private static function tableExists(PDO $db,string $table): bool
    {
        $stmt = $db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?");
        $stmt->execute([$table]);
        return (bool)$stmt->fetchColumn();
    }

    private static function devicesForIncident(PDO $db,array $incident): array
    {
        $scope = (string)$incident['scope'];
        $hostId = (int)$incident['host_id'];
        $window = '-24 hours';

        $sql = "
            WITH latest_identity AS (
                SELECT installation_id,country_code,isp_asn,isp_name,
                    ROW_NUMBER() OVER (
                        PARTITION BY installation_id
                        ORDER BY created_at DESC,id DESC
                    ) AS rn
                FROM host_connection_reports
                WHERE created_at >= datetime('now',?)
            )
            SELECT
                d.installation_id,
                d.package_id,
                d.host_id,
                CASE WHEN r.installation_id IS NOT NULL THEN r.country_code ELSE d.country_code END AS country_code,
                CASE WHEN r.installation_id IS NOT NULL THEN r.isp_asn ELSE d.isp_asn END AS isp_asn,
                CASE WHEN r.installation_id IS NOT NULL THEN r.isp_name ELSE d.isp_name END AS isp_name
            FROM device_sessions d
            LEFT JOIN latest_identity r
              ON r.installation_id=d.installation_id AND r.rn=1
            WHERE d.status='active'
              AND d.host_id=?
              AND d.package_id IS NOT NULL
              AND d.last_seen_at >= datetime('now','-15 minutes')
        ";
        $stmt = $db->prepare($sql);
        $stmt->execute([$window,$hostId]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        return array_values(array_filter($rows,static function(array $device) use ($incident,$scope): bool {
            if ((string)($device['country_code'] ?? '') !== (string)($incident['country_code'] ?? '')) {
                if ($scope !== 'global') return false;
            }
            if ($scope === 'isp' && (int)($device['isp_asn'] ?? 0) !== (int)$incident['isp_asn']) {
                return false;
            }
            return true;
        }));
    }
}
