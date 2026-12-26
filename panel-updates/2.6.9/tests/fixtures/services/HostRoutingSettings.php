<?php
declare(strict_types=1);

final class HostRoutingSettings
{
    public static function defaults(bool $enabled = false): array
    {
        return [
            'enabled' => $enabled ? 1 : 0,
            'network_failover_enabled' => 1,
            'client_failover_enabled' => 1,
            'client_failure_threshold' => 2,
            'client_failure_window_seconds' => 180,
            'client_failover_cooldown_seconds' => 60,
            'network_min_devices' => 2,
            'network_min_customers' => 2,
            'network_failure_rate' => 80,
            'health_window_minutes' => 5,
        ];
    }

    public static function mode(array $settings): string
    {
        if (empty($settings['enabled'])) return 'OFF';
        $mode = $settings['routing_mode'] ?? 'SHADOW';
        return in_array($mode,['OFF','SHADOW','LIVE'],true) ? $mode : 'OFF';
    }

    public static function tableExists(PDO $db): bool
    {
        $stmt = $db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?");
        $stmt->execute(['host_routing_settings']);
        return (bool)$stmt->fetchColumn();
    }

    public static function get(PDO $db): array
    {
        if (!self::tableExists($db)) {
            return self::defaults(false);
        }
        $row = $db->query('SELECT * FROM host_routing_settings WHERE id=1')->fetch(PDO::FETCH_ASSOC);
        if (!$row) return self::defaults(false);
        if (!isset($row['network_min_customers'])) {
            $row['network_min_customers'] = (int)($row['network_min_devices'] ?? 2);
        }
        return $row;
    }

    public static function save(PDO $db, array $input, ?int $adminId): array
    {
        if (!self::tableExists($db)) {
            throw new RuntimeException('Smart Routing migration is not installed.');
        }

        $bool = static fn(string $key): int => !empty($input[$key]) ? 1 : 0;
        $rules = [
            'client_failure_threshold' => [2,5,2],
            'client_failure_window_seconds' => [30,900,180],
            'client_failover_cooldown_seconds' => [0,600,60],
            'network_min_customers' => [2,50,2],
            'network_failure_rate' => [60,100,80],
            'health_window_minutes' => [1,30,5],
        ];
        $values = [];
        foreach ($rules as $key => [$min,$max,$default]) {
            $value = filter_var($input[$key] ?? $default, FILTER_VALIDATE_INT);
            if ($value === false || $value < $min || $value > $max) {
                throw new InvalidArgumentException('قيمة غير صالحة في إعداد: ' . $key);
            }
            $values[$key] = $value;
        }

        $values['enabled'] = $bool('enabled');
        $values['network_failover_enabled'] = $bool('network_failover_enabled');
        $values['client_failover_enabled'] = $bool('client_failover_enabled');

        $stmt = $db->prepare("
            INSERT INTO host_routing_settings (
                id,enabled,network_failover_enabled,client_failover_enabled,
                client_failure_threshold,client_failure_window_seconds,
                client_failover_cooldown_seconds,network_min_devices,
                network_min_customers,network_failure_rate,health_window_minutes,
                updated_at,updated_by
            ) VALUES (1,?,?,?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP,?)
            ON CONFLICT(id) DO UPDATE SET
                enabled=excluded.enabled,
                network_failover_enabled=excluded.network_failover_enabled,
                client_failover_enabled=excluded.client_failover_enabled,
                client_failure_threshold=excluded.client_failure_threshold,
                client_failure_window_seconds=excluded.client_failure_window_seconds,
                client_failover_cooldown_seconds=excluded.client_failover_cooldown_seconds,
                network_min_devices=excluded.network_min_devices,
                network_min_customers=excluded.network_min_customers,
                network_failure_rate=excluded.network_failure_rate,
                health_window_minutes=excluded.health_window_minutes,
                updated_at=CURRENT_TIMESTAMP,
                updated_by=excluded.updated_by
        ");
        $stmt->execute([
            $values['enabled'],
            $values['network_failover_enabled'],
            $values['client_failover_enabled'],
            $values['client_failure_threshold'],
            $values['client_failure_window_seconds'],
            $values['client_failover_cooldown_seconds'],
            $values['network_min_customers'],
            $values['network_min_customers'],
            $values['network_failure_rate'],
            $values['health_window_minutes'],
            $adminId,
        ]);

        return self::get($db);
    }
}
