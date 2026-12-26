<?php
declare(strict_types=1);

require_once __DIR__ . '/services/AdminAuth.php';
require_once __DIR__ . '/services/HostDiagnostics.php';

$currentAdmin = AdminAuth::requireLogin();




header('Cache-Control: no-store');

$db = new PDO(
    'sqlite:' . __DIR__ . '/database/wajed.sqlite'
);

$db->setAttribute(
    PDO::ATTR_ERRMODE,
    PDO::ERRMODE_EXCEPTION
);

$db->exec('PRAGMA foreign_keys=ON');
$db->exec('PRAGMA busy_timeout=5000');

$_SESSION['hosts_csrf'] ??= bin2hex(random_bytes(32));

function h($value): string {
    return htmlspecialchars(
        (string)$value,
        ENT_QUOTES,
        'UTF-8'
    );
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $id=0; $url=''; $action='';
    try {
        if (!is_string($_POST['csrf'] ?? null) || !hash_equals(
            $_SESSION['hosts_csrf'],
            (string)($_POST['csrf'] ?? '')
        )) {
            throw new RuntimeException('طلب غير صالح');
        }

        $action = is_string($_POST['action']??null)?$_POST['action']:'';
        $id = (int)($_POST['id'] ?? 0);

        if ($action === 'probe') {
            HostDiagnostics::run($db,$id);
            $_SESSION['hosts_notice']='تم اختبار الاتصال. النتيجة مستقلة عن التحقق من الحساب.';
            header('Location: hosts.php#host-'.$id,true,303);exit;
        }
        $db->beginTransaction();

        if ($action === 'save') {

            if (!is_string($_POST['name']??null) || !is_string($_POST['base_url']??null)) throw new RuntimeException('راجع البيانات');
            $name = trim($_POST['name']);
            $url = trim($_POST['base_url']);
            $priority = filter_var($_POST['priority']??1,FILTER_VALIDATE_INT,['options'=>['min_range'=>1,'max_range'=>9999]]);
            if ($priority===false) throw new RuntimeException('راجع الأولوية');
            $id=HostManagement::save($db,$id,$name,$url,$priority);

            // Host records are created and edited here. Package assignment is
            // managed exclusively from package-details.php.
            $_SESSION['hosts_notice'] =
                'تم حفظ الهوست. لربطه بباقة افتح تفاصيل الباقة وأضفه من داخلها';


        } elseif ($action === 'delete') {

            $stmt = $db->prepare(
                'SELECT id FROM hosts WHERE id=?'
            );
            $stmt->execute([$id]);

            if (!$stmt->fetchColumn()) {
                throw new RuntimeException('الهوست غير موجود');
            }

            // حماية جميع السجلات التشغيلية قبل حذف الهوست.
            $checks = [
                [
                    'sql' => 'SELECT COUNT(*) FROM host_events WHERE host_id=?',
                    'params' => [$id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM host_connection_reports WHERE host_id=?',
                    'params' => [$id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM host_country_health WHERE host_id=?',
                    'params' => [$id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM host_isp_health WHERE host_id=?',
                    'params' => [$id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM host_incidents WHERE host_id=?',
                    'params' => [$id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM host_failover_events WHERE from_host_id=? OR to_host_id=?',
                    'params' => [$id, $id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM device_sessions WHERE host_id=?',
                    'params' => [$id]
                ],
                [
                    'sql' => 'SELECT COUNT(*) FROM package_accounts WHERE assigned_host_id=?',
                    'params' => [$id]
                ]
            ];

            foreach ($checks as $check) {
                $stmt = $db->prepare($check['sql']);
                $stmt->execute($check['params']);

                if ((int)$stmt->fetchColumn() > 0) {
                    throw new RuntimeException(
                        'لا يمكن حذف الهوست لارتباطه ببيانات تشغيلية. يمكنك إيقافه بدلاً من ذلك.'
                    );
                }
            }

            $stmt = $db->prepare(
                'DELETE FROM hosts WHERE id=?'
            );
            $stmt->execute([$id]);

            $_SESSION['hosts_notice'] =
                'تم حذف الهوست بنجاح';

        } elseif ($action === 'toggle') {

            $stmt = $db->prepare(
                "UPDATE hosts SET status =
                 CASE WHEN status='active'
                 THEN 'disabled'
                 ELSE 'active' END
                 WHERE id=?"
            );

            $stmt->execute([$id]);

            $_SESSION['hosts_notice'] =
                'تم تحديث حالة الهوست';

        } else {
            throw new RuntimeException(
                'عملية غير صالحة'
            );
        }

        $db->commit();

    } catch (Throwable $e) {

        if ($db->inTransaction()) {
            $db->rollBack();
        }

        // Never send SQL or cURL details to the browser or FastCGI STDERR.
        $duplicate=$e instanceof DuplicateHostException?$e->existing:null;
        if ($duplicate===null && $e instanceof PDOException && $action==='save' && $url!=='') {
            // Handles a competing request that inserted the same URL after preflight.
            try {$duplicate=HostManagement::duplicate($db,$url,$id);}catch(Throwable $ignored){}
        }
        if ($duplicate!==null) {
            $_SESSION['hosts_duplicate_id']=(int)$duplicate['id'];
            $_SESSION['hosts_error']='الرابط موجود مسبقًا باسم «'.$duplicate['name'].'». لم يتم إنشاء سجل مكرر أو تغيير الهوست الموجود.';
        } else {
            $_SESSION['hosts_error']=($e instanceof RuntimeException || $e instanceof InvalidArgumentException) && !($e instanceof PDOException)
                ? $e->getMessage() : 'تعذر إكمال العملية. تحقق من البيانات وأعد المحاولة.';
        }
    }

    header('Location: hosts.php', true, 303);
    exit;
}

$packages = $db->query(
    'SELECT id,name,status FROM packages ORDER BY name'
)->fetchAll(PDO::FETCH_ASSOC);

$hosts = $db->query(
    'SELECT * FROM hosts ORDER BY priority,id'
)->fetchAll(PDO::FETCH_ASSOC);

$edit = null;
$linked = [];

if (isset($_GET['edit'])) {

    $stmt = $db->prepare(
        'SELECT * FROM hosts WHERE id=?'
    );

    $stmt->execute([(int)$_GET['edit']]);

    $edit = $stmt->fetch(PDO::FETCH_ASSOC) ?: null;

}

$total = count($hosts);

$active = (int)$db->query(
    "SELECT COUNT(*) FROM hosts
     WHERE status='active'"
)->fetchColumn();

$incidents = (int)$db->query(
    "SELECT COUNT(*) FROM host_incidents
     WHERE status='open'"
)->fetchColumn();

$countries = (int)$db->query(
    'SELECT COUNT(DISTINCT country_code)
     FROM host_country_health
     WHERE last_checked_at >=
     datetime("now","-5 minutes")'
)->fetchColumn();


// WAJED_GLOBAL_MONITOR_V1
// Count only fresh ISP reports belonging to active hosts.
$ispStats = $db->query("
    SELECT
        COUNT(*) AS total,
        SUM(CASE WHEN ih.status='healthy' THEN 1 ELSE 0 END) AS healthy,
        SUM(CASE WHEN ih.status='slow' THEN 1 ELSE 0 END) AS slow,
        SUM(CASE WHEN ih.status='degraded' THEN 1 ELSE 0 END) AS degraded,
        SUM(CASE WHEN ih.status='unreachable' THEN 1 ELSE 0 END) AS unreachable
    FROM host_isp_health ih
    JOIN hosts h ON h.id=ih.host_id
    WHERE h.status='active'
      AND ih.last_checked_at >= datetime('now','-5 minutes')
")->fetch(PDO::FETCH_ASSOC);

$ispTotal = (int)($ispStats['total'] ?? 0);
$ispHealthy = (int)($ispStats['healthy'] ?? 0);
$ispSlow = (int)($ispStats['slow'] ?? 0);
$ispDegraded = (int)($ispStats['degraded'] ?? 0);
$ispUnreachable = (int)($ispStats['unreachable'] ?? 0);

$ispUnknown = max(
    0,
    $ispTotal - $ispHealthy - $ispSlow
    - $ispDegraded - $ispUnreachable
);

$notice = $_SESSION['hosts_notice'] ?? '';

$error = $_SESSION['hosts_error'] ?? '';
$duplicateId=(int)($_SESSION['hosts_duplicate_id']??0);

unset(
    $_SESSION['hosts_notice'],
    $_SESSION['hosts_error'],
    $_SESSION['hosts_duplicate_id']
);

$labels = [
    'healthy' => 'يعمل',
    'slow' => 'بطيء',
    'degraded' => 'مشكلة جزئية',
    'unreachable' => 'غير قابل للوصول',
    'unknown' => 'غير معروف'
];
?>
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport"
content="width=device-width,initial-scale=1">
<title>WAJED PANEL - Hosts</title>
<link rel="stylesheet" href="assets/style.css?v=2.2.0">

</head>
<body>

<?php require __DIR__ . "/views/sidebar.php"; ?>

<main class="main">

<div class="topbar">
    <div>
        <div class="eyebrow">HOST MANAGEMENT</div>
        <h1>مركز إدارة الهوستات</h1>
        <p><a href="unified-host-monitor.php">مركز المراقبة الموحد ←</a> · <a href="server-compatibility.php">إعدادات توافق السيرفرات ←</a></p>
    </div>
</div>

<?php if ($notice): ?>
<div class="notice success"><?=h($notice)?></div>
<?php endif; ?>

<?php if ($error): ?>
<div class="notice error"><?=h($error)?> <?php if($duplicateId>0):?><a class="secondary-btn" href="#host-<?=$duplicateId?>">عرض الهوست المسجّل والباقات المرتبطة به</a><?php endif;?></div>
<?php endif; ?>

<div class="stats">

<div class="stat">
    <small>إجمالي الهوستات</small>
    <h2><?=$total?></h2>
</div>

<div class="stat">
    <small>الهوستات المفعلة</small>
    <h2 style="color:#36D399"><?=$active?></h2>
</div>

<div class="stat">
    <small>الأعطال المفتوحة</small>
    <h2 style="color:#FF6464"><?=$incidents?></h2>
</div>

<div class="stat">
    <small>الدول ذات البيانات الحديثة</small>
    <h2><?=$countries?></h2>
</div>


</div>

<!-- WAJED GLOBAL MONITOR -->
<section class="panel global-monitor">
    <div class="panel-head">
        <h2>Global Host Monitoring</h2>
        <span class="tag">آخر 5 دقائق</span>
    </div>

    <div class="global-monitor-grid">

        <div class="global-monitor-item">
            <small>الشبكات المراقبة</small>
            <strong><?= $ispTotal ?></strong>
        </div>

        <div class="global-monitor-item">
            <small>تعمل بشكل طبيعي</small>
            <strong class="health-healthy">
                <?= $ispHealthy ?>
            </strong>
        </div>

        <div class="global-monitor-item">
            <small>استجابة بطيئة</small>
            <strong class="health-slow">
                <?= $ispSlow ?>
            </strong>
        </div>

        <div class="global-monitor-item">
            <small>مشكلات جزئية</small>
            <strong class="health-degraded">
                <?= $ispDegraded ?>
            </strong>
        </div>

        <div class="global-monitor-item">
            <small>غير قابلة للوصول</small>
            <strong class="health-unreachable">
                <?= $ispUnreachable ?>
            </strong>
        </div>

        <div class="global-monitor-item">
            <small>حالة غير محددة</small>
            <strong class="health-unknown">
                <?= $ispUnknown ?>
            </strong>
        </div>

    </div>

    <div class="global-monitor-note">
        يتم احتساب الشبكات من تقارير الأجهزة المسجلة
        والمرتبطة بهوستات مفعلة.
        لا تعتبر الشبكات التي لا ترسل تقارير حديثة متاحة.
    </div>
</section>

<section class="panel">

<div class="panel-head">
    <h2><?=$edit ? 'تعديل الهوست' : 'إضافة هوست جديد'?></h2>
</div>

<form method="post" class="ad-form">

<input type="hidden" name="csrf"
value="<?=h($_SESSION['hosts_csrf'])?>">

<input type="hidden" name="action" value="save">

<input type="hidden" name="id"
value="<?=h($edit['id'] ?? 0)?>">

<label>اسم الهوست</label>

<input name="name" required maxlength="100"
placeholder="GOLDEN HOST 01"
value="<?=h($edit['name'] ?? '')?>">

<label>رابط الهوست</label>

<input name="base_url" type="url" required dir="ltr"
placeholder="https://host.example.com:443"
value="<?=h($edit['base_url'] ?? '')?>">

<label>الأولوية العامة</label>

<input type="number" name="priority"
min="1" max="9999" required
value="<?=h($edit['priority'] ?? 1)?>">

<div class="target-note">
الأولوية رقم 1 هي الأعلى.
يمكن تخصيص أولوية مختلفة لكل باقة.
</div>

<div class="target-note">
يتم ربط الهوستات بالباقات من داخل صفحة تفاصيل الباقة فقط.
</div>

<button class="primary-btn">
<?=$edit ? 'حفظ التعديلات' : 'إضافة الهوست'?>
</button>

<?php if ($edit): ?>
<a href="hosts.php" class="secondary-btn">
إلغاء التعديل
</a>
<?php endif; ?>

</form>
</section>

<section class="panel">

<div class="panel-head">
<h2>الهوستات المسجلة</h2>
</div>

<?php if (!$hosts): ?>
<div class="empty">
لا توجد هوستات مسجلة حتى الآن
</div>
<?php endif; ?>

<?php foreach ($hosts as $host): ?>

<div class="host-card" id="host-<?= (int)$host['id'] ?>">

<h2><?=h($host['name'])?></h2>

<p class="host-url"><?=h($host['base_url'])?></p>

<p>
الحالة الإدارية:
<strong class="<?=$host['status']==='active'
? 'health-healthy' : 'health-unreachable'?>">
<?=$host['status']==='active' ? 'نشط' : 'متوقف'?>
</strong>
</p>

<p>الأولوية العامة: <?=h($host['priority'])?></p>
<?php $diagHost=$host; require __DIR__.'/views/host-diagnostic-card.php'; ?>
<form method="post" class="host-actions">
<input type="hidden" name="csrf" value="<?=h($_SESSION['hosts_csrf'])?>">
<input type="hidden" name="id" value="<?=(int)$host['id']?>">
<button class="secondary-btn" name="action" value="probe">اختبار الاتصال من السيرفر</button>
</form>

<?php
$stmt = $db->prepare(
    'SELECT p.id,p.name,ph.priority
     FROM package_hosts ph
     JOIN packages p ON p.id=ph.package_id
     WHERE ph.host_id=? AND ph.is_enabled=1
     ORDER BY ph.priority'
);

$stmt->execute([$host['id']]);

$relations = $stmt->fetchAll(PDO::FETCH_ASSOC);
?>

<h3>الباقات المرتبطة</h3>

<?php foreach ($relations as $relation): ?>
<p>
<a href="package-details.php?id=<?=(int)$relation['id']?>"><?=h($relation['name'])?></a>
— الأولوية <?=h($relation['priority'])?>
</p>
<?php endforeach; ?>

<?php if (!$relations): ?>
<p style="color:#8998B0">غير مرتبط بأي باقة</p>
<?php endif; ?>

<h3>المراقبة حسب الدولة</h3>

<?php
$stmt = $db->prepare(
    "SELECT *,
     CASE WHEN last_checked_at >=
     datetime('now','-10 minutes')
     THEN status ELSE 'unknown' END
     AS current_status
     FROM host_country_health
     WHERE host_id=?
     ORDER BY country_code"
);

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
<th>الأجهزة المتأثرة</th>
<th>سرعة الاستجابة</th>
</tr>

<?php foreach ($health as $row): ?>

<tr>

<td><?=h($row['country_code'])?></td>

<td class="health-<?=h($row['current_status'])?>">
<?=h($labels[$row['current_status']] ?? 'غير معروف')?>
</td>

<td>
<?=$row['current_status']==='unknown'
? '—' : h($row['affected_devices'])?>
</td>

<td>
<?=$row['current_status']==='unknown'
|| $row['average_latency_ms']===null
? '—'
: round((float)$row['average_latency_ms']).' ms'?>
</td>

</tr>

<?php endforeach; ?>

</table>
</div>

<?php endif; ?>

<?php require __DIR__ .
'/views/host-monitor-details.php'; ?>

<div class="host-actions">

<a class="secondary-btn"
href="?edit=<?=$host['id']?>">
تعديل
</a>

<form method="post">

<input type="hidden" name="csrf"
value="<?=h($_SESSION['hosts_csrf'])?>">

<input type="hidden" name="action" value="toggle">

<input type="hidden" name="id"
value="<?=$host['id']?>">

<button class="secondary-btn">
<?=$host['status']==='active'
? 'إيقاف الهوست' : 'تفعيل الهوست'?>
</button>

</form>

<form method="post"
      onsubmit="return confirm('هل أنت متأكد من حذف الهوست نهائياً؟')">
    <input type="hidden" name="csrf"
           value="<?=h($_SESSION['hosts_csrf'])?>">
    <input type="hidden" name="action" value="delete">
    <input type="hidden" name="id"
           value="<?=$host['id']?>">
    <button type="submit" class="danger-btn"
            title="حذف الهوست">
        <svg viewBox="0 0 24 24" fill="none"
             stroke="currentColor" stroke-width="1.8"
             stroke-linecap="round" stroke-linejoin="round"
             width="18" height="18">
            <path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15"/>
            <path d="M10 11v6M14 11v6"/>
        </svg>
        حذف الهوست
    </button>
</form>
</div>
</div>

<?php endforeach; ?>

</section>
</main>
</body>
</html>
