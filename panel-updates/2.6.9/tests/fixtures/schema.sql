-- Schema-only fixture. No production records.
CREATE TABLE admins (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    role TEXT NOT NULL DEFAULT 'admin',
    is_active INTEGER NOT NULL DEFAULT 1,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE packages (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    code_hash TEXT NOT NULL UNIQUE,
    status TEXT NOT NULL DEFAULT 'active',
    max_accounts INTEGER NOT NULL DEFAULT 0,
    validity_days INTEGER NOT NULL DEFAULT 0,
    activated_at TEXT,
    expires_at TEXT,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
, code_ciphertext TEXT);
CREATE TABLE hosts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    base_url TEXT NOT NULL UNIQUE,
    country_code TEXT,
    status TEXT NOT NULL DEFAULT 'active',
    health_status TEXT NOT NULL DEFAULT 'unknown',
    priority INTEGER NOT NULL DEFAULT 1,
    last_checked_at TEXT,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE package_hosts (
    package_id INTEGER NOT NULL,
    host_id INTEGER NOT NULL,
    priority INTEGER NOT NULL DEFAULT 1,
    is_enabled INTEGER NOT NULL DEFAULT 1,
    is_primary INTEGER NOT NULL DEFAULT 0 CHECK(is_primary IN (0,1)),
    PRIMARY KEY (package_id, host_id),
    FOREIGN KEY (package_id) REFERENCES packages(id) ON DELETE CASCADE,
    FOREIGN KEY (host_id) REFERENCES hosts(id) ON DELETE CASCADE
);
CREATE TABLE device_sessions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    installation_id TEXT NOT NULL UNIQUE,
    fcm_token TEXT,
    device_name TEXT,
    app_version TEXT,
    fcm_updated_at TEXT,
    package_id INTEGER,
    host_id INTEGER,
    ip_address TEXT,
    country_code TEXT,
    isp_name TEXT,
    isp_asn INTEGER,
    last_seen_at TEXT,
    status TEXT NOT NULL DEFAULT 'active',
    FOREIGN KEY (package_id) REFERENCES packages(id) ON DELETE SET NULL,
    FOREIGN KEY (host_id) REFERENCES hosts(id) ON DELETE SET NULL
);
CREATE TABLE panel_settings (
    setting_key TEXT PRIMARY KEY,
    setting_value TEXT,
    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE host_connection_reports (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
    installation_id TEXT NOT NULL REFERENCES device_sessions(installation_id) ON DELETE CASCADE,
    country_code TEXT,
    isp_name TEXT,
    isp_asn INTEGER,
    result TEXT NOT NULL CHECK(result IN ('success','failure')),
    check_type TEXT NOT NULL DEFAULT 'api',
    error_type TEXT,
    latency_ms INTEGER CHECK(latency_ms >= 0),
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE host_country_health (
    host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
    country_code TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'unknown',
    total_reports INTEGER DEFAULT 0,
    successful_reports INTEGER DEFAULT 0,
    failed_reports INTEGER DEFAULT 0,
    affected_devices INTEGER DEFAULT 0,
    reporting_devices INTEGER DEFAULT 0,
    average_latency_ms REAL,
    last_success_at TEXT,
    last_failure_at TEXT,
    last_checked_at TEXT, reporting_customers INTEGER NOT NULL DEFAULT 0, successful_customers INTEGER NOT NULL DEFAULT 0, affected_customers INTEGER NOT NULL DEFAULT 0, failed_asns INTEGER NOT NULL DEFAULT 0, successful_asns INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(host_id,country_code)
);
CREATE TABLE host_isp_health (
    host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
    country_code TEXT NOT NULL,
    isp_asn INTEGER NOT NULL,
    isp_name TEXT,
    status TEXT NOT NULL DEFAULT 'unknown',
    total_reports INTEGER DEFAULT 0,
    successful_reports INTEGER DEFAULT 0,
    failed_reports INTEGER DEFAULT 0,
    affected_devices INTEGER DEFAULT 0,
    reporting_devices INTEGER DEFAULT 0,
    average_latency_ms REAL,
    last_success_at TEXT,
    last_failure_at TEXT,
    last_checked_at TEXT, reporting_customers INTEGER NOT NULL DEFAULT 0, successful_customers INTEGER NOT NULL DEFAULT 0, affected_customers INTEGER NOT NULL DEFAULT 0, failed_asns INTEGER NOT NULL DEFAULT 0, successful_asns INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY(host_id,country_code,isp_asn)
);
CREATE TABLE host_incidents (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
    scope TEXT NOT NULL CHECK(scope IN ('global','country','isp')),
    country_code TEXT,
    isp_asn INTEGER,
    isp_name TEXT,
    status TEXT NOT NULL DEFAULT 'open' CHECK(status IN ('open','resolved')),
    affected_devices INTEGER DEFAULT 0,
    failure_rate REAL,
    error_type TEXT,
    started_at TEXT DEFAULT CURRENT_TIMESTAMP,
    resolved_at TEXT,
    alert_sent_at TEXT,
    recovery_alert_sent_at TEXT
, affected_customers INTEGER NOT NULL DEFAULT 0);
CREATE TABLE host_failover_events (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    installation_id TEXT NOT NULL REFERENCES device_sessions(installation_id) ON DELETE CASCADE,
    package_id INTEGER REFERENCES packages(id) ON DELETE SET NULL,
    from_host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
    to_host_id INTEGER NOT NULL REFERENCES hosts(id) ON DELETE CASCADE,
    country_code TEXT,
    isp_asn INTEGER,
    isp_name TEXT,
    reason TEXT,
    result TEXT NOT NULL CHECK(result IN ('success','failure')),
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    CHECK(from_host_id <> to_host_id)
);
CREATE TABLE host_routing_runs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    status TEXT NOT NULL DEFAULT 'success' CHECK(status IN ('success','disabled','error')),
    incidents_checked INTEGER NOT NULL DEFAULT 0,
    devices_checked INTEGER NOT NULL DEFAULT 0,
    devices_moved INTEGER NOT NULL DEFAULT 0,
    devices_waiting INTEGER NOT NULL DEFAULT 0,
    devices_skipped INTEGER NOT NULL DEFAULT 0,
    error_message TEXT,
    started_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TEXT
);
CREATE TABLE host_routing_pending (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    incident_id INTEGER NOT NULL REFERENCES host_incidents(id) ON DELETE CASCADE,
    installation_id TEXT NOT NULL REFERENCES device_sessions(installation_id) ON DELETE CASCADE,
    package_id INTEGER REFERENCES packages(id) ON DELETE SET NULL,
    source_host_id INTEGER REFERENCES hosts(id) ON DELETE SET NULL,
    country_code TEXT,
    isp_asn INTEGER,
    reason TEXT NOT NULL DEFAULT 'no_verified_healthy_alternative',
    status TEXT NOT NULL DEFAULT 'open' CHECK(status IN ('open','resolved')),
    last_attempt_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TEXT,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE host_routing_settings (
    id INTEGER PRIMARY KEY CHECK(id=1),
    enabled INTEGER NOT NULL DEFAULT 1 CHECK(enabled IN (0,1)),
    network_failover_enabled INTEGER NOT NULL DEFAULT 1 CHECK(network_failover_enabled IN (0,1)),
    client_failover_enabled INTEGER NOT NULL DEFAULT 1 CHECK(client_failover_enabled IN (0,1)),
    client_failure_threshold INTEGER NOT NULL DEFAULT 2 CHECK(client_failure_threshold BETWEEN 2 AND 5),
    client_failure_window_seconds INTEGER NOT NULL DEFAULT 180 CHECK(client_failure_window_seconds BETWEEN 30 AND 900),
    client_failover_cooldown_seconds INTEGER NOT NULL DEFAULT 0 CHECK(client_failover_cooldown_seconds BETWEEN 0 AND 600),
    network_min_devices INTEGER NOT NULL DEFAULT 3 CHECK(network_min_devices BETWEEN 2 AND 50),
    network_failure_rate INTEGER NOT NULL DEFAULT 80 CHECK(network_failure_rate BETWEEN 60 AND 100),
    health_window_minutes INTEGER NOT NULL DEFAULT 5 CHECK(health_window_minutes BETWEEN 1 AND 30),
    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by INTEGER REFERENCES admins(id) ON DELETE SET NULL
, network_min_customers INTEGER NOT NULL DEFAULT 2 CHECK(network_min_customers BETWEEN 2 AND 50), routing_mode TEXT NOT NULL DEFAULT 'SHADOW' CHECK(routing_mode IN ('OFF','SHADOW','LIVE')));
CREATE TABLE host_client_incidents (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    installation_id TEXT NOT NULL REFERENCES device_sessions(installation_id) ON DELETE CASCADE,
    package_id INTEGER REFERENCES packages(id) ON DELETE SET NULL,
    host_id INTEGER REFERENCES hosts(id) ON DELETE SET NULL,
    routed_to_host_id INTEGER REFERENCES hosts(id) ON DELETE SET NULL,
    country_code TEXT,
    isp_asn INTEGER,
    isp_name TEXT,
    error_type TEXT,
    failure_count INTEGER NOT NULL DEFAULT 1 CHECK(failure_count >= 1),
    status TEXT NOT NULL DEFAULT 'open' CHECK(status IN ('open','rerouted','resolved')),
    first_failure_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_failure_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TEXT,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
, check_type TEXT NOT NULL DEFAULT 'playback' CHECK(check_type IN ('api','playback')));
CREATE TABLE host_routing_shadow_decisions (id INTEGER PRIMARY KEY AUTOINCREMENT, installation_id TEXT NOT NULL, package_id INTEGER, from_host_id INTEGER NOT NULL, proposed_host_id INTEGER NOT NULL, country_code TEXT, isp_asn INTEGER, reason TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP);
