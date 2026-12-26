<?php
declare(strict_types=1);

require_once __DIR__ . '/HostRoutingSettings.php';
require_once __DIR__.'/FeatureControls.php';

final class HostSelectionService
{
    private const TRANSPORT_ERRORS = [
        'timeout','connection_timeout','stream_timeout','dns','dns_failure',
        'connection_refused','socket_closed','network_unavailable','tls',
        'tls_error','http_403','http_429','http_5xx','http_502','http_503',
        'http_504','empty_response','connection_reset','connect_timeout',
    ];

    public static function select(PDO $db, array $device, array $hosts): array
    {
        if (!$hosts) {
            return ['selected_host'=>null,'failover'=>false,'reason'=>'no_hosts'];
        }

        $installationId = (string)($device['installation_id'] ?? '');
        $packageId = (int)($device['package_id'] ?? 0);
        $currentHostId = (int)($device['host_id'] ?? 0);
        $settings = HostRoutingSettings::get($db);
        $flags=FeatureControls::values($db)['features'];
        $mode = !empty($flags['WAJED_ENABLE_SMART_ROUTING']) && !empty($flags['WAJED_ENABLE_CONNECTION_REPORTS'])
            ? HostRoutingSettings::mode($settings) : 'OFF';
        [$country,$asn,$ispName] = self::networkIdentity($db,$device);

        $current = self::findHost($hosts,$currentHostId);

        if (!$current && $currentHostId > 0) {
            return ['selected_host'=>null,'failover'=>false,'reason'=>'existing_host_unavailable'];
        }

        if (!$current) {
            $initial = self::lowestPriority($hosts);
            if ($initial && $installationId !== '' && $packageId > 0) {
                self::assignHost($db,$installationId,$packageId,(int)$initial['id'],$currentHostId);
            }
            return [
                'selected_host'=>self::publicHost($initial,'initial'),
                'failover'=>false,
                'reason'=>'initial_assignment',
                'country_code'=>$country,
                'isp_asn'=>$asn,
            ];
        }

        if ($mode === 'OFF') {
            return [
                'selected_host'=>self::publicHost($current,'current'),
                'failover'=>false,
                'reason'=>'smart_routing_disabled',
                'country_code'=>$country,
                'isp_asn'=>$asn,
            ];
        }

        $currentId = (int)$current['id'];
        $clientFailure = !empty($settings['client_failover_enabled'])
            ? self::recentClientFailure(
                $db,
                $installationId,
                $currentId,
                (int)$settings['client_failure_threshold'],
                (int)$settings['client_failure_window_seconds']
            )
            : null;

        $currentScope = !empty($settings['network_failover_enabled'])
            ? self::openIncidentScope($db,$currentId,$country,$asn)
            : null;
        $currentHealth = self::networkHealth($db,$currentId,$country,$asn,(int)$settings['health_window_minutes']);
        $effectiveScope = null;
        if (!empty($settings['network_failover_enabled'])) {
            $effectiveScope = $currentScope;
            if ($effectiveScope === null && ($currentHealth['country_status'] ?? '') === 'unreachable') {
                $effectiveScope = 'country';
            } elseif ($effectiveScope === null && ($currentHealth['isp_status'] ?? '') === 'unreachable') {
                $effectiveScope = 'isp';
            }
        }
        $currentNetworkBlocked = $effectiveScope !== null
            || (!empty($settings['network_failover_enabled'])
                && ($currentHealth['status'] ?? 'unknown') === 'unreachable');

        if ($clientFailure && !$currentNetworkBlocked) {
            self::openClientIncident($db,$device,$currentId,$country,$asn,$ispName,$clientFailure);
        }

        if (!$currentNetworkBlocked && !$clientFailure) {
            return [
                'selected_host'=>self::publicHost($current,$currentHealth['status'] ?? 'unknown',isset($currentHealth['average_latency_ms']) ? (float)$currentHealth['average_latency_ms'] : null),
                'failover'=>false,
                'reason'=>'keep_current_host',
                'country_code'=>$country,
                'isp_asn'=>$asn,
            ];
        }

        if (
            $clientFailure
            && !$currentNetworkBlocked
            && self::withinClientCooldown(
                $db,$installationId,(int)$settings['client_failover_cooldown_seconds']
            )
        ) {
            return [
                'selected_host'=>self::publicHost($current,$currentHealth['status'] ?? 'unknown',isset($currentHealth['average_latency_ms']) ? (float)$currentHealth['average_latency_ms'] : null),
                'failover'=>false,
                'reason'=>'client_failover_cooldown',
                'country_code'=>$country,
                'isp_asn'=>$asn,
            ];
        }

        $eligible = [];
        foreach ($hosts as $host) {
            $hostId = (int)$host['id'];
            if ($hostId === $currentId) continue;

            $candidate = self::candidateHealth(
                $db,
                $hostId,
                $installationId,
                $country,
                $asn,
                (int)$settings['health_window_minutes'],
                (int)($settings['network_min_customers'] ?? 2),
                $effectiveScope
            );
            if (!$candidate['verified']) continue;
            if (!empty($settings['network_failover_enabled'])
                && self::openIncidentScope($db,$hostId,$country,$asn) !== null) {
                continue;
            }

            $latency = $candidate['latency'] !== null ? (float)$candidate['latency'] : null;
            if ($latency !== null && $latency > 5000) continue;

            $active = self::activeDeviceCount($db,$hostId);
            $priority = (int)($host['priority'] ?? 100);
            $statusRank = $candidate['status'] === 'healthy' ? 0 : 1;
            $latencyScore = $latency ?? 3000.0;
            $score = ($statusRank * 1000000) + ($latencyScore * 10) + ($active * 100) + $priority;

            $eligible[] = [
                'host'=>$host,
                'status'=>$candidate['status'],
                'latency'=>$candidate['latency'],
                'score'=>$score,
            ];
        }

        if (!$eligible) {
            return [
                'selected_host'=>self::publicHost($current,$currentHealth['status'] ?? 'unknown',isset($currentHealth['average_latency_ms']) ? (float)$currentHealth['average_latency_ms'] : null),
                'failover'=>false,
                'reason'=>'no_verified_healthy_alternative',
                'country_code'=>$country,
                'isp_asn'=>$asn,
            ];
        }

        usort($eligible,static fn(array $a,array $b): int => $a['score'] <=> $b['score']);
        $best = $eligible[0];
        $selected = $best['host'];
        $selectedId = (int)$selected['id'];

        $reason = $currentNetworkBlocked
            ? self::networkReason($currentScope,$currentHealth)
            : 'client_failure';

        if ($mode === 'SHADOW') {
            if (self::tableExists($db,'host_routing_shadow_decisions')) {
                $stmt = $db->prepare("INSERT INTO host_routing_shadow_decisions
                    (installation_id,package_id,from_host_id,proposed_host_id,country_code,isp_asn,reason)
                    SELECT ?,?,?,?,?,?,? WHERE NOT EXISTS (
                        SELECT 1 FROM host_routing_shadow_decisions WHERE installation_id=? AND package_id=?
                        AND from_host_id=? AND proposed_host_id=? AND reason=? AND created_at>=datetime('now','-60 seconds'))");
                $stmt->execute([$installationId,$packageId,$currentId,$selectedId,$country,$asn,$reason,
                    $installationId,$packageId,$currentId,$selectedId,$reason]);
            }
            return ['selected_host'=>self::publicHost($current,'unknown'), 'failover'=>false,
                'reason'=>'shadow_proposed', 'country_code'=>$country,'isp_asn'=>$asn];
        }

        self::assignHost($db,$installationId,$packageId,$selectedId,$currentId);

        $stmt = $db->prepare("
            INSERT INTO host_failover_events (
                installation_id,package_id,from_host_id,to_host_id,
                country_code,isp_asn,isp_name,reason,result
            ) VALUES (?,?,?,?,?,?,?,?, 'success')
        ");
        $stmt->execute([
            $installationId,
            $packageId ?: null,
            $currentId,
            $selectedId,
            $country ?: null,
            $asn,
            $ispName,
            $reason,
        ]);

        if ($reason === 'client_failure') {
            $stmt = $db->prepare("
                UPDATE host_client_incidents
                SET status='rerouted',routed_to_host_id=?,updated_at=CURRENT_TIMESTAMP
                WHERE installation_id=? AND host_id=? AND status='open'
            ");
            $stmt->execute([$selectedId,$installationId,$currentId]);
        }

        return [
            'selected_host'=>self::publicHost($selected,$best['status'],$best['latency']),
            'failover'=>true,
            'reason'=>$reason,
            'country_code'=>$country,
            'isp_asn'=>$asn,
        ];
    }

    public static function markClientRecovered(PDO $db,string $installationId,int $hostId): void
    {
        if (
            $installationId === ''
            || $hostId <= 0
            || !self::tableExists($db,'host_client_incidents')
        ) {
            return;
        }

        $typeStmt = $db->prepare("
            SELECT check_type
            FROM host_client_incidents
            WHERE installation_id=?
              AND status IN ('open','rerouted')
              AND (host_id=? OR routed_to_host_id=?)
            ORDER BY id DESC LIMIT 1
        ");
        $typeStmt->execute([$installationId,$hostId,$hostId]);
        $checkType = $typeStmt->fetchColumn();
        if (!in_array($checkType,['api','playback'],true)) return;

        $stmt = $db->prepare("
            SELECT result
            FROM host_connection_reports
            WHERE installation_id=? AND host_id=? AND check_type=?
              AND created_at >= datetime('now','-5 minutes')
            ORDER BY created_at DESC,id DESC LIMIT 2
        ");
        $stmt->execute([$installationId,$hostId,$checkType]);
        $rows = $stmt->fetchAll(PDO::FETCH_COLUMN);
        if (count($rows) !== 2 || $rows[0] !== 'success' || $rows[1] !== 'success') return;

        $stmt = $db->prepare("
            UPDATE host_client_incidents
            SET status='resolved',resolved_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
            WHERE installation_id=?
              AND status IN ('open','rerouted')
              AND (host_id=? OR routed_to_host_id=?)
        ");
        $stmt->execute([$installationId,$hostId,$hostId]);
    }

    private static function networkIdentity(PDO $db,array $device): array
    {
        $country = '';
        $asn = null;
        $ispName = '';
        $report = [];

        if (self::tableExists($db,'host_connection_reports')) {
            $stmt = $db->prepare("
                SELECT country_code,isp_asn,isp_name
                FROM host_connection_reports
                WHERE installation_id=?
                  AND created_at >= datetime('now','-24 hours')
                ORDER BY created_at DESC,id DESC LIMIT 1
            ");
            $stmt->execute([(string)($device['installation_id'] ?? '')]);
            $report = $stmt->fetch(PDO::FETCH_ASSOC) ?: [];
        }

        $hasRecentReport = !empty($report);
        if ($hasRecentReport) {
            if (preg_match('/^[A-Z]{2}$/D',(string)($report['country_code'] ?? ''))) {
                $country = (string)$report['country_code'];
            }
            if ((int)($report['isp_asn'] ?? 0) > 0) $asn = (int)$report['isp_asn'];
            if (!empty($report['isp_name'])) $ispName = (string)$report['isp_name'];
        } else {
            if (preg_match('/^[A-Z]{2}$/D',(string)($device['country_code'] ?? ''))) {
                $country = strtoupper((string)$device['country_code']);
            }
            if ((int)($device['isp_asn'] ?? 0) > 0) $asn = (int)$device['isp_asn'];
            if (!empty($device['isp_name'])) $ispName = (string)$device['isp_name'];

            if (($country === '' || $asn === null) && self::tableExists($db,'device_identities')) {
                $stmt = $db->prepare("SELECT country_code,isp_asn,isp_name FROM device_identities WHERE installation_id=? LIMIT 1");
                $stmt->execute([(string)($device['installation_id'] ?? '')]);
                $identity = $stmt->fetch(PDO::FETCH_ASSOC) ?: [];
                if ($country === '' && preg_match('/^[A-Z]{2}$/D',(string)($identity['country_code'] ?? ''))) {
                    $country = (string)$identity['country_code'];
                }
                if ($asn === null && (int)($identity['isp_asn'] ?? 0) > 0) $asn = (int)$identity['isp_asn'];
                if ($ispName === '' && !empty($identity['isp_name'])) $ispName = (string)$identity['isp_name'];
            }
        }

        return [$country,$asn,$ispName !== '' ? $ispName : null];
    }

    private static function networkHealth(PDO $db,int $hostId,string $country,?int $asn,int $windowMinutes): array
    {
        $isp = ($country !== '' && $asn !== null)
            ? self::health($db,'host_isp_health',$hostId,$country,$asn,$windowMinutes)
            : null;
        $countryHealth = $country !== ''
            ? self::health($db,'host_country_health',$hostId,$country,null,$windowMinutes)
            : null;

        if ($isp && ($isp['status'] ?? 'unknown') !== 'unknown') {
            $preferred = $isp;
            $preferredScope = 'isp';
        } elseif ($countryHealth) {
            $preferred = $countryHealth;
            $preferredScope = 'country';
        } else {
            $preferred = $isp;
            $preferredScope = $isp ? 'isp' : 'unknown';
        }
        return [
            'status'=>$preferred['status'] ?? 'unknown',
            'average_latency_ms'=>$preferred['average_latency_ms'] ?? null,
            'scope'=>$preferredScope,
            'isp_status'=>$isp['status'] ?? 'unknown',
            'country_status'=>$countryHealth['status'] ?? 'unknown',
        ];
    }

    private static function candidateHealth(
        PDO $db,
        int $hostId,
        string $installationId,
        string $country,
        ?int $asn,
        int $windowMinutes,
        int $minCustomers,
        ?string $requiredScope
    ): array {
        // For an individual or ISP outage, two successful playback tests from
        // this exact installation are direct evidence for that customer.
        if (
            !in_array($requiredScope,['country','global'],true)
            && $installationId !== ''
            && self::recentClientSuccess($db,$installationId,$hostId,$country,$asn)
        ) {
            return ['verified'=>true,'status'=>'healthy','latency'=>null,'source'=>'same_client_playback_probe'];
        }

        if ($country === '') {
            return ['verified'=>false,'status'=>'unknown','latency'=>null,'source'=>'no_network_identity'];
        }

        $countryPlayback = null;
        if (in_array($requiredScope,['country','global'],true) || $asn === null) {
            $countryPlayback = self::playbackEvidence($db,$hostId,$country,null,$windowMinutes);
            if (
                $countryPlayback['reporting_customers'] < $minCustomers
                || $countryPlayback['successful_customers'] < $minCustomers
                || $countryPlayback['affected_customers'] > 0
                || $countryPlayback['mixed_customers'] > 0
                || (
                    in_array($requiredScope,['country','global'],true)
                    && $countryPlayback['successful_asns'] < 2
                )
            ) {
                return ['verified'=>false,'status'=>'unknown','latency'=>null,'source'=>'country_playback_not_verified'];
            }
        }

        if ($asn !== null) {
            $ispPlayback = self::playbackEvidence($db,$hostId,$country,$asn,$windowMinutes);
            if (
                $ispPlayback['reporting_customers'] < $minCustomers
                || $ispPlayback['successful_customers'] < $minCustomers
                || $ispPlayback['affected_customers'] > 0
                || $ispPlayback['mixed_customers'] > 0
            ) {
                return ['verified'=>false,'status'=>'unknown','latency'=>null,'source'=>'isp_playback_not_verified'];
            }

            $latency = $ispPlayback['average_latency_ms']
                ?? ($countryPlayback['average_latency_ms'] ?? null);
        } else {
            $latency = $countryPlayback['average_latency_ms'] ?? null;
        }

        $status = ($latency !== null && $latency >= 2000) ? 'slow' : 'healthy';
        return [
            'verified'=>true,
            'status'=>$status,
            'latency'=>$latency,
            'source'=>in_array($requiredScope,['country','global'],true)
                ? 'country_and_isp_playback_reports'
                : ($asn !== null ? 'isp_playback_reports' : 'country_playback_reports'),
        ];
    }

    private static function playbackEvidence(
        PDO $db,
        int $hostId,
        string $country,
        ?int $asn,
        int $windowMinutes
    ): array {
        $window = '-' . max(1,min(30,$windowMinutes)) . ' minutes';
        $asnFilter = $asn !== null ? 'AND r.isp_asn=?' : '';
        $partition = $asn !== null
            ? 'r.host_id,r.country_code,r.isp_asn,r.installation_id'
            : 'r.host_id,r.country_code,r.installation_id';

        $sql = "
            WITH latest_playback AS (
                SELECT r.host_id,r.country_code,r.isp_asn,r.installation_id,
                       d.package_id,r.result,r.error_type,r.latency_ms,r.created_at,
                       ROW_NUMBER() OVER (
                           PARTITION BY $partition
                           ORDER BY r.created_at DESC,r.id DESC
                       ) AS rn
                FROM host_connection_reports r
                JOIN device_sessions d ON d.installation_id=r.installation_id
                JOIN packages p ON p.id=d.package_id
                WHERE r.host_id=?
                  AND r.country_code=?
                  $asnFilter
                  AND r.check_type='playback'
                  AND r.created_at >= datetime('now',?)
                  AND r.created_at <= CURRENT_TIMESTAMP
                  AND d.status='active'
                  AND d.package_id IS NOT NULL
                  AND p.status='active'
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
                  AND EXISTS (
                      SELECT 1 FROM package_hosts ph
                      WHERE ph.package_id=d.package_id
                        AND ph.host_id=r.host_id
                        AND ph.is_enabled=1
                  )
            ),
            device_latest AS (
                SELECT * FROM latest_playback WHERE rn=1
            ),
            customers AS (
                SELECT package_id,
                    CASE
                        WHEN SUM(CASE WHEN result='failure' THEN 1 ELSE 0 END)=COUNT(*) THEN 'failure'
                        WHEN SUM(CASE WHEN result='success' THEN 1 ELSE 0 END)=COUNT(*) THEN 'success'
                        ELSE 'mixed'
                    END AS customer_result,
                    AVG(CASE WHEN result='success' THEN latency_ms END) AS latency
                FROM device_latest
                GROUP BY package_id
            ),
            network_evidence AS (
                SELECT COUNT(DISTINCT CASE
                    WHEN c.customer_result='success' AND d.result='success'
                    THEN d.isp_asn END) AS successful_asns
                FROM device_latest d
                JOIN customers c ON c.package_id=d.package_id
            )
            SELECT COUNT(*) AS reporting_customers,
                   SUM(CASE WHEN customer_result='success' THEN 1 ELSE 0 END) AS successful_customers,
                   SUM(CASE WHEN customer_result='failure' THEN 1 ELSE 0 END) AS affected_customers,
                   SUM(CASE WHEN customer_result='mixed' THEN 1 ELSE 0 END) AS mixed_customers,
                   AVG(latency) AS average_latency_ms,
                   (SELECT successful_asns FROM network_evidence) AS successful_asns
            FROM customers
        ";
        $params = [$hostId,$country];
        if ($asn !== null) $params[] = $asn;
        $params[] = $window;
        $stmt = $db->prepare($sql);
        $stmt->execute($params);
        $row = $stmt->fetch(PDO::FETCH_ASSOC) ?: [];
        return [
            'reporting_customers'=>(int)($row['reporting_customers'] ?? 0),
            'successful_customers'=>(int)($row['successful_customers'] ?? 0),
            'affected_customers'=>(int)($row['affected_customers'] ?? 0),
            'mixed_customers'=>(int)($row['mixed_customers'] ?? 0),
            'successful_asns'=>(int)($row['successful_asns'] ?? 0),
            'average_latency_ms'=>$row['average_latency_ms'] !== null ? (float)$row['average_latency_ms'] : null,
        ];
    }

    private static function health(PDO $db,string $table,int $hostId,string $country,?int $asn,int $windowMinutes): ?array
    {
        $window = '-' . max(1,min(30,$windowMinutes)) . ' minutes';
        if ($table === 'host_isp_health' && $asn !== null) {
            $stmt = $db->prepare("
                SELECT status,average_latency_ms,last_checked_at,
                       reporting_customers,successful_customers,affected_customers,
                       reporting_devices,affected_devices,failed_asns
                FROM host_isp_health
                WHERE host_id=? AND country_code=? AND isp_asn=?
                  AND last_checked_at>=datetime('now',?)
                LIMIT 1
            ");
            $stmt->execute([$hostId,$country,$asn,$window]);
        } else {
            $stmt = $db->prepare("
                SELECT status,average_latency_ms,last_checked_at,
                       reporting_customers,successful_customers,affected_customers,
                       reporting_devices,affected_devices,failed_asns
                FROM host_country_health
                WHERE host_id=? AND country_code=?
                  AND last_checked_at>=datetime('now',?)
                LIMIT 1
            ");
            $stmt->execute([$hostId,$country,$window]);
        }
        $row = $stmt->fetch(PDO::FETCH_ASSOC);
        return $row ?: null;
    }

    private static function openIncidentScope(PDO $db,int $hostId,string $country,?int $asn): ?string
    {
        $stmt = $db->prepare("
            SELECT scope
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
        $stmt->execute([$hostId,$country,$country,$asn ?? -1]);
        $scope = $stmt->fetchColumn();
        return $scope !== false ? (string)$scope : null;
    }

    private static function recentClientFailure(
        PDO $db,
        string $installationId,
        int $hostId,
        int $threshold,
        int $windowSeconds
    ): ?array {
        if ($installationId === '' || $hostId <= 0) return null;
        $window = '-' . max(30,min(900,$windowSeconds)) . ' seconds';

        $typeStmt = $db->prepare("
            SELECT CASE WHEN EXISTS (
                SELECT 1 FROM host_connection_reports
                WHERE installation_id=? AND host_id=? AND check_type='playback'
                  AND created_at >= datetime('now',?)
            ) THEN 'playback' ELSE 'api' END
        ");
        $typeStmt->execute([$installationId,$hostId,$window]);
        $checkType = $typeStmt->fetchColumn();

        $stmt = $db->prepare("
            SELECT result,error_type
            FROM host_connection_reports
            WHERE installation_id=? AND host_id=? AND check_type=?
              AND created_at >= datetime('now',?)
            ORDER BY created_at DESC,id DESC LIMIT ?
        ");
        $stmt->bindValue(1,$installationId,PDO::PARAM_STR);
        $stmt->bindValue(2,$hostId,PDO::PARAM_INT);
        $stmt->bindValue(3,$checkType,PDO::PARAM_STR);
        $stmt->bindValue(4,$window,PDO::PARAM_STR);
        $stmt->bindValue(5,max(2,min(5,$threshold)),PDO::PARAM_INT);
        $stmt->execute();

        $count = 0;
        $lastError = null;
        foreach ($stmt->fetchAll(PDO::FETCH_ASSOC) as $row) {
            if ($row['result'] !== 'failure') break;
            $error = $row['error_type'] !== null ? (string)$row['error_type'] : null;
            if (!self::isTransportFailure($error)) break;
            $count++;
            $lastError ??= $error;
        }

        return $count >= $threshold
            ? ['count'=>$count,'error_type'=>$lastError,'check_type'=>$checkType]
            : null;
    }

    private static function recentClientSuccess(
        PDO $db,
        string $installationId,
        int $hostId,
        string $country,
        ?int $asn
    ): bool {
        if ($installationId === '' || $hostId <= 0 || $country === '') return false;
        $asnFilter = $asn !== null ? 'AND isp_asn=?' : '';
        $sql = "
            SELECT result
            FROM host_connection_reports
            WHERE installation_id=? AND host_id=? AND country_code=?
              $asnFilter
              AND check_type='playback'
              AND created_at >= datetime('now','-15 minutes')
            ORDER BY created_at DESC,id DESC LIMIT 2
        ";
        $params = [$installationId,$hostId,$country];
        if ($asn !== null) $params[] = $asn;
        $stmt = $db->prepare($sql);
        $stmt->execute($params);
        $rows = $stmt->fetchAll(PDO::FETCH_COLUMN);
        return count($rows) === 2 && $rows[0] === 'success' && $rows[1] === 'success';
    }

    private static function isTransportFailure(?string $error): bool
    {
        return $error !== null
            && in_array(strtolower($error),self::TRANSPORT_ERRORS,true);
    }

    private static function openClientIncident(
        PDO $db,
        array $device,
        int $hostId,
        string $country,
        ?int $asn,
        ?string $ispName,
        array $failure
    ): void {
        $installationId = (string)$device['installation_id'];
        $packageId = (int)($device['package_id'] ?? 0);
        $stmt = $db->prepare("
            SELECT id FROM host_client_incidents
            WHERE installation_id=? AND host_id=? AND status IN ('open','rerouted')
            ORDER BY id DESC LIMIT 1
        ");
        $stmt->execute([$installationId,$hostId]);
        $existing = $stmt->fetchColumn();

        if ($existing) {
            $update = $db->prepare("
                UPDATE host_client_incidents
                SET status='open',routed_to_host_id=NULL,resolved_at=NULL,
                    failure_count=?,error_type=?,check_type=?,country_code=?,isp_asn=?,isp_name=?,
                    last_failure_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP
                WHERE id=?
            ");
            $update->execute([
                (int)$failure['count'],
                $failure['error_type'],
                $failure['check_type'] ?? 'playback',
                $country ?: null,
                $asn,
                $ispName,
                (int)$existing,
            ]);
            return;
        }

        $insert = $db->prepare("
            INSERT INTO host_client_incidents (
                installation_id,package_id,host_id,country_code,isp_asn,isp_name,
                error_type,check_type,failure_count,status
            ) VALUES (?,?,?,?,?,?,?,?,?,'open')
        ");
        $insert->execute([
            $installationId,
            $packageId ?: null,
            $hostId,
            $country ?: null,
            $asn,
            $ispName,
            $failure['error_type'],
            $failure['check_type'] ?? 'playback',
            (int)$failure['count'],
        ]);
    }

    private static function withinClientCooldown(PDO $db,string $installationId,int $seconds): bool
    {
        if ($seconds <= 0 || $installationId === '') return false;
        $stmt = $db->prepare("
            SELECT 1
            FROM host_failover_events
            WHERE installation_id=? AND result='success'
              AND created_at >= datetime('now',?)
            ORDER BY id DESC LIMIT 1
        ");
        $stmt->execute([$installationId,'-' . min(600,$seconds) . ' seconds']);
        return (bool)$stmt->fetchColumn();
    }

    private static function networkReason(?string $scope,array $health): string
    {
        if ($scope === 'global') return 'global_network_incident';
        if ($scope === 'country') return 'country_network_incident';
        if ($scope === 'isp') return 'isp_network_incident';
        if (($health['country_status'] ?? '') === 'unreachable') return 'country_network_incident';
        if (($health['isp_status'] ?? '') === 'unreachable') return 'isp_network_incident';
        if (($health['status'] ?? '') === 'unreachable') {
            return ($health['scope'] ?? '') === 'isp'
                ? 'isp_network_incident'
                : 'country_network_incident';
        }
        return 'host_unavailable';
    }

    private static function assignHost(PDO $db,string $installationId,int $packageId,int $hostId,int $expectedHostId): void
    {
        if ($installationId === '' || $packageId <= 0 || $hostId <= 0) throw new RuntimeException("Invalid route assignment");
        $stmt = $db->prepare("
            UPDATE device_sessions
            SET host_id=?,last_seen_at=CURRENT_TIMESTAMP
            WHERE installation_id=? AND package_id=? AND status='active' AND COALESCE(host_id,0)=CAST(? AS INTEGER)
        ");
        $stmt->execute([$hostId,$installationId,$packageId,$expectedHostId]);
        if ($stmt->rowCount() !== 1) { throw new RuntimeException("Route assignment conflict"); }
    }

    private static function activeDeviceCount(PDO $db,int $hostId): int
    {
        $stmt = $db->prepare("
            SELECT COUNT(*)
            FROM device_sessions
            WHERE host_id=? AND status='active'
              AND last_seen_at>=datetime('now','-15 minutes')
        ");
        $stmt->execute([$hostId]);
        return (int)$stmt->fetchColumn();
    }

    private static function findHost(array $hosts,int $id): ?array
    {
        foreach ($hosts as $host) {
            if ((int)$host['id'] === $id) return $host;
        }
        return null;
    }

    private static function lowestPriority(array $hosts): ?array
    {
        usort($hosts,static fn(array $a,array $b): int =>
            (int)($a['priority'] ?? 100) <=> (int)($b['priority'] ?? 100)
        );
        return $hosts[0] ?? null;
    }

    private static function publicHost(?array $host,string $status='unknown',?float $latency=null): ?array
    {
        if ($host === null) return null;
        return [
            'id'=>(int)$host['id'],
            'name'=>(string)($host['name'] ?? ''),
            'base_url'=>(string)($host['base_url'] ?? ''),
            'priority'=>(int)($host['priority'] ?? 100),
            'health_status'=>$status,
            'average_latency_ms'=>$latency,
        ];
    }

    private static function tableExists(PDO $db,string $table): bool
    {
        $stmt = $db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?");
        $stmt->execute([$table]);
        return (bool)$stmt->fetchColumn();
    }
}
