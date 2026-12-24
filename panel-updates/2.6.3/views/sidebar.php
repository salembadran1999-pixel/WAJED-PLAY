<?php
require_once __DIR__ . '/../services/PanelSettings.php';
$sidebarLogo = PanelSettings::logo(AdminAuth::database());
$currentPage = basename($_SERVER['SCRIPT_NAME'] ?? 'index.php');
?>
<link rel="stylesheet" href="assets/panel-unified.css?v=3.0.0">
<?php

$menuGroups = [
    'الرئيسية' => [
        ['index.php', 'لوحة المعلومات', 'home'],
    ],
    'الخوادم والتوجيه' => [
        ['hosts.php', 'إدارة الهوستات', 'server'],
        ['host-monitor.php', 'مراقبة الهوستات', 'server'],
        ['routing.php', 'التوجيه والتبديل التلقائي', 'route'],
    ],
    'العملاء والاشتراكات' => [
        ['packages.php', 'الباقات وأكواد التفعيل', 'package'],
        ['accounts.php', 'حسابات العملاء', 'users'],
        ['distributors.php', 'إدارة الموزعين', 'users'],
        ['distributor.php', 'بوابة الموزعين والاشتراكات', 'playlist'],
        ['devices.php', 'الأجهزة والحسابات', 'users'],
        ['playlists.php', 'الأجهزة والتفعيل الموحد', 'playlist'],
    ],
    'المحتوى والتواصل' => [
        ['ads.php', 'الإعلانات والبنرات', 'ads'],
        ['notifications.php', 'الإشعارات', 'bell'],
        ['live-ticker.php', 'شريط أخبار البث', 'ticker'],
        ['requests.php', 'طلبات العملاء', 'requests'],
        ['content.php', 'إدارة المحتوى', 'content'],
        ['tmdb.php', 'TMDB وتصنيف المنصات', 'content'],
    ],
    'التطبيق والإعدادات' => [
        ['updates.php', 'تحديثات التطبيق', 'update'],
        ['downloads.php', 'إدارة التحميلات', 'update'],
        ['branding.php', 'الهوية والشعار', 'image'],
        ['visibility.php', 'إظهار وإخفاء', 'settings'],
        ['maintenance.php', 'الصيانة والتحديث', 'settings'],
        ['experience.php', 'تخصيص الواجهة والأتمتة', 'settings'],
        ['appearance-schedule.php', 'جدولة التصميم والمناسبات', 'image'],
        ['app-performance.php', 'مراقبة أداء التطبيق', 'server'],
        ['settings.php', 'إعدادات النظام', 'settings'],
    ],
];

$menuIcons = [
    'ticker' => '<rect x="2" y="4" width="20" height="16" rx="2"/><path d="M2 14h20M6 17h3m3 0h6M10 7l5 3-5 3z"/>',
    'content' => '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M10 8l6 4-6 4z"/>',

    'update' => '<path d="M12 3v12M7 10l5 5 5-5M4 16v5h16v-5"/>',

    'home' => '<rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/>',
    'ads' => '<path d="M3 9v6h4l12 5V4L7 9H3z"/><path d="M7 15l2 6h4"/>',
    'bell' => '<path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9"/><path d="M10 21h4"/>',
    'requests' => '<rect x="5" y="3" width="14" height="18" rx="2"/><path d="M8 8h8M8 12h8M8 16h5"/>',
    'package' => '<path d="M3 7l9-5 9 5v10l-9 5-9-5zM3 7l9 5 9-5M12 12v10"/>',
    'server' => '<rect x="3" y="3" width="18" height="7" rx="2"/><rect x="3" y="14" width="18" height="7" rx="2"/><path d="M7 6.5h1M7 17.5h1"/>',
    'route' => '<circle cx="6" cy="6" r="2"/><circle cx="18" cy="18" r="2"/><path d="M8 6h4a4 4 0 0 1 4 4v4a4 4 0 0 0 4 4M6 8v4a4 4 0 0 0 4 4h6"/>',
    'users' => '<circle cx="12" cy="7" r="4"/><path d="M4 21v-2a8 8 0 0 1 16 0v2"/>',
    'playlist' => '<rect x="3" y="4" width="13" height="16" rx="2"/><path d="M7 8h5M7 12h5M7 16h3M19 8v9a2 2 0 1 1-2-2h2"/>',
    'settings' => '<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="3"/><path d="M12 1v3M12 20v3M1 12h3M20 12h3"/>',
    'image' => '<rect x="3" y="3" width="18" height="18" rx="2"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/>',
];
?>


<div class="mobile-header">
    <div class="mobile-brand">
        <img src="<?= htmlspecialchars($sidebarLogo, ENT_QUOTES, 'UTF-8') ?>"
             alt="WAJED PLAY">
        <div>
            <strong>WAJED PANEL</strong>
            <small>لوحة التحكم</small>
        </div>
    </div>
<button type="button" class="mobile-menu-btn"
        aria-label="فتح القائمة"
        aria-controls="wajed-sidebar"
        aria-expanded="false">
    <svg viewBox="0 0 24 24" fill="none"
         stroke="currentColor" stroke-width="2">
        <path d="M3 6h18M3 12h18M3 18h18"/>
    </svg>
    <span>القائمة</span>
</button>
</div>


<div class="sidebar-overlay" aria-hidden="true"></div>

<aside class="sidebar" id="wajed-sidebar">
    <div class="brand">
        
<img class="brand-logo"
     src="<?= htmlspecialchars($sidebarLogo, ENT_QUOTES, 'UTF-8') ?>"
     alt="WAJED PLAY">

        <div class="brand-text">
            <strong>WAJED</strong>
            <small>لوحة التحكم</small>
        </div>
        <button type="button" class="sidebar-close"
                aria-label="إغلاق القائمة">
    <svg viewBox="0 0 24 24" width="22" height="22"
         fill="none" stroke="currentColor" stroke-width="2">
        <path d="M6 6l12 12M18 6L6 18"/>
    </svg>
    </button>
    </div>

    <?php foreach ($menuGroups as $group => $items): ?>
        <div class="menu-title"><?= $group ?></div>

        <?php foreach ($items as [$url, $label, $icon]): ?>
            <?php
            $available = is_file(__DIR__ . '/../' . $url);
            $active = $currentPage === $url;
            ?>

            <a class="nav<?= $active ? ' active' : '' ?><?= !$available ? ' nav-disabled' : '' ?>"
               <?php if ($available): ?>
               href="<?= $url ?>"
               <?php else: ?>
               href="#"
    data-coming-soon="<?= htmlspecialchars($label, ENT_QUOTES, 'UTF-8') ?>"
               <?php endif; ?>
               <?= $active ? 'aria-current="page"' : '' ?>>

                <svg class="nav-icon" viewBox="0 0 24 24"
                     fill="none" stroke="currentColor"
                     stroke-width="1.6"
                     stroke-linecap="round"
                     stroke-linejoin="round"
                     aria-hidden="true">
                    <?= $menuIcons[$icon] ?>
                </svg>

                <span><?= $label ?></span>

                <?php if ($url === 'requests.php' && isset($pending)): ?>
                    <b><?= (int)$pending ?></b>
                <?php endif; ?>
            </a>
        <?php endforeach; ?>
    <?php endforeach; ?>

    
    <div class="admin-profile">

        <div class="admin-profile-info">

            <div class="admin-avatar">
                <svg viewBox="0 0 24 24"
                     fill="none" stroke="currentColor"
                     stroke-width="1.7">
                    <circle cx="12" cy="7" r="4"/>
                    <path d="M4 21v-2a8 8 0 0 1 16 0v2"/>
                </svg>
            </div>

            <div class="admin-details">
                <strong><?= htmlspecialchars((string)((AdminAuth::current()['username'] ?? 'مدير النظام')), ENT_QUOTES, 'UTF-8') ?></strong>
                <small>مدير النظام</small>
                <div class="admin-online">
                    <i></i>
                    جلسة نشطة
                </div>
            </div>

        </div>

        <form method="post" action="logout.php">

            <input type="hidden" name="csrf"
                value="<?= htmlspecialchars(AdminAuth::csrf(), ENT_QUOTES, 'UTF-8') ?>">

            <button type="submit" class="admin-logout">

                <svg viewBox="0 0 24 24"
                     fill="none" stroke="currentColor"
                     stroke-width="1.7"
                     stroke-linecap="round"
                     stroke-linejoin="round">
                    <path d="M10 4H4v16h6M9 12h12M16 7l5 5-5 5"/>
                </svg>

                تسجيل الخروج

            </button>

        </form>

    </div>

<div class="sidebar-footer">
        WAJED PLAY<br>
        
<small>نظام الإدارة المركزي</small>
<div class="owner-rights">
    <small>جميع الحقوق محفوظة © 2026</small>
    <strong><?= htmlspecialchars((string)((AdminAuth::current()['username'] ?? 'مدير النظام')), ENT_QUOTES, 'UTF-8') ?></strong>
    <small>مالك حقوق لوحة WAJED PANEL</small>
</div>

    </div>
</aside>

<script>
(function () {
    const button = document.querySelector('.mobile-menu-btn');
    const close = document.querySelector('.sidebar-close');
    const overlay = document.querySelector('.sidebar-overlay');
    const sidebar = document.getElementById('wajed-sidebar');

    function toggleMenu(open) {
        document.body.classList.toggle('menu-open', open);
        button.setAttribute('aria-expanded', String(open));
        if (open) close.focus();
        else if (window.innerWidth <= 650) button.focus();
    }

    button.addEventListener('click', () => {
        toggleMenu(!document.body.classList.contains('menu-open'));
    });

    close.addEventListener('click', () => toggleMenu(false));
    overlay.addEventListener('click', () => toggleMenu(false));

    sidebar.querySelectorAll('a[href]').forEach(link => {
        link.addEventListener('click', () => toggleMenu(false));
    });

    document.addEventListener('keydown', event => {
        if (event.key === 'Escape' &&
            document.body.classList.contains('menu-open')) {
            toggleMenu(false);
        }
    });

    window.matchMedia('(max-width:650px)')
        .addEventListener('change', () => toggleMenu(false));
})();
</script>
<?php require __DIR__ . '/coming-soon.php'; ?>
