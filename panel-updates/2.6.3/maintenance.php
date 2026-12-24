<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';
AdminAuth::requireLogin();
require_once __DIR__.'/services/PanelServiceStatus.php';
$db=AdminAuth::database();
$error='';
if(($_SERVER['REQUEST_METHOD']??'')==='POST'){
    try{
        if(!AdminAuth::verifyCsrf((string)($_POST['csrf']??'')))throw new RuntimeException('Invalid session');
        $action=(string)($_POST['action']??'');
        if($action==='stop'){PanelServiceStatus::stop($db);header('Location: maintenance.php?stopped=1',true,303);exit;}
        elseif($action==='activate'){
            $mode=(string)($_POST['mode']??'');
            if(!in_array($mode,['maintenance','update'],true))throw new InvalidArgumentException('Invalid mode');
            $hours=filter_var($_POST['hours']??null,FILTER_VALIDATE_INT,['options'=>['min_range'=>0,'max_range'=>168]]);
            $minutes=filter_var($_POST['minutes']??null,FILTER_VALIDATE_INT,['options'=>['min_range'=>0,'max_range'=>59]]);
            if($hours===false||$minutes===false)throw new InvalidArgumentException('Invalid duration');
            $start=trim((string)($_POST['start']??''));$ts=0;
            if($start!==''){$date=DateTimeImmutable::createFromFormat('!Y-m-d\TH:i',$start,new DateTimeZone('Africa/Cairo'));if(!$date||$date->format('Y-m-d\TH:i')!==$start)throw new InvalidArgumentException('Invalid date');$ts=$date->getTimestamp();}
            $duration=$hours*60+$minutes;$end=trim((string)($_POST['end']??''));
            if($end!==''){$date=DateTimeImmutable::createFromFormat('!Y-m-d\TH:i',$end,new DateTimeZone('Africa/Cairo'));if(!$date||$date->format('Y-m-d\TH:i')!==$end)throw new InvalidArgumentException('Invalid end');if(!$ts)$ts=time();$duration=(int)ceil(($date->getTimestamp()-$ts)/60);}
            PanelServiceStatus::save($db,$mode,(string)($_POST['message']??''),$duration,$ts);
        }else throw new RuntimeException('Invalid action');
        header('Location: maintenance.php?saved=1',true,303);exit;
    }catch(Throwable $e){error_log('WAJED service mode: '.get_class($e));$error=($action??'')==='stop'?'تعذر إيقاف الوضع. تحقق من اتصال قاعدة البيانات والجلسة ثم أعد المحاولة.':'تعذر الحفظ. تحقق من الجلسة والمدة والرسالة ثم حاول مرة أخرى.';}
}
$statusError=false;
try {
    $status=PanelServiceStatus::read($db);
    $scheduled=PanelServiceStatus::scheduled($db);
} catch(Throwable $e) {
    error_log('WAJED service status read: '.get_class($e));
    $statusError=true;
    $status=['mode'=>'normal','message'=>'','ends_at'=>0,'server_time'=>time()];
    $scheduled=null;
}
$active=$status['mode']!=='normal';
$modeLabel=$statusError?'تعذر قراءة الحالة':(['normal'=>'التشغيل الطبيعي','maintenance'=>'وضع الصيانة','update'=>'وضع التحديث'][$status['mode']]);
function sm_h($s):string{return htmlspecialchars((string)$s,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
?>
<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>الصيانة والتحديث | WAJED PANEL</title><link rel="stylesheet" href="assets/style.css?v=2.2.0">
<style>
.sm-wrap{max-width:980px}.sm-grid{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);gap:16px;align-items:start}.sm-card{padding:22px;border-radius:18px}.sm-card h2{font-size:17px;margin:0 0 15px}.sm-current{display:flex;align-items:center;gap:10px;font-size:18px;font-weight:bold;line-height:1.5}.sm-dot{height:12px;width:12px;background:#46cfa6;border-radius:50%;box-shadow:0 0 15px #46cfa670}.sm-dot.active{background:#ffcd60;box-shadow:0 0 15px #ffcd6070}.sm-time{font-size:clamp(28px,5vw,42px);font-variant-numeric:tabular-nums;color:#fbd475;letter-spacing:2px;margin:18px 0;text-align:center;direction:ltr}.sm-message{color:var(--muted,#c4b6ce);white-space:pre-wrap;overflow-wrap:anywhere}.sm-modes{display:grid;grid-template-columns:1fr 1fr;gap:8px;margin:8px 0 18px}.sm-choice{display:flex;align-items:center;gap:7px;padding:13px;border:1px solid var(--border,#42344e);border-radius:10px;cursor:pointer}.sm-choice input{width:18px;height:18px;accent-color:#ae80ed}.sm-card textarea{width:100%;min-height:85px;resize:vertical}.sm-duo{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin:12px 0}.sm-field label{display:block;margin:0 0 7px;font-size:12px;font-weight:600}.sm-field input{width:100%}.sm-actions{display:flex;gap:10px;flex-wrap:wrap;margin-top:16px}.sm-actions button{font-weight:700;min-height:44px}.sm-stop{background:#117b62!important;border-color:#24c49b!important;color:#fff!important;width:100%;font-size:15px}.sm-stop:hover,.sm-stop:focus-visible{background:#159575!important;outline:2px solid #6ce3bc;outline-offset:2px}.sm-dot.unknown{background:#f07178;box-shadow:none}.sm-note{font-size:12px;line-height:1.8;color:var(--muted,#aaa0b8);margin-top:12px}@media(max-width:720px){.sm-grid{grid-template-columns:1fr}.sm-card{padding:16px}.sm-actions button{width:100%}}
</style></head><body><div class="layout"><?php require_once __DIR__.'/views/icons.php';require __DIR__.'/views/sidebar.php';?>
<main class="main"><header class="topbar"><div><h1>الصيانة والتحديث</h1><p>تحكم في حالة التطبيق على أجهزة العملاء.</p></div></header><div class="sm-wrap">
<?php if(isset($_GET['stopped'])&&!$statusError&&!$active&&!$scheduled):?><div class="notice success" role="status">تم إيقاف الصيانة والتحديث وإلغاء الجدولة. التشغيل الطبيعي متاح.</div><?php elseif(isset($_GET['saved'])):?><div class="notice success" role="status">تم تحديث حالة التطبيق.</div><?php endif;?>
<?php if($error!==''):?><div class="notice error" role="alert"><?=sm_h($error)?></div><?php endif;?>
<div class="sm-grid"><section class="settings-card sm-card"><h2>الحالة الحالية</h2>
<div class="sm-current"><span class="sm-dot<?=$statusError?' unknown':($active?' active':'')?>"></span><?=sm_h($modeLabel)?></div>
<?php if($statusError):?><p class="sm-note">تعذر قراءة الحالة الحالية. يمكنك محاولة إيقاف الوضع وإعادة ضبطه من الزر أدناه.</p><?php elseif($active):?><div class="sm-time" id="sm-countdown" data-remaining="<?=max(0,$status['ends_at']-$status['server_time'])?>">--:--:--</div>
<p class="sm-message"><?=sm_h($status['message'])?></p>
<p class="sm-note">ينتهي الوضع تلقائيًا عند انتهاء الوقت، ويمكن العودة للتشغيل الطبيعي الآن.</p>

<?php elseif($scheduled):?><p class="sm-note">موعد البدء: <?=sm_h((new DateTimeImmutable('@'.$scheduled['starts_at']))->setTimezone(new DateTimeZone('Africa/Cairo'))->format('Y-m-d H:i'))?> بتوقيت القاهرة</p>
<?php else:?><p class="sm-note">التطبيق متاح للعملاء بشكل طبيعي.</p><?php endif;?>
<form method="post" id="stop-service"><input type="hidden" name="csrf" value="<?=sm_h(AdminAuth::csrf())?>"><input type="hidden" name="action" value="stop"><div class="sm-actions"><button class="sm-stop" type="submit">إيقاف الصيانة والتحديث الآن</button></div></form>
<p class="sm-note">يلغي هذا الزر الوضع الحالي وأي موعد مجدول، دون انتظار العداد. تتلقى الأجهزة المتصلة التغيير عند التحقق الدوري من اللوحة.</p>
</section>
<section class="settings-card sm-card"><h2><?=$active?'تعديل الوضع والمدة':'تفعيل وضع جديد'?></h2>
<form method="post"><input type="hidden" name="csrf" value="<?=sm_h(AdminAuth::csrf())?>"><input type="hidden" name="action" value="activate">
<div class="sm-modes"><label class="sm-choice"><input type="radio" name="mode" value="maintenance" <?=$status['mode']!=='update'?'checked':''?>>الصيانة</label><label class="sm-choice"><input type="radio" name="mode" value="update" <?=$status['mode']==='update'?'checked':''?>>التحديث</label></div>
<div class="sm-field"><label for="sm-msg">الرسالة للعملاء (اختياري)</label><textarea id="sm-msg" name="message" maxlength="240" placeholder="نعمل على تحسين تجربتكم، سنعود قريباً"><?=sm_h($status['message'])?></textarea></div>
<div class="sm-field"><label for="sm-start">بدء الصيانة (بتوقيت القاهرة، اتركه فارغاً للبدء الآن)</label><input id="sm-start" type="datetime-local" name="start"></div><div class="sm-field"><label for="sm-end">موعد الانتهاء (اختياري، بدلاً من المدة)</label><input id="sm-end" type="datetime-local" name="end"></div><div class="sm-duo"><div class="sm-field"><label for="sm-hours">ساعات</label><input type="number" id="sm-hours" name="hours" min="0" max="168" value="0" required></div><div class="sm-field"><label for="sm-minutes">دقائق</label><input type="number" id="sm-minutes" name="minutes" min="0" max="59" value="15" required></div></div>
<p class="sm-note">المدة تُحسب من موعد البدء المحدد، أو من لحظة الحفظ. الحد الأقصى 7 أيام. هذا الوضع مؤقت ولا يحذف المحتوى أو الاشتراكات.</p>
<div class="sm-actions"><button type="submit"><?=$active?'حفظ الوضع والمدة الجديدة':'تفعيل الوضع'?></button></div>
</form></section></div></div></main></div>
<script>
(function(){const el=document.getElementById('sm-countdown');if(!el)return;const end=performance.now()+Number(el.dataset.remaining)*1000;let refreshed=false;function tick(){const s=Math.max(0,Math.ceil((end-performance.now())/1000));el.textContent=[Math.floor(s/3600),Math.floor(s/60)%60,s%60].map(n=>String(n).padStart(2,'0')).join(':');if(s===0&&!refreshed){refreshed=true;location.reload();}}tick();setInterval(tick,1000);})();
</script></body></html>
