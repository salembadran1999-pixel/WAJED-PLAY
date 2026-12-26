<?php
declare(strict_types=1);

require_once __DIR__ . '/services/AdminAuth.php';
require_once __DIR__ . '/services/ActivationService.php';
require_once __DIR__ . '/services/HostManagement.php';

$currentAdmin = AdminAuth::requireLogin();

$db = AdminAuth::database();

$db->exec('PRAGMA foreign_keys = ON');
$packageColumns = $db->query('PRAGMA table_info(packages)')->fetchAll(PDO::FETCH_ASSOC);
if (!in_array('code_ciphertext', array_column($packageColumns, 'name'), true)) {
    $db->exec('ALTER TABLE packages ADD COLUMN code_ciphertext TEXT');
}
$db->setAttribute(
    PDO::ATTR_DEFAULT_FETCH_MODE,
    PDO::FETCH_ASSOC
);

function e($value): string {
    return htmlspecialchars(
        (string)$value,
        ENT_QUOTES | ENT_SUBSTITUTE,
        'UTF-8'
    );
}

if (!function_exists('h')) {
    function h($value): string {
        return e($value);
    }
}

function packageDetailSvg(string $name): string {
    $paths = [
        'key'=>'<circle cx="8" cy="15" r="5"/><path d="m11.5 11.5 8-8L22 6l-3 3 2 2-3 3-2-2-3 3"/>',
        'server'=>'<rect x="3" y="4" width="18" height="7" rx="2"/><rect x="3" y="13" width="18" height="7" rx="2"/><path d="M7 7.5h.01M7 16.5h.01M11 7.5h6M11 16.5h6"/>',
        'device'=>'<rect x="6" y="2" width="12" height="20" rx="2"/><path d="M11 18h2"/>',
        'users'=>'<path d="M16 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="10" cy="7" r="4"/><path d="M20 21v-2a4 4 0 0 0-3-3.87"/>'
    ];
    return '<svg class="pkg-svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">'.($paths[$name]??$paths['server']).'</svg>';
}

$labels = [
    'healthy' => 'يعمل',
    'slow' => 'بطيء',
    'degraded' => 'مشكلة جزئية',
    'unreachable' => 'غير قابل للوصول',
    'unknown' => 'غير معروف'
];



$id = filter_input(INPUT_GET, 'id', FILTER_VALIDATE_INT);

if (!is_int($id) || $id < 1) {
    http_response_code(400);
    exit('رقم الباقة غير صالح');
}

$csrf = AdminAuth::csrf();

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $action = (string)($_POST['action'] ?? '');
    try {
        if (!AdminAuth::verifyCsrf(
            (string)($_POST['csrf'] ?? '')
        )) {
            throw new RuntimeException('طلب غير صالح');
        }

        if ($action === 'add_host') {
            $hostId = filter_var($_POST['host_id']??0,FILTER_VALIDATE_INT,['options'=>['min_range'=>0]]);
            $newName = is_string($_POST['new_host_name']??null)?trim($_POST['new_host_name']):'';
            $newUrl = is_string($_POST['new_host_url']??null)?trim($_POST['new_host_url']):'';
            $priority = filter_var($_POST['priority']??1,FILTER_VALIDATE_INT,['options'=>['min_range'=>1,'max_range'=>9999]]);
            if ($priority===false||$hostId===false) throw new RuntimeException('راجع الهوست والأولوية.');
            $db->beginTransaction();
            $added=HostManagement::attach($db,$id,$hostId,$newName,$newUrl,$priority);
            $db->commit();
            $_SESSION['package_details_notice'] = $added['reused']
                ? 'تم ربط الهوست المسجّل «'.$added['name'].'» بهذه الباقة دون إنشاء نسخة مكررة.'
                : 'تمت إضافة الهوست إلى الباقة.';
        } elseif ($action === 'unlink_host') {
            $hostId = (int)($_POST['host_id'] ?? 0);

        if ($hostId < 1) {
            throw new RuntimeException('رقم الهوست غير صالح');
        }

        $db->beginTransaction();

        $stmt = $db->prepare(
            'SELECT id FROM packages WHERE id=?'
        );
        $stmt->execute([$id]);

        if (!$stmt->fetchColumn()) {
            throw new RuntimeException('الباقة غير موجودة');
        }

        $stmt = $db->prepare(
            'DELETE FROM package_hosts
             WHERE package_id=? AND host_id=?'
        );
        $stmt->execute([$id, $hostId]);

        if ($stmt->rowCount() !== 1) {
            throw new RuntimeException(
                'الهوست غير مرتبط بهذه الباقة'
            );
        }

        $db->commit();

        $_SESSION['package_details_notice'] =
            'تم إزالة الهوست من الباقة بنجاح';
        } elseif ($action === 'regenerate_code') {

            $stmt = $db->prepare(
                'SELECT code_hash FROM packages WHERE id=?'
            );
            $stmt->execute([$id]);
            $currentHash = $stmt->fetchColumn();

            if ($currentHash === false) {
                throw new RuntimeException('الباقة غير موجودة');
            }

            $code = trim((string)($_POST['activation_code'] ?? ''));

            if ($code === '') {
                $code = ActivationService::generateCode($db);
            }

            if (!ActivationService::isValid($code)) {
                throw new RuntimeException(
                    'كود التفعيل يجب أن يتكون من 4 إلى 24 حرفاً أو رقماً أو شرطة'
                );
            }

            $newHash = ActivationService::hashCode($code);

            if (hash_equals((string)$currentHash, $newHash)) {
                throw new RuntimeException(
                    'الكود الجديد مطابق للكود الحالي'
                );
            }

            if (ActivationService::codeExists($db, $code, $id)) {
                throw new RuntimeException(
                    'كود التفعيل مستخدم بالفعل'
                );
            }

            $stmt = $db->prepare(
                'UPDATE packages SET code_hash=?, code_ciphertext=? WHERE id=?'
            );
            $stmt->execute([
                $newHash,
                ActivationService::encryptForDisplay($code),
                $id
            ]);

            if ($stmt->rowCount() !== 1) {
                throw new RuntimeException(
                    'تعذر تحديث كود التفعيل'
                );
            }

            $_SESSION['package_details_new_code'] = [
                'id' => $id,
                'code' => $code
            ];

            $_SESSION['package_details_notice'] =
                'تم تغيير كود التفعيل وإلغاء الكود السابق بنجاح';

        } elseif ($action === 'renew') {
            $days = filter_var(
                $_POST['days'] ?? null,
                FILTER_VALIDATE_INT,
                ['options' => ['min_range' => 0, 'max_range' => 3650]]
            );
            if ($days === false || !in_array($days, [0,30,90,180,365,730,1095], true)) {
                throw new RuntimeException('مدة التجديد غير صالحة.');
            }
            $stmt = $db->prepare('SELECT expires_at,activated_at FROM packages WHERE id=?');
            $stmt->execute([$id]);
            $current = $stmt->fetch(PDO::FETCH_ASSOC);
            if (!$current) throw new RuntimeException('الباقة غير موجودة.');
            $now = time();
            if ($days === 0) {
                $expiresAt = null;
                $validityDays = 0;
            } else {
                $existingExpiry = !empty($current['expires_at']) ? strtotime($current['expires_at']) : false;
                $base = ($existingExpiry !== false && $existingExpiry > $now) ? $existingExpiry : $now;
                $expiresAt = date('Y-m-d H:i:s', $base + ($days * 86400));
                $validityDays = $days;
            }
            $stmt = $db->prepare('UPDATE packages SET validity_days=?, activated_at=COALESCE(activated_at,?), expires_at=? WHERE id=?');
            $stmt->execute([$validityDays, date('Y-m-d H:i:s'), $expiresAt, $id]);
            $_SESSION['package_details_notice'] = $days === 0
                ? 'تم تحويل الباقة إلى مدى الحياة.'
                : 'تم تجديد صلاحية الباقة بنجاح.';

        } else {
            throw new RuntimeException('عملية غير صالحة');
        }


    } catch (Throwable $error) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }

        // Do not expose SQL details or write them to FastCGI STDERR.
        $_SESSION['package_details_error'] =
            ($error instanceof RuntimeException || $error instanceof InvalidArgumentException) && !($error instanceof PDOException)
                ? $error->getMessage()
                : (
                    $action === 'add_host' ? 'تعذر إضافة الهوست. راجع الهوستات المسجلة ثم أعد المحاولة.' : ($action === 'unlink_host' ? 'تعذر إزالة الهوست' : 'تعذر تحديث الباقة')
                );

    }

    header(
        'Location: package-details.php?id=' . $id,
        true,
        303
    );
    exit;
}

$stmt = $db->prepare(
    'SELECT * FROM packages WHERE id=?'
);
$stmt->execute([$id]);
$package = $stmt->fetch();

if (!$package) {
    http_response_code(404);
    exit('الباقة غير موجودة');
}


$stmt = $db->prepare(
    "SELECT h.id, h.name, h.base_url,
            h.status, ph.priority,
            ph.is_enabled
     FROM package_hosts ph
     JOIN hosts h ON h.id=ph.host_id
     WHERE ph.package_id=?
     ORDER BY ph.priority ASC, h.id ASC"
);

$stmt->execute([$id]);

$hosts = $stmt->fetchAll();
$availableHostsStmt = $db->prepare("SELECT id,name,base_url FROM hosts WHERE status='active' AND id NOT IN (SELECT host_id FROM package_hosts WHERE package_id=?) ORDER BY name");
$availableHostsStmt->execute([$id]);
$availableHosts = $availableHostsStmt->fetchAll();


$stmt = $db->prepare(
    'SELECT COUNT(*) FROM package_accounts
     WHERE package_id=?'
);

$stmt->execute([$id]);

$accounts = (int)$stmt->fetchColumn();

$stmt = $db->prepare(
    'SELECT COUNT(*) FROM device_sessions
     WHERE package_id=?'
);

$stmt->execute([$id]);

$devices = (int)$stmt->fetchColumn();

$notice = $_SESSION['package_details_notice'] ?? '';
$error = $_SESSION['package_details_error'] ?? '';

$newCode = '';
$pendingCode = $_SESSION['package_details_new_code'] ?? null;

if (
    is_array($pendingCode) &&
    (int)($pendingCode['id'] ?? 0) === $id
) {
    $newCode = (string)($pendingCode['code'] ?? '');
    unset($_SESSION['package_details_new_code']);
}

unset(
    $_SESSION['package_details_notice'],
    $_SESSION['package_details_error']
);


?>
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport"
      content="width=device-width, initial-scale=1">

<title><?= e($package['name']) ?> | WAJED PANEL</title>

<link rel="stylesheet" href="assets/style.css?v=2.2.0">

<style>
.pkg-svg{width:19px;height:19px;display:inline-block;vertical-align:middle;flex:0 0 auto}
.topbar h1{font-size:clamp(25px,3vw,34px);letter-spacing:-.6px}.topbar p{color:var(--muted,#94a3b8)}
.package-code-display{padding:20px!important;border-radius:16px!important;background:linear-gradient(145deg,rgba(13,40,47,.65),rgba(10,18,31,.92))!important;border-color:rgba(52,211,153,.22)!important}
.detail-code-title{display:flex;align-items:center;gap:9px;color:#6ee7b7;font-size:13px}.detail-code-title strong{color:var(--text,#e5e7eb)}.detail-code-title span{margin-inline-start:auto;color:var(--muted,#94a3b8);font-size:11px}
.detail-activation-code{display:inline-block;margin-top:12px;padding:12px 15px;border-radius:10px;background:rgba(16,185,129,.1);color:#a7f3d0;font-size:clamp(18px,2.2vw,24px);font-weight:850;letter-spacing:1.5px;overflow-wrap:anywhere}
.package-add-host-form{background:rgba(15,23,42,.35)}.package-add-host-form h4{margin:0 0 6px;font-size:16px}.package-add-host-form select,.package-add-host-form input{width:100%;max-width:100%}
.package-host-card{border:1px solid var(--border,#263247)!important;border-radius:14px;padding:16px!important;margin:13px 0;background:rgba(15,23,42,.45)}.package-host-card .list-row{gap:12px}.package-host-card .list-row strong{font-size:15px}.package-host-card .list-row small{display:block;color:var(--muted,#94a3b8);margin-top:5px;overflow-wrap:anywhere}
.panel{border-radius:16px}.stats .stat{border-radius:14px}
@media(max-width:640px){.detail-code-title{align-items:flex-start;flex-wrap:wrap}.detail-code-title span{width:100%;margin:0}.package-host-card{padding:12px!important}}
</style>
</head>

<body>

<div class="layout">

<?php require_once __DIR__ . '/views/icons.php'; ?>
<?php require __DIR__ . '/views/sidebar.php'; ?>

<main class="main">

<header class="topbar">

<div>
    <div class="eyebrow">إدارة الباقات</div>

    <h1><?= e($package['name']) ?></h1>

    <p>مركز التحكم الخاص بالباقة</p>
</div>

<a class="secondary-btn" href="packages.php">
    العودة للباقات
</a>

</header>

<?php if ($notice): ?>
<div class="notice success"><?= e($notice) ?></div>
<?php endif; ?>

<?php if ($error): ?>
<div class="notice error"><?= e($error) ?></div>
<?php endif; ?>

<section class="panel" style="margin-bottom:18px">
    <div class="panel-head"><h3>صلاحية الباقة</h3><span class="tag">التجديد</span></div>
    <div class="summary">
        <div><small>مدة الصلاحية</small><b><?= (int)($package['validity_days'] ?? 0) > 0 ? (int)$package['validity_days'].' يوم' : 'مدى الحياة' ?></b></div>
        <div><small>تاريخ التفعيل</small><b><?= e($package['activated_at'] ?: '—') ?></b></div>
        <div><small>تاريخ الانتهاء</small><b><?= e($package['expires_at'] ?: 'بدون انتهاء') ?></b></div>
    </div>
    <form method="post" class="row" style="margin-top:14px">
        <input type="hidden" name="csrf" value="<?= e($csrf) ?>">
        <input type="hidden" name="action" value="renew">
        <label>مدة التجديد</label>
        <select name="days"><option value="30">شهر</option><option value="90">3 أشهر</option><option value="180">6 أشهر</option><option value="365">سنة</option><option value="0">مدى الحياة</option></select>
        <button class="primary-btn" type="submit">تجديد الصلاحية</button>
    </form>
</section>

<?php if ($newCode !== ''): ?>
<section class="panel" style="margin-bottom:18px">
    <div class="panel-head">
        <h3>كود التفعيل الجديد</h3>
        <span class="tag">كود التفعيل</span>
    </div>

    <div class="ad-form">
        <input id="details-activation-code"
               dir="ltr"
               readonly
               value="<?= e($newCode) ?>">

        <button class="primary-btn"
                type="button"
                onclick="copyDetailsCode(this)">
            نسخ كود التفعيل
        </button>

        <div class="target-note">
            <strong>احتفظ بالكود الآن</strong>
            <small>
                لن يظهر مرة أخرى بعد مغادرة الصفحة.
                يتم تخزين بصمة الكود فقط في قاعدة البيانات.
            </small>
        </div>
    </div>
</section>

<script>
function copyDetailsCode(button) {
    const field = document.getElementById('details-activation-code');

    if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(field.value).then(() => {
            button.textContent = 'تم النسخ';
        }).catch(() => {
            field.select();
            document.execCommand('copy');
            button.textContent = 'تم النسخ';
        });
    } else {
        field.select();
        document.execCommand('copy');
        button.textContent = 'تم النسخ';
    }
}
</script>
<?php endif; ?>


<section class="panel">

<div class="panel-head">
    <h3>بيانات الباقة</h3>

    <span class="status">
        <?= $package['status'] !== 'active' ? 'موقوفة' : ((!empty($package['expires_at']) && strtotime($package['expires_at']) < time()) ? 'منتهية' : 'نشطة') ?>
    </span>
</div>

<?php $packageVisibleCode = ActivationService::decryptForDisplay($package['code_ciphertext'] ?? null); ?>
<div class="package-code-display" style="margin:14px 0;padding:16px;border:1px solid var(--border);border-radius:12px;background:var(--surface,#0b1220)">
    <div class="detail-code-title"><?= packageDetailSvg("key") ?><strong>كود التفعيل الخاص بالباقة</strong><span>يُستخدم داخل التطبيق</span></div>
    <div style="display:flex;align-items:center;gap:12px;flex-wrap:wrap;margin-top:8px">
        <code class="detail-activation-code" dir="ltr"><?= e($packageVisibleCode ?: 'الكود غير متاح — أنشئ كوداً جديداً') ?></code>
        <?php if ($packageVisibleCode): ?><button type="button" class="secondary-btn" onclick="navigator.clipboard.writeText(<?= json_encode($packageVisibleCode, JSON_HEX_TAG|JSON_HEX_APOS|JSON_HEX_AMP|JSON_HEX_QUOT) ?>).then(()=>this.textContent='تم النسخ')">نسخ الكود</button><?php endif; ?>
    </div>
</div>

<div class="ad-metrics compact">

<div>
    <small>رقم الباقة</small>
    <strong><?= (int)$id ?></strong>
</div>

<div>
    <small>الحسابات</small>
    <strong>غير محدودة</strong>
</div>

<div>
    <small>الأجهزة</small>
    <strong>غير محدودة</strong>
</div>

</div>

</section>

<section class="panel" style="margin-top:18px">
    <div class="panel-head">
        <h3>إدارة كود التفعيل</h3>
        <span class="tag">كود التفعيل</span>
    </div>

    <p class="target-note">
        أدخل كودًا جديدًا من 4 إلى 24 حرفاً أو رقماً أو شرطة،
        أو اترك الحقل فارغًا لتوليد كود تلقائي.
        تغيير الكود يلغي صلاحية الكود السابق.
    </p>

    <form method="post"
          onsubmit="return confirm('سيتم إلغاء كود التفعيل السابق. هل تريد المتابعة؟')">

        <input type="hidden" name="csrf"
               value="<?= e($csrf) ?>">

        <input type="hidden" name="action"
               value="regenerate_code">

        <div class="ad-form">
            <input name="activation_code"
                   type="text"
                   inputmode="numeric"
                   pattern="[A-Za-z0-9-]{4,24}"
                   maxlength="24"
                   placeholder="كود جديد (اختياري)"
                   autocomplete="off"
                   dir="ltr"
                   style="width:200px">

            <button class="secondary-btn" type="submit">
                تغيير كود التفعيل
            </button>
        </div>
    </form>
</section>

<section class="stats">

<article class="stat">
    <div class="stat-icon purple">
        <?= wajedIcon('server') ?>
    </div>
    <span>الهوستات</span>
    <strong><?= count($hosts) ?></strong>
</article>

<article class="stat">
    <div class="stat-icon green">
        <?= wajedIcon('users') ?>
    </div>
    <span>الحسابات المسجلة</span>
    <strong><?= $accounts ?></strong>
</article>

<article class="stat">
    <div class="stat-icon blue">
        <?= wajedIcon('activity') ?>
    </div>
    <span>الأجهزة المسجلة</span>
    <strong><?= $devices ?></strong>
</article>

</section>

<section class="panel">

<div class="panel-head">
    <h3><?= packageDetailSvg("server") ?> الهوستات التابعة للباقة</h3>
    <span class="tag"><?= count($hosts) ?> هوست</span>
</div>

<form method="post" class="ad-form package-add-host-form" style="margin:14px 0;padding:16px;border:1px solid var(--border);border-radius:12px">
    <input type="hidden" name="csrf" value="<?= e($csrf) ?>">
    <input type="hidden" name="action" value="add_host">
    <h4>إضافة هوست من داخل الباقة</h4>
    <label>اختر هوستاً مسجلاً</label>
    <select name="host_id">
        <option value="0">أو أنشئ هوستاً جديداً بالحقول التالية</option>
        <?php foreach ($availableHosts as $availableHost): ?>
        <option value="<?= (int)$availableHost['id'] ?>"><?= e($availableHost['name']) ?> — <?= e($availableHost['base_url']) ?></option>
        <?php endforeach; ?>
    </select>
    <div class="target-note">لإنشاء هوست جديد اترك الاختيار كما هو واكتب الاسم والرابط. إذا كان الرابط مسجلاً ونشطًا سيتم ربط الهوست الموجود دون تكراره.</div>
    <label>اسم الهوست الجديد</label>
    <input name="new_host_name" maxlength="100" placeholder="مثال: HOST EUROPE">
    <label>رابط الهوست الجديد</label>
    <input name="new_host_url" type="url" dir="ltr" placeholder="https://host.example.com">
    <label>أولوية الهوست داخل الباقة</label>
    <input name="priority" type="number" min="1" max="9999" value="1">
    <button class="primary-btn" type="submit">إضافة الهوست لهذه الباقة</button>
</form>

<?php if (!$hosts): ?>

<div class="empty">
    لا توجد هوستات مرتبطة بهذه الباقة
</div>

<?php endif; ?>

<?php foreach ($hosts as $host): ?>

<div class="package-host-card">

<div class="list-row">

<div>
    <strong><?= e($host['name']) ?></strong>
    <small dir="ltr">
        <?= e($host['base_url']) ?>
    </small>
</div>

<span class="status">
    <?= $host['status'] === 'active'
        && (int)$host['is_enabled'] === 1
        ? 'مفعّل' : 'موقوف' ?>
</span>

</div>

<div class="ad-metrics compact">

<div>
    <small>الأولوية</small>
    <strong><?= (int)$host['priority'] ?></strong>
</div>

<div>
    <small>الحالة العامة</small>
    <strong>
        <?= $host['status'] === 'active'
            ? 'نشط' : 'موقوف' ?>
    </strong>
</div>

<div>
    <small>داخل الباقة</small>
    <strong>
        <?= $host['is_enabled']
            ? 'مفعّل' : 'موقوف' ?>
    </strong>
</div>


</div>


<details class="host-monitor-accordion">
<summary>
    <span>تفاصيل المراقبة والتشغيل</span>
    <span>عرض التفاصيل ＋</span>
</summary>

<h3>المراقبة حسب الدولة</h3>

<?php
$stmt = $db->prepare("
    SELECT *,
        CASE
            WHEN last_checked_at >= datetime('now','-10 minutes')
            THEN status
            ELSE 'unknown'
        END AS current_status
    FROM host_country_health
    WHERE host_id=?
    ORDER BY country_code
");

$stmt->execute([$host['id']]);
$health = $stmt->fetchAll(PDO::FETCH_ASSOC);
?>

<?php if (!$health): ?>
<div class="empty">
    لا توجد تقارير اتصال من أجهزة العملاء بعد
</div>
<?php else: ?>

<div class="host-table-wrap">
<table class="host-table">
<tr>
    <th>الدولة</th>
    <th>الحالة</th>
    <th>الأجهزة المبلغة</th>
    <th>الأجهزة المتأثرة</th>
    <th>نجاح الاتصال</th>
    <th>الاستجابة</th>
</tr>

<?php foreach ($health as $row): ?>
<?php
$current = (
    $host['status'] === 'active'
    && (int)$host['is_enabled'] === 1
) ? $row['current_status'] : 'unknown';

$known = $current !== 'unknown';

$rate = round(
    100 * (int)$row['successful_reports']
    / max(1, (int)$row['reporting_devices']),
    1
);
?>

<tr>
    <td><?= h($row['country_code']) ?></td>

    <td class="health-<?= h($current) ?>">
        <?= h($labels[$current] ?? 'غير معروف') ?>
    </td>

    <td><?= $known ? h($row['reporting_devices']) : '—' ?></td>

    <td><?= $known ? h($row['affected_devices']) : '—' ?></td>

    <td><?= $known ? $rate . '%' : '—' ?></td>

    <td>
        <?= $known && $row['average_latency_ms'] !== null
            ? round((float)$row['average_latency_ms']) . ' ms'
            : '—' ?>
    </td>
</tr>
<?php endforeach; ?>

</table>
</div>
<?php endif; ?>

<?php require __DIR__ . '/views/host-monitor-details.php'; ?>

</details>

<form method="post"
      onsubmit="return confirm('هل تريد إزالة هذا الهوست من الباقة؟ لن يتم حذف الهوست أو بياناته.')">

    <input type="hidden" name="csrf"
           value="<?= e($csrf) ?>">

    <input type="hidden" name="action"
           value="unlink_host">

    <input type="hidden" name="host_id"
           value="<?= (int)$host['id'] ?>">

    <button type="submit"
            class="danger-btn"
            title="إزالة الهوست من الباقة">

        <?= wajedIcon('trash') ?>
        <span>إزالة من الباقة</span>

    </button>
</form>

</div>

<?php endforeach; ?>

</section>

<footer>
    جميع الحقوق محفوظة © 2026
    — المهندس سالم أحمد
</footer>

</main>
</div>
</body>
</html>
