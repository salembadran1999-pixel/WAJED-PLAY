<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';
AdminAuth::requireLogin();
require_once __DIR__.'/services/PublicDownloads.php';
$db=AdminAuth::database();$error='';$message='';
if(($_SERVER['REQUEST_METHOD']??'GET')==='POST'){
    try{
        if(!AdminAuth::verifyCsrf((string)($_POST['csrf']??'')))throw new RuntimeException('الجلسة غير صالحة.');
        $current=PublicDownloads::settings($db);
        if(($_POST['action']??'')==='stop'){PublicDownloads::save($db,false,$current['package'],$current['code']);}
        elseif(($_POST['action']??'')==='save'){
            $enabled=isset($_POST['enabled']);$package=(string)($_POST['package']??'');
            if($enabled&&!isset($_POST['confirm']))throw new RuntimeException('أكد أنك اختبرت الإصدار وأنه جاهز للنشر العام.');
            PublicDownloads::save($db,$enabled,$package,trim((string)($_POST['code']??'')));
        }else throw new RuntimeException('إجراء غير صالح.');
        header('Location: downloads.php?saved=1',true,303);exit;
    }catch(Throwable $e){$error=$e instanceof RuntimeException||$e instanceof InvalidArgumentException?$e->getMessage():'تعذر حفظ إعدادات التحميل.';error_log('WAJED downloads admin: '.get_class($e));}
}
function dl_h($v):string{return htmlspecialchars((string)$v,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
$s=['enabled'=>false,'package'=>PublicDownloads::PACKAGES[0],'code'=>''];$r=null;$counts=['total'=>0,'today'=>0];$releases=[];
try{
    $s=PublicDownloads::settings($db);$r=PublicDownloads::release($db,$s['package']);
    $counts=PublicDownloads::stats($db);
    $releases=$db->query("SELECT version_name,version_code,package_name,status,activated_at,file_size FROM app_releases ORDER BY version_code DESC LIMIT 30")->fetchAll(PDO::FETCH_ASSOC);
}catch(Throwable $e){$error='تعذر قراءة بيانات التحميلات. تأكد من تحديث قاعدة البيانات ونظام الإصدارات.';error_log('WAJED downloads read: '.get_class($e));}
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>إدارة التحميلات | WAJED PANEL</title><link rel="stylesheet" href="assets/style.css?v=2.2.0"><style>
.dl-wrap{max-width:1080px}.dl-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;margin:16px 0}.dl-card{background:var(--card,#1c192b);border:1px solid #49405a;border-radius:17px;padding:20px;margin-bottom:15px}.dl-card h2{margin:0 0 12px;font-size:18px}.dl-num{font-size:28px;font-weight:800;color:#d1b0ff}.dl-muted{font-size:13px;color:var(--muted,#ada3bc);line-height:1.7}.dl-columns{display:grid;grid-template-columns:1fr 1fr;gap:16px}.dl-card input:not([type=checkbox]),.dl-card select{width:100%;display:block;margin:6px 0 14px}.dl-link{display:flex;flex-wrap:wrap;align-items:center;gap:8px;margin:12px 0}.dl-link a{color:#d5bdff;overflow-wrap:anywhere}.dl-qr{width:124px;height:124px;border-radius:9px;background:white;padding:2px}.dl-actions{display:flex;gap:8px;flex-wrap:wrap;margin:15px 0}.dl-stop{background:#94404c!important}.dl-table{overflow:auto}.dl-table table{width:100%;border-collapse:collapse;min-width:620px}.dl-table td,.dl-table th{padding:10px;text-align:right;border-bottom:1px solid #49405a}.dl-card label{display:block;margin:8px 0}@media(max-width:720px){.dl-columns{grid-template-columns:1fr}.dl-grid{grid-template-columns:1fr 1fr}.dl-card{padding:15px}}
</style></head><body><div class="layout"><?php require_once __DIR__.'/views/icons.php';require __DIR__.'/views/sidebar.php';?><main class="main"><header class="topbar"><div><h1>إدارة التحميلات</h1><p>صفحة عامة ورابط ثابت لآخر إصدار نشط</p></div></header><div class="dl-wrap">
<?php if(isset($_GET['saved'])&&$error===''):?><div class="notice success">تم حفظ إعدادات التحميل العام.</div><?php endif;?><?php if($error!==''):?><div class="notice error"><?=dl_h($error)?></div><?php endif;?>
<div class="dl-grid"><section class="dl-card"><div class="dl-muted">تحميلات بدأت اليوم</div><div class="dl-num"><?=number_format((int)$counts['today'])?></div></section><section class="dl-card"><div class="dl-muted">إجمالي طلبات التحميل</div><div class="dl-num"><?=number_format((int)$counts['total'])?></div></section><section class="dl-card"><div class="dl-muted">النسخة العامة</div><div class="dl-num"><?=$s['enabled']&&$r?dl_h($r['version_name']):'متوقفة'?></div></section></div>
<div class="dl-columns"><section class="dl-card"><h2>التحكم في إتاحة التنزيل</h2><p class="dl-muted">يُستخدم نفس الإصدار النشط من قسم تحديثات التطبيق، دون رفع مكرر. تفعيل إصدار جديد للحزمة المختارة يغيّر ملف الرابط تلقائياً.</p>
<form method="post"><input type="hidden" name="csrf" value="<?=dl_h(AdminAuth::csrf())?>"><input type="hidden" name="action" value="save">
<label><input type="checkbox" name="enabled" value="1" <?=$s['enabled']?'checked':''?>> إتاحة التحميل للعموم</label>
<label>الحزمة العامة<select name="package"><?php foreach(PublicDownloads::PACKAGES as $p):?><option value="<?=dl_h($p)?>" <?=$p===$s['package']?'selected':''?>><?=dl_h($p)?><?=$p===PublicDownloads::PACKAGES[1]?' (Debug – اختبار)':' (إنتاج)'?></option><?php endforeach;?></select></label>
<label>كود Downloader (اختياري)<input name="code" value="<?=dl_h($s['code'])?>" inputmode="numeric" pattern="[0-9]{4,12}" maxlength="12" placeholder="الكود من AFTVnews"></label>
<p class="dl-muted">أنشئ الكود من <a href="https://go.aftvnews.com/" target="_blank" rel="noopener noreferrer">AFTVnews</a> باستخدام رابط APK المباشر الثابت، ثم احفظه هنا. للتوزيع العام استخدم نسخة إنتاجية موقعة بنفس المفتاح؛ Debug للاختبارات فقط.</p>
<label><input type="checkbox" name="confirm" value="1"> أؤكد أن الإصدار النشط وأي إصدار أفعّله لاحقاً لهذه الحزمة مخصص للنشر العام وقد تم اختباره.</label>
<div class="dl-actions"><button type="submit">حفظ الإعدادات</button></div></form>
<form method="post"><input type="hidden" name="csrf" value="<?=dl_h(AdminAuth::csrf())?>"><input type="hidden" name="action" value="stop"><button class="dl-stop" type="submit">إيقاف التحميل العام الآن</button></form></section>
<section class="dl-card"><h2>روابط التحميل الثابتة</h2><p class="dl-muted">صفحة التحميل</p><div class="dl-link"><a href="download.php" target="_blank" rel="noopener"><?=dl_h(PublicDownloads::URL)?></a></div><p class="dl-muted">رابط APK المباشر</p><div class="dl-link"><a href="get-apk.php"><?=dl_h(str_replace('download.php','get-apk.php',PublicDownloads::URL))?></a></div>
<img class="dl-qr" src="assets/images/wajed-download-qr.png" alt="رمز QR للتحميل"><p class="dl-muted">هذا الرمز ثابت للدومين الحالي goldenrq.xyz. الكود: <?=dl_h($s['code']?:'غير مسجل')?></p>
<p class="dl-muted">الإحصاءات تحسب بداية طلب التحميل، وليست عدد التثبيتات أو العملاء الفريدين. التوقف هنا لا يوقف تحديثات العملاء المصادق عليها.</p><a href="updates.php">انتقال لإدارة إصدارات APK</a></section></div>
<section class="dl-card"><h2>آخر 30 إصدارًا محفوظًا</h2><div class="dl-table"><table><thead><tr><th>الإصدار</th><th>الحزمة</th><th>الحجم</th><th>الحالة</th></tr></thead><tbody><?php foreach($releases as $row):?><tr><td><?=dl_h($row['version_name'])?> · <?=(int)$row['version_code']?></td><td><?=dl_h($row['package_name'])?></td><td><?=number_format($row['file_size']/1048576,1)?> MB</td><td><?=$row['status']==='active'?'نشط':($row['status']==='draft'?'مسودة':'متوقف')?></td></tr><?php endforeach;?></tbody></table></div></section>
</div></main></div></body></html>
