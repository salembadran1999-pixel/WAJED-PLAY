<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';AdminAuth::requireLogin();
require_once __DIR__.'/services/AppearanceSchedule.php';
$db=AdminAuth::database();$error='';
if(($_SERVER['REQUEST_METHOD']??'')==='POST'){
    try{
        if(!AdminAuth::verifyCsrf((string)($_POST['csrf']??'')))throw new RuntimeException('CSRF');
        AppearanceSchedule::save($db,$_POST);
        header('Location: appearance-schedule.php?saved=1',true,303);exit;
    }catch(Throwable $e){$error='تعذر الحفظ. تحقق من الموعد والحقول.';}
}
$v=AppearanceSchedule::read($db);$theme=ExperienceSettings::clean($v['theme']??[]);$names=['LIVE'=>'مباشر','MOVIES'=>'أفلام','SERIES'=>'مسلسلات','REQUESTS'=>'طلبات المحتوى','PLATFORMS'=>'المنصات'];
function wxsh($s):string{return htmlspecialchars((string)$s,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
function wxdate($ts):string{return $ts?(new DateTimeImmutable('@'.(int)$ts))->setTimezone(new DateTimeZone('Africa/Cairo'))->format('Y-m-d\TH:i'):'';}
$state=empty($v['enabled'])?'غير مفعّل':(time()<(int)$v['start']?'مجدول':(time()<(int)$v['end']?'نشط الآن':'انتهى وعاد التصميم الأصلي'));
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>جدولة التصميم</title><link rel="stylesheet" href="assets/style.css"><style>.wx-s{max-width:900px}.wx-s label{display:grid;gap:6px;margin:12px 0}.wx-s input:not([type=checkbox]){width:100%}.wx-s .settings-card{padding:20px;margin:12px 0}.wx-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,275px),1fr));gap:16px}</style></head><body><div class="layout"><?php require_once __DIR__.'/views/icons.php';require __DIR__.'/views/sidebar.php';?><main class="main"><header class="topbar"><div><h1>جدولة التصميم والمناسبات</h1><p>تغيير مؤقت للصفحة الرئيسية حسب توقيت القاهرة، ثم العودة تلقائيًا للهوية الأصلية.</p></div></header><div class="wx-s">
<?php if(isset($_GET['saved'])):?><p class="notice success">تم الحفظ.</p><?php endif;if($error):?><p class="notice error"><?=wxsh($error)?></p><?php endif;?>
<form method="post"><input type="hidden" name="csrf" value="<?=wxsh(AdminAuth::csrf())?>"><div class="settings-card"><h2>حالة الحملة: <?=wxsh($state)?></h2><label style="display:flex"><input type="checkbox" name="enabled" <?=!empty($v['enabled'])?'checked':''?>> تفعيل التصميم المجدول</label><div class="wx-grid"><label>البداية (القاهرة)<input type="datetime-local" name="start" value="<?=wxsh(wxdate($v['start']??0))?>"></label><label>النهاية (القاهرة)<input type="datetime-local" name="end" value="<?=wxsh(wxdate($v['end']??0))?>"></label></div></div>
<div class="settings-card"><h2>الهوية المؤقتة</h2><p>اترك الحقل فارغاً للحفاظ على القيمة الأساسية. استخدم صور HTTPS عامة من استضافتك.</p><div class="wx-grid"><label>لون التحديد<input name="accent" pattern="#[0-9a-fA-F]{6}" value="<?=wxsh($theme['accent'])?>"></label><label>لون البطاقات<input name="surface" pattern="#[0-9a-fA-F]{6}" value="<?=wxsh($theme['surface'])?>"></label><label>الخلفية<input type="url" name="background" value="<?=wxsh($theme['background'])?>"></label><?php foreach($names as $k=>$n):?><label>أيقونة <?=wxsh($n)?><input type="url" name="icons[<?=wxsh($k)?>]" value="<?=wxsh($theme['icons'][$k])?>"></label><?php endforeach;?></div></div><button type="submit">حفظ الجدولة</button></form></div></main></div></body></html>
