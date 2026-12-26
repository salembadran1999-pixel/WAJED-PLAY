<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';
require_once __DIR__.'/services/HostDiagnostics.php';
AdminAuth::requireLogin();$db=AdminAuth::database();
try{StreamCompatibility::ensureDiagnostics($db);}catch(PDOException $e){/* Display still works without diagnostic storage. */}
function sc($v):string{return htmlspecialchars((string)$v,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
$notice='';$bad=false;
if($_SERVER['REQUEST_METHOD']==='POST'){
 try{
  if(!is_string($_POST['csrf']??null)||!AdminAuth::verifyCsrf($_POST['csrf']))throw new RuntimeException('طلب غير صالح');
  $id=filter_var($_POST['host_id']??null,FILTER_VALIDATE_INT,['options'=>['min_range'=>1]]);
  if($id===false)throw new RuntimeException('اختر الهوست');
  if(($_POST['action']??'')==='probe'){
   HostDiagnostics::run($db,$id);
   $_SESSION['wajed_compat_probe']=true;header('Location: server-compatibility.php#host-'.$id,true,303);exit;
  }
  if(($_POST['action']??'')==='test_account'){
   if(!is_string($_POST['test_user']??null)||!is_string($_POST['test_pass']??null)||($_POST['test_consent']??'')!=='1')throw new RuntimeException('أكد أن الحساب التجريبي مصرح به.');
   HostDiagnostics::testAccount($db,$id,trim($_POST['test_user']),$_POST['test_pass'],($_POST['allow_http']??'')==='1');
   $_SESSION['wajed_compat_account']=true;header('Location: server-compatibility.php#host-'.$id,true,303);exit;
  }
  $db->beginTransaction();
  StreamCompatibility::save($db,$id,$_POST);
  StreamCompatibility::saveDirect($db,$id,($_POST['direct_mode']??'')==='1');
  $db->commit();
  $_SESSION['wajed_compat_saved']=true;header('Location: server-compatibility.php',true,303);exit;
 }catch(Throwable $e){if($db->inTransaction())$db->rollBack();$bad=true;$notice=($e instanceof RuntimeException || $e instanceof InvalidArgumentException) && !($e instanceof PDOException)?$e->getMessage():'تعذر إكمال العملية. تحقق من الإعدادات وصلاحية الجلسة.';}
}
if(!empty($_SESSION['wajed_compat_account'])){$notice='تم اختبار الحساب التجريبي. لم تُحفظ بيانات الدخول.';unset($_SESSION['wajed_compat_account']);}
if(!empty($_SESSION['wajed_compat_probe'])){$notice='تم اختبار الاتصال من اللوحة.';unset($_SESSION['wajed_compat_probe']);}
if(!empty($_SESSION['wajed_compat_saved'])){$notice='تم الحفظ. يسري الخيار عند اتصال العميل باللوحة مجدداً.';unset($_SESSION['wajed_compat_saved']);}
$hosts=$db->query('SELECT id,name,base_url,status FROM hosts ORDER BY priority,id')->fetchAll(PDO::FETCH_ASSOC);
$options=['api'=>['auto'=>'تلقائي (player_api ثم panel_api عند غياب المسار)','player_api.php'=>'player_api.php','panel_api.php'=>'panel_api.php'],'live_style'=>['auto'=>'تلقائي','standard'=>'/live/user/pass/id.ext','legacy'=>'/user/pass/id','legacy_extension'=>'/user/pass/id.ext','extensionless'=>'/live/user/pass/id'],'live_extension'=>['auto'=>'تلقائي / بيانات السيرفر','ts'=>'MPEG-TS','m3u8'=>'HLS']];
$labels=['api'=>'مسار API','live_style'=>'صيغة رابط البث المباشر','live_extension'=>'امتداد البث'];
?><!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>توافق السيرفرات | WAJED</title><link rel="stylesheet" href="assets/style.css"><style>.sc-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,320px),1fr));gap:14px}.sc-card{padding:18px}.sc-card label{display:block;margin:12px 0 5px}.sc-card select{width:100%;max-width:100%}.sc-card small{display:block;overflow-wrap:anywhere}.sc-card button{margin-top:16px;width:100%}.sc-card h2{margin:0 0 8px;font-size:17px}</style></head><body><div class="layout"><?php require_once __DIR__.'/views/icons.php';require __DIR__.'/views/sidebar.php';?><main class="main"><header class="topbar"><div><h1>توافق السيرفرات</h1><p>ضبط مسارات الاتصال وصيغة البث لكل هوست، مع الحفاظ على التحقق من الاشتراك.</p></div><a href="unified-host-monitor.php">مركز المراقبة الموحد</a> · <a href="hosts.php">إدارة الهوستات</a></header>
<?php if($notice):?><p class="notice <?=$bad?'error':'success'?>"><?=sc($notice)?></p><?php endif;?>
<div class="panel sc-card"><p>الافتراضي تلقائي. غيّر الخيارات فقط إذا كان مزود السيرفر يدعم الصيغة. User-Agent: <bdi><?=sc(StreamCompatibility::USER_AGENT)?></bdi>. يتم رفض التحويلات إلى هوست آخر أثناء تسجيل الاشتراك؛ استخدم عنوان المزود النهائي المعتمد عند الحاجة. لا يتم تعطيل TLS أو التحقق من صلاحية الحساب.</p><p>إعدادات البث تطبق على التطبيق المحدث بعد إعادة الاتصال. نتيجة آخر محاولة للتفعيل تظهر منفصلة عن فحص الاتصال من اللوحة. اختر الاتصال المباشر فقط إذا أكد مزود السيرفر أنه يسمح للمشترك بالتحقق من جهازه بدلاً من الـ VPS. لا يعتبر طلب التحقق المباشر نجاحاً؛ التطبيق يتحقق من الحساب قبل تحميل المحتوى.</p></div>
<?php $hb=HostDiagnostics::heartbeat($db);?><div class="panel sc-card"><strong>المراقبة الدورية · 2.6.9</strong><p><?=!$hb?'لم يسجل العامل نبضاً بعد':(time()-(int)$hb['checked_at']>180?'العامل متوقف أو متأخر':'نبض العامل حديث')?><?php if($hb):?> · آخر دورة <?=sc(gmdate('Y-m-d H:i:s',(int)$hb['checked_at']))?> UTC · <?=(int)$hb['processed']?> هوست · <?=sc($hb['state'])?><?php endif;?></p></div><div class="sc-grid"><?php foreach($hosts as $h):$values=StreamCompatibility::get($db,(int)$h['id']);?><form class="panel sc-card" method="post" id="host-<?=(int)$h['id']?>"><h2><?=sc($h['name'])?></h2><small dir="ltr"><?=sc($h['base_url'])?></small><?php $diagHost=$h;require __DIR__.'/views/host-diagnostic-card.php';?><input type="hidden" name="csrf" value="<?=sc(AdminAuth::csrf())?>"><input type="hidden" name="host_id" value="<?=(int)$h['id']?>"><?php foreach($options as $key=>$choices):?><label for="sc-<?=sc($key)?>-<?=(int)$h['id']?>"><?=sc($labels[$key])?></label><select id="sc-<?=sc($key)?>-<?=(int)$h['id']?>" name="<?=sc($key)?>"><?php foreach($choices as $v=>$label):?><option value="<?=sc($v)?>" <?=$values[$key]===$v?'selected':''?>><?=sc($label)?></option><?php endforeach;?></select><?php endforeach;?><label>طريقة التحقق من الحساب</label><select name="direct_mode"><option value="0" <?=!StreamCompatibility::directEnabled($db,(int)$h['id'])?'selected':''?>>التحقق عبر اللوحة (افتراضي)</option><option value="1" <?=StreamCompatibility::directEnabled($db,(int)$h['id'])?'selected':''?>>التحقق المباشر من جهاز العميل (بإذن المزود)</option></select><button type="submit" name="action" value="save">حفظ إعدادات الهوست</button><button type="submit" class="secondary-btn" name="action" value="probe">اختبار الاتصال من السيرفر (بدون حفظ التغييرات)</button><details style="margin-top:16px"><summary>اختبار حساب تجريبي مصرح به</summary><p>اختبار منفصل من الـ VPS، لا يغير الإعدادات ولا يحفظ الحساب.</p><label>اسم المستخدم</label><input name="test_user" autocomplete="off" maxlength="256"><label>كلمة المرور</label><input type="password" name="test_pass" autocomplete="new-password" maxlength="256"><label><input type="checkbox" name="test_consent" value="1"> الحساب مخصص للاختبار بإذن المزود</label><label><input type="checkbox" name="allow_http" value="1"> أوافق على إرسال بيانات الاختبار عبر HTTP غير المشفر عند الحاجة</label><button name="action" value="test_account" type="submit">اختبار الحساب</button></details></form><?php endforeach;?></div></main></div></body></html>
