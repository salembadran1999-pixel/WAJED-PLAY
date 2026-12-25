<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';
require_once __DIR__.'/services/StreamCompatibility.php';
AdminAuth::requireLogin();$db=AdminAuth::database();
try{StreamCompatibility::ensureDiagnostics($db);}catch(PDOException $e){/* Display still works without diagnostic storage. */}
function sc($v):string{return htmlspecialchars((string)$v,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
$notice='';$bad=false;
if($_SERVER['REQUEST_METHOD']==='POST'){
 try{
  if(!is_string($_POST['csrf']??null)||!AdminAuth::verifyCsrf($_POST['csrf']))throw new RuntimeException('طلب غير صالح');
  $id=filter_var($_POST['host_id']??null,FILTER_VALIDATE_INT,['options'=>['min_range'=>1]]);
  if($id===false)throw new RuntimeException('اختر الهوست');
  StreamCompatibility::save($db,$id,$_POST);
  StreamCompatibility::saveDirect($db,$id,($_POST['direct_mode']??'')==='1');
  $_SESSION['wajed_compat_saved']=true;header('Location: server-compatibility.php',true,303);exit;
 }catch(Throwable $e){$bad=true;$notice='تعذر الحفظ. تحقق من الإعدادات وصلاحية الجلسة.';}
}
if(!empty($_SESSION['wajed_compat_saved'])){$notice='تم الحفظ. يسري الخيار عند اتصال العميل باللوحة مجدداً.';unset($_SESSION['wajed_compat_saved']);}
$hosts=$db->query('SELECT id,name,base_url,status FROM hosts ORDER BY priority,id')->fetchAll(PDO::FETCH_ASSOC);
$options=['api'=>['auto'=>'تلقائي (player_api ثم panel_api عند غياب المسار)','player_api.php'=>'player_api.php','panel_api.php'=>'panel_api.php'],'live_style'=>['auto'=>'تلقائي','standard'=>'/live/user/pass/id.ext','legacy'=>'/user/pass/id','legacy_extension'=>'/user/pass/id.ext','extensionless'=>'/live/user/pass/id'],'live_extension'=>['auto'=>'تلقائي / بيانات السيرفر','ts'=>'MPEG-TS','m3u8'=>'HLS']];
$labels=['api'=>'مسار API','live_style'=>'صيغة رابط البث المباشر','live_extension'=>'امتداد البث'];
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>توافق السيرفرات | WAJED</title><link rel="stylesheet" href="assets/style.css"><style>.sc-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,320px),1fr));gap:14px}.sc-card{padding:18px}.sc-card label{display:block;margin:12px 0 5px}.sc-card select{width:100%;max-width:100%}.sc-card small{display:block;overflow-wrap:anywhere}.sc-card button{margin-top:16px;width:100%}.sc-card h2{margin:0 0 8px;font-size:17px}</style></head><body><div class="layout"><?php require_once __DIR__.'/views/icons.php';require __DIR__.'/views/sidebar.php';?><main class="main"><header class="topbar"><div><h1>توافق السيرفرات</h1><p>ضبط مسارات الاتصال وصيغة البث لكل هوست، مع الحفاظ على التحقق من الاشتراك.</p></div><a href="hosts.php">إدارة الهوستات</a></header>
<?php if($notice):?><p class="notice <?=$bad?'error':'success'?>"><?=sc($notice)?></p><?php endif;?>
<div class="panel sc-card"><p>الافتراضي تلقائي. غيّر الخيارات فقط إذا كان مزود السيرفر يدعم الصيغة. User-Agent: <bdi><?=sc(StreamCompatibility::USER_AGENT)?></bdi>. يتم رفض التحويلات إلى هوست آخر أثناء تسجيل الاشتراك؛ استخدم عنوان المزود النهائي المعتمد عند الحاجة. لا يتم تعطيل TLS أو التحقق من صلاحية الحساب.</p><p>إعدادات البث تطبق على التطبيق المحدث بعد إعادة الاتصال. نتيجة آخر محاولة تظهر هنا وفي سجل PHP دون بيانات الاشتراك. اختر الاتصال المباشر فقط إذا أكد مزود السيرفر أنه يسمح للمشترك بالتحقق من جهازه بدلاً من الـ VPS. لا يعتبر طلب التحقق المباشر نجاحاً؛ التطبيق يتحقق من الحساب قبل تحميل المحتوى.</p></div>
<div class="sc-grid"><?php foreach($hosts as $h):$values=StreamCompatibility::get($db,(int)$h['id']);$check=StreamCompatibility::lastCheck($db,(int)$h['id']);?><form class="panel sc-card" method="post"><h2><?=sc($h['name'])?></h2><small dir="ltr"><?=sc($h['base_url'])?></small><p>آخر محاولة تفعيل: <?php if($check):?><bdi><?=sc($check['result'])?></bdi> · <?=sc((new DateTimeImmutable('@'.(int)$check['checked_at']))->setTimezone(new DateTimeZone('Africa/Cairo'))->format('Y/m/d H:i:s'))?><?php else:?>لم تُسجّل بعد<?php endif;?></p><input type="hidden" name="csrf" value="<?=sc(AdminAuth::csrf())?>"><input type="hidden" name="host_id" value="<?=(int)$h['id']?>"><?php foreach($options as $key=>$choices):?><label for="sc-<?=sc($key)?>-<?=(int)$h['id']?>"><?=sc($labels[$key])?></label><select id="sc-<?=sc($key)?>-<?=(int)$h['id']?>" name="<?=sc($key)?>"><?php foreach($choices as $v=>$label):?><option value="<?=sc($v)?>" <?=$values[$key]===$v?'selected':''?>><?=sc($label)?></option><?php endforeach;?></select><?php endforeach;?><label>طريقة التحقق من الحساب</label><select name="direct_mode"><option value="0" <?=!StreamCompatibility::directEnabled($db,(int)$h['id'])?'selected':''?>>التحقق عبر اللوحة (افتراضي)</option><option value="1" <?=StreamCompatibility::directEnabled($db,(int)$h['id'])?'selected':''?>>التحقق المباشر من جهاز العميل (بإذن المزود)</option></select><button type="submit">حفظ إعدادات الهوست</button></form><?php endforeach;?></div></main></div></body></html>
