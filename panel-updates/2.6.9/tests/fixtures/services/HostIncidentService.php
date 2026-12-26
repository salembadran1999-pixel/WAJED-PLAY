<?php
declare(strict_types=1);

require_once __DIR__ . '/HostRoutingSettings.php';

final class HostIncidentService
{
    public static function refresh(PDO $db): void
    {
        $settings = HostRoutingSettings::get($db);
        $db->beginTransaction();
        try {
            self::process($db, 'country', $settings);
            self::process($db, 'isp', $settings);
            self::processGlobal($db, $settings);
            self::resolveRecoveredIncidents($db, 'country', $settings);
            self::resolveRecoveredIncidents($db, 'isp', $settings);
            $db->commit();
        } catch (Throwable $e) {
            if ($db->inTransaction()) $db->rollBack();
            throw $e;
        }
    }

    private static function process(PDO $db, string $scope, array $settings): void
    {
        $table = $scope === 'isp' ? 'host_isp_health' : 'host_country_health';
        $window = '-' . max(1, min(30, (int)$settings['health_window_minutes'])) . ' minutes';
        $minCustomers = (int)($settings['network_min_customers'] ?? 2);
        $failureRate = (int)$settings['network_failure_rate'];

        $stmt = $db->prepare("
            SELECT t.*
            FROM $table t
            JOIN hosts h ON h.id=t.host_id
            WHERE h.status='active'
              AND t.last_checked_at >= datetime('now',?)
              AND t.reporting_customers >= ?
        ");
        $stmt->execute([$window, $minCustomers]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        foreach ($rows as $row) {
            $asn = $scope === 'isp' ? (int)$row['isp_asn'] : null;
            $isp = $scope === 'isp' ? ($row['isp_name'] ?? null) : null;
            $customers = (int)$row['reporting_customers'];
            $affected = (int)$row['affected_customers'];
            $rate = $customers > 0 ? round(100 * $affected / $customers, 2) : 0.0;

            $find = $db->prepare("
                SELECT id,started_at
                FROM host_incidents
                WHERE host_id=? AND scope=? AND country_code=?
                  AND COALESCE(isp_asn,0)=CAST(? AS INTEGER)
                  AND status='open'
                ORDER BY id DESC LIMIT 1
            ");
            $find->execute([
                (int)$row['host_id'],
                $scope,
                (string)$row['country_code'],
                $asn ?? 0,
            ]);
            $incident = $find->fetch(PDO::FETCH_ASSOC);

            $confirmed = (
                $row['status'] === 'unreachable'
                && $customers >= $minCustomers
                && $affected >= $minCustomers
                && $rate >= $failureRate
                && ($scope !== 'country' || (int)($row['failed_asns'] ?? 0) >= 2)
            );

            if ($confirmed) {
                if ($incident) {
                    $update = $db->prepare("
                        UPDATE host_incidents
                        SET affected_devices=?,affected_customers=?,failure_rate=?,error_type='confirmed_customer_outage'
                        WHERE id=?
                    ");
                    $update->execute([
                        (int)$row['affected_devices'],
                        (int)$row['affected_customers'],
                        $rate,
                        (int)$incident['id'],
                    ]);
                } else {
                    $insert = $db->prepare("
                        INSERT INTO host_incidents (
                            host_id,scope,country_code,isp_asn,isp_name,
                            status,affected_devices,affected_customers,failure_rate,error_type
                        ) VALUES (?,?,?,?,?,'open',?,?,?, 'confirmed_customer_outage')
                    ");
                    $insert->execute([
                        (int)$row['host_id'],
                        $scope,
                        (string)$row['country_code'],
                        $asn,
                        $isp,
                        (int)$row['affected_devices'],
                        (int)$row['affected_customers'],
                        $rate,
                    ]);
                }
                continue;
            }

            // Do not close an incident because reports merely stopped.
            // Require fresh positive evidence from multiple subscriptions.
            if (
                $incident
                && in_array($row['status'], ['healthy','slow'], true)
                && (int)$row['affected_customers'] === 0
                && (int)$row['successful_customers'] >= $minCustomers
                && ($scope !== 'country' || (int)($row['successful_asns'] ?? 0) >= 2)
                && !empty($row['last_success_at'])
                && $row['last_success_at'] > $incident['started_at']
            ) {
                $resolve = $db->prepare("
                    UPDATE host_incidents
                    SET status='resolved',resolved_at=CURRENT_TIMESTAMP
                    WHERE id=? AND status='open'
                ");
                $resolve->execute([(int)$incident['id']]);
                self::resolvePending($db,(int)$incident['id']);
            }
        }
    }

    /**
     * Recovery sweep independent of the incident-detection loop.
     *
     * The health tables are the source of truth: an incident is resolved only
     * when fresh, successful playback evidence meets the configured customer
     * threshold. Country incidents additionally require two successful ASNs.
     */
    private static function resolveRecoveredIncidents(PDO $db, string $scope, array $settings): void
    {
        $table = $scope === 'isp' ? 'host_isp_health' : 'host_country_health';
        $window = '-' . max(1, min(30, (int)$settings['health_window_minutes'])) . ' minutes';
        $minCustomers = (int)($settings['network_min_customers'] ?? 2);

        $sql = "
            SELECT i.id
            FROM host_incidents i
            JOIN $table h
              ON h.host_id=i.host_id
             AND UPPER(TRIM(h.country_code))=UPPER(TRIM(i.country_code))
            WHERE i.scope=?
              AND i.status='open'
              AND h.status IN ('healthy','slow')
              AND h.last_checked_at IS NOT NULL
              AND h.last_checked_at >= datetime('now',?)
              AND h.reporting_customers >= ?
              AND h.successful_customers >= ?
              AND h.affected_customers=0
              AND h.last_success_at IS NOT NULL
              AND datetime(h.last_success_at) > datetime(i.started_at)
        ";

        if ($scope === 'country') {
            $sql .= " AND h.successful_asns >= 2";
        } else {
            $sql .= " AND h.isp_asn=i.isp_asn";
        }

        $stmt = $db->prepare($sql);
        $stmt->execute([$scope,$window,$minCustomers,$minCustomers]);
        $ids = array_map('intval',$stmt->fetchAll(PDO::FETCH_COLUMN));

        if (!$ids) return;

        $resolve = $db->prepare("
            UPDATE host_incidents
            SET status='resolved',resolved_at=CURRENT_TIMESTAMP
            WHERE id=? AND status='open'
        ");

        foreach ($ids as $incidentId) {
            $resolve->execute([$incidentId]);
            if ($resolve->rowCount() > 0) {
                self::resolvePending($db,$incidentId);
            }
        }
    }

    private static function processGlobal(PDO $db, array $settings): void
    {
        $window = '-' . max(1, min(30, (int)$settings['health_window_minutes'])) . ' minutes';
        $minCustomers = (int)($settings['network_min_customers'] ?? 2);

        $stmt = $db->prepare("
            SELECT
                h.id AS host_id,
                COUNT(c.country_code) AS country_count,
                SUM(CASE WHEN c.status='unreachable'
                          AND c.reporting_customers >= ?
                          AND c.affected_customers >= ?
                         THEN 1 ELSE 0 END) AS unreachable_countries,
                SUM(COALESCE(c.reporting_devices,0)) AS reporting_devices,
                SUM(COALESCE(c.affected_devices,0)) AS affected_devices,
                SUM(COALESCE(c.affected_customers,0)) AS affected_customers,
                SUM(COALESCE(c.failed_reports,0)) AS failed_reports
            FROM hosts h
            LEFT JOIN host_country_health c
              ON c.host_id=h.id
             AND c.last_checked_at >= datetime('now',?)
             AND c.reporting_customers >= ?
            WHERE h.status='active'
            GROUP BY h.id
        ");
        $stmt->execute([$minCustomers,$minCustomers,$window,$minCustomers]);

        foreach ($stmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
            $hostId = (int)$row['host_id'];
            $find = $db->prepare("
                SELECT id,started_at FROM host_incidents
                WHERE host_id=? AND scope='global' AND status='open'
                ORDER BY id DESC LIMIT 1
            ");
            $find->execute([$hostId]);
            $incident = $find->fetch(PDO::FETCH_ASSOC);

            $count = (int)$row['country_count'];
            $failed = (int)$row['unreachable_countries'];
            $globalOutage = $count >= 3 && $failed === $count;
            $rate = round(
                100 * (int)$row['failed_reports'] / max(1,(int)$row['reporting_devices']),
                2
            );

            if ($globalOutage) {
                if ($incident) {
                    $update = $db->prepare("
                        UPDATE host_incidents
                        SET affected_devices=?,affected_customers=?,failure_rate=?
                        WHERE id=?
                    ");
                    $update->execute([(int)$row['affected_devices'],(int)$row['affected_customers'],$rate,(int)$incident['id']]);
                } else {
                    $insert = $db->prepare("
                        INSERT INTO host_incidents (
                            host_id,scope,country_code,isp_asn,isp_name,status,
                            affected_devices,affected_customers,failure_rate,error_type
                        ) VALUES (?,'global',NULL,NULL,NULL,'open',?,?,?, 'confirmed_global_outage')
                    ");
                    $insert->execute([$hostId,(int)$row['affected_devices'],(int)$row['affected_customers'],$rate]);
                }
            } elseif ($incident) {
                $recovery = $db->prepare("
                    SELECT COUNT(*) AS eligible,
                        SUM(CASE WHEN status IN ('healthy','slow')
                                  AND affected_customers=0
                                  AND successful_customers >= ?
                                  AND successful_asns >= 2
                                  AND last_success_at > ?
                                 THEN 1 ELSE 0 END) AS recovered
                    FROM host_country_health
                    WHERE host_id=?
                      AND last_checked_at >= datetime('now',?)
                      AND reporting_customers >= ?
                ");
                $recovery->execute([
                    $minCustomers,
                    $incident['started_at'],
                    $hostId,
                    $window,
                    $minCustomers,
                ]);
                $state = $recovery->fetch(PDO::FETCH_ASSOC);
                if ((int)$state['eligible'] >= 3 && (int)$state['recovered'] === (int)$state['eligible']) {
                    $resolve = $db->prepare("
                        UPDATE host_incidents
                        SET status='resolved',resolved_at=CURRENT_TIMESTAMP
                        WHERE id=? AND status='open'
                    ");
                    $resolve->execute([(int)$incident['id']]);
                    self::resolvePending($db,(int)$incident['id']);
                }
            }
        }
    }

    private static function resolvePending(PDO $db,int $incidentId): void
    {
        $table = $db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name='host_routing_pending'");
        $table->execute();
        if (!$table->fetchColumn()) return;
        $stmt = $db->prepare("
            UPDATE host_routing_pending
            SET status='resolved',resolved_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
            WHERE incident_id=? AND status='open'
        ");
        $stmt->execute([$incidentId]);
    }
}
