<?php
declare(strict_types=1);

require_once __DIR__ . '/HostRoutingSettings.php';

final class HostHealthService
{
    private const SLOW_MS = 2000;
    private const MAX_ACCEPTABLE_FAILOVER_LATENCY_MS = 5000;

    public static function refresh(PDO $db): void
    {
        $settings = HostRoutingSettings::get($db);
        $db->beginTransaction();
        try {
            self::aggregate($db, false, $settings);
            self::aggregate($db, true, $settings);
            $db->commit();
        } catch (Throwable $e) {
            if ($db->inTransaction()) $db->rollBack();
            throw $e;
        }
    }

    private static function aggregate(PDO $db, bool $byIsp, array $settings): void
    {
        $table = $byIsp ? 'host_isp_health' : 'host_country_health';
        $networkPartitionR = $byIsp ? ',r.isp_asn' : '';
        $networkPartitionPlain = $byIsp ? ',isp_asn' : '';
        $customerGroup = $byIsp
            ? 'host_id,country_code,isp_asn,package_id'
            : 'host_id,country_code,package_id';
        $reportGroup = $byIsp
            ? 'host_id,country_code,isp_asn'
            : 'host_id,country_code';
        $ispNameCustomer = $byIsp ? ',MAX(isp_name) AS isp_name' : '';
        $ispNameAggregate = $byIsp ? ',MAX(isp_name) AS isp_name' : '';
        $extra = $byIsp ? 'AND r.isp_asn > 0' : '';
        $window = '-' . max(1, min(30, (int)$settings['health_window_minutes'])) . ' minutes';

        $failedAsnsCte = $byIsp ? '' : ",
        country_network_evidence AS (
            SELECT d.host_id,d.country_code,
                   COUNT(DISTINCT CASE
                       WHEN c.customer_result='failure' AND d.result='failure'
                       THEN d.isp_asn END) AS failed_asns,
                   COUNT(DISTINCT CASE
                       WHEN c.customer_result='success' AND d.result='success'
                       THEN d.isp_asn END) AS successful_asns
            FROM device_latest d
            JOIN customers c
              ON c.host_id=d.host_id
             AND c.country_code=d.country_code
             AND c.package_id=d.package_id
            WHERE d.isp_asn IS NOT NULL
              AND d.isp_asn > 0
            GROUP BY d.host_id,d.country_code
        )";

        $failedAsnsSelect = $byIsp
            ? '0 AS failed_asns,0 AS successful_asns'
            : 'COALESCE(f.failed_asns,0) AS failed_asns,COALESCE(f.successful_asns,0) AS successful_asns';
        $failedAsnsJoin = $byIsp ? '' : "
            LEFT JOIN country_network_evidence f
              ON f.host_id=a.host_id AND f.country_code=a.country_code";

        $sql = "
        WITH latest_by_type AS (
            SELECT r.*,d.package_id,
                ROW_NUMBER() OVER (
                    PARTITION BY r.host_id,r.country_code $networkPartitionR,
                                 r.installation_id,r.check_type
                    ORDER BY r.created_at DESC,r.id DESC
                ) AS type_rn
            FROM host_connection_reports r
            JOIN hosts h ON h.id=r.host_id
            JOIN device_sessions d ON d.installation_id=r.installation_id
            JOIN packages p ON p.id=d.package_id
            WHERE r.created_at >= datetime('now',?)
              AND r.created_at <= CURRENT_TIMESTAMP
              AND r.country_code IS NOT NULL
              AND length(r.country_code)=2
              AND d.package_id IS NOT NULL
              AND r.check_type='playback'
              AND (
                    r.result='success'
                    OR r.error_type IN (
                        'timeout','connection_timeout','stream_timeout',
                        'dns','dns_failure','connection_refused','socket_closed',
                        'network_unavailable','tls','tls_error','http_403',
                        'http_429','http_5xx','http_502','http_503','http_504',
                        'empty_response','connection_reset','connect_timeout'
                    )
              )
              AND h.status='active'
              AND d.status='active'
              AND p.status='active'
              AND EXISTS (
                  SELECT 1 FROM package_hosts ph
                  WHERE ph.host_id=r.host_id
                    AND ph.package_id=d.package_id
                    AND ph.is_enabled=1
              )
              $extra
        ),
        latest AS (
            SELECT *,
                ROW_NUMBER() OVER (
                    PARTITION BY host_id,country_code $networkPartitionPlain,installation_id
                    ORDER BY created_at DESC,id DESC
                ) AS rn
            FROM latest_by_type
            WHERE type_rn=1
        ),
        device_latest AS (
            SELECT * FROM latest WHERE rn=1
        ),
        customers AS (
            SELECT
                host_id,country_code
                $networkPartitionPlain
                ,package_id,
                COUNT(*) AS device_count,
                SUM(CASE WHEN result='failure' THEN 1 ELSE 0 END) AS failed_device_count,
                SUM(CASE WHEN result='success' THEN 1 ELSE 0 END) AS successful_device_count,
                CASE
                    WHEN SUM(CASE WHEN result='failure' THEN 1 ELSE 0 END)=COUNT(*) THEN 'failure'
                    WHEN SUM(CASE WHEN result='success' THEN 1 ELSE 0 END)=COUNT(*) THEN 'success'
                    ELSE 'mixed'
                END AS customer_result,
                AVG(CASE WHEN result='success' THEN latency_ms END) AS latency,
                MAX(CASE WHEN result='success' THEN created_at END) AS last_success,
                MAX(CASE WHEN result='failure' THEN created_at END) AS last_failure,
                MAX(created_at) AS last_checked
                $ispNameCustomer
            FROM device_latest
            GROUP BY $customerGroup
        ),
        aggregated AS (
            SELECT
                host_id,country_code
                $networkPartitionPlain
                ,COUNT(*) AS reporting_customers,
                SUM(CASE WHEN customer_result='success' THEN 1 ELSE 0 END) AS successful_customers,
                SUM(CASE WHEN customer_result='failure' THEN 1 ELSE 0 END) AS affected_customers,
                SUM(device_count) AS reporting_devices,
                SUM(failed_device_count) AS failed_reports,
                SUM(successful_device_count) AS successful_reports,
                SUM(CASE WHEN customer_result='failure' THEN device_count ELSE 0 END) AS affected_devices,
                AVG(latency) AS average_latency_ms,
                MAX(last_success) AS last_success_at,
                MAX(last_failure) AS last_failure_at,
                MAX(last_checked) AS last_checked_at
                $ispNameAggregate
            FROM customers
            GROUP BY $reportGroup
        )
        $failedAsnsCte
        SELECT a.*,$failedAsnsSelect
        FROM aggregated a
        $failedAsnsJoin
        ";

        $stmt = $db->prepare($sql);
        $stmt->execute([$window]);
        $rows = $stmt->fetchAll(PDO::FETCH_ASSOC);

        $minCustomers = (int)($settings['network_min_customers'] ?? 2);
        $failureRate = (int)$settings['network_failure_rate'];

        foreach ($rows as $row) {
            $customers = (int)$row['reporting_customers'];
            $affected = (int)$row['affected_customers'];
            $successfulCustomers = (int)$row['successful_customers'];
            $mixedCustomers = max(0,$customers - $affected - $successfulCustomers);
            $rate = $customers > 0 ? ($affected / $customers) * 100 : 0.0;
            $crossProviderCountryOutage = $byIsp || (int)$row['failed_asns'] >= 2;

            $status = 'unknown';
            if (
                $customers >= $minCustomers
                && $rate >= $failureRate
                && $crossProviderCountryOutage
            ) {
                $status = 'unreachable';
            } elseif ($affected > 0 || $mixedCustomers > 0) {
                $status = 'degraded';
            } elseif ($customers < $minCustomers) {
                $status = 'unknown';
            } elseif (
                (int)$row['successful_customers'] > 0
                && $row['average_latency_ms'] !== null
                && (float)$row['average_latency_ms'] >= self::SLOW_MS
            ) {
                $status = 'slow';
            } elseif ((int)$row['successful_customers'] > 0) {
                $status = 'healthy';
            }

            $data = [
                'host_id' => (int)$row['host_id'],
                'country_code' => (string)$row['country_code'],
                'status' => $status,
                'total_reports' => (int)$row['reporting_devices'],
                'successful_reports' => (int)$row['successful_reports'],
                'failed_reports' => (int)$row['failed_reports'],
                'affected_devices' => (int)$row['affected_devices'],
                'reporting_devices' => (int)$row['reporting_devices'],
                'reporting_customers' => $customers,
                'successful_customers' => (int)$row['successful_customers'],
                'affected_customers' => $affected,
                'failed_asns' => (int)$row['failed_asns'],
                'successful_asns' => (int)$row['successful_asns'],
                'average_latency_ms' => $row['average_latency_ms'],
                'last_success_at' => $row['last_success_at'],
                'last_failure_at' => $row['last_failure_at'],
                'last_checked_at' => $row['last_checked_at'],
            ];
            $keys = ['host_id','country_code'];
            if ($byIsp) {
                $data['isp_asn'] = (int)$row['isp_asn'];
                $data['isp_name'] = $row['isp_name'] ?? null;
                $keys[] = 'isp_asn';
            }

            $columns = array_keys($data);
            $updates = [];
            foreach ($columns as $column) {
                if (in_array($column, $keys, true)) continue;
                if (in_array($column, ['last_success_at','last_failure_at'], true)) {
                    $updates[] = "$column=COALESCE(excluded.$column,$table.$column)";
                } else {
                    $updates[] = "$column=excluded.$column";
                }
            }

            $insert = $db->prepare(
                "INSERT INTO $table (" . implode(',', $columns) . ")
                 VALUES (" . implode(',', array_fill(0, count($columns), '?')) . ")
                 ON CONFLICT (" . implode(',', $keys) . ")
                 DO UPDATE SET " . implode(',', $updates)
            );
            $insert->execute(array_values($data));
        }

        $db->exec("
            UPDATE $table
            SET status='unknown'
            WHERE last_checked_at IS NULL
               OR last_checked_at < datetime('now','-10 minutes')
               OR host_id IN (SELECT id FROM hosts WHERE status<>'active')
        ");
    }
}
