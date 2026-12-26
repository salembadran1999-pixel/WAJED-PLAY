<?php
declare(strict_types=1);
require_once __DIR__ . '/services/AdminAuth.php';
require_once __DIR__ . '/services/HostDiagnostics.php';
require_once __DIR__ . '/services/PlaybackResponseDiagnostics.php';
// HF2 integration patch: merge the probe_media action block from the packaged hosts.php
// into the current production hosts.php after CSRF validation and before its general transaction.
