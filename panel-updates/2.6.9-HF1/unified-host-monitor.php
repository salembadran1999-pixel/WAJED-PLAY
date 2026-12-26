<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';
require_once __DIR__.'/services/HostDiagnostics.php';
require_once __DIR__.'/services/UnifiedHostEngine.php';
AdminAuth::requireLogin();
header('Cache-Control: no-store, private');
$db=AdminAuth::database();
function uh($v):string{return htmlspecialchars((string)$v,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
function udate($t):string{return $t?(new DateTimeImmutable('@'.(int)$t))->setTimezone(new DateTimeZone('Africa/Cairo'))->format('Y/m/d H:i:s'):'—';}
function ucount(PDO $db,string $sql):?int{try{return (int)$db->query($sql)->fetchColumn();}catch(PDOException $e){return null;}}
$labels=['guard'=>'حماية SHADOW','health'=>'تجميع صحة الشبكات','incidents'=>'معالجة الحوادث','failover'=>'التحويل الموثّق','diagnostics'=>'DNS / HTTP / Xtream','finished'=>'انتهت الدورة'];
$stateLabels=['ok'=>'ناجح','partial'=>'نجاح جزئي','error'=>'خطأ','running'=>'قيد التنفيذ','skipped'=>'تم التخطي','interrupted'=>'تشغيل سابق منقطع','checking'=>'جارٍ التحقق','blocked'=>'مرفوض'];
$runs=UnifiedHostEngine::recent($db);$latest=$runs[0]??null;
$events=UnifiedHostEngine::events($db);
$guard=UnifiedHostEngine::readGuard(__DIR__.'/database');
$heartbeat=HostDiagnostics::heartbeat($db);
$active=ucount($db,"SELECT COUNT(*) FROM hosts WHERE status='active'");
$incidents=ucount($db,"SELECT COUNT(*) FROM host_incidents WHERE status='open'");
$pending=ucount($db,"SELECT COUNT(*) FROM host_routing_pending WHERE status='open'");
$total=ucount($db,'SELECT COUNT(*) FROM hosts')??0;
$page=max(1,min(max(1,(int)ceil($total/24)),(int)($_GET['page']??1)));
$q=$db->prepare('SELECT id,name,base_url,status,priority FROM hosts ORDER BY priority,id LIMIT 24 OFFSET ?');
$q->bindValue(1,($page-1)*24,PDO::PARAM_INT);$q->execute();$hosts=$q->fetchAll(PDO::FETCH_ASSOC);
$age=$latest?max(0,time()-(int)($latest['completed_at']??$latest['started_at'])):null;
$workerLabel=!$latest?'لم يسجل أي دورة بعد':($latest['state']==='running'?($age>600?'دورة متأخرة':'دورة قيد التنفيذ'):($age>180?'نبض متأخر':'نبض حديث'));
if(($guard['state']??null)==='blocked')$workerLabel='حماية SHADOW رفضت آخر محاولة';
?><!doctype html><html dir="rtl" lang="ar"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta http-equiv="refresh" content="60"><title>WAJED | محرك الهوستات الموحد</title><link rel="stylesheet" href="assets/style.css"><style>
.uh-wrap{max-width:1450px;margin:auto}.uh-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,210px),1fr));gap:12px}.uh-kpi,.uh-panel{padding:18px;border:1px solid #62547766;border-radius:16px;background:rgba(38,28,51,.7);min-width:0}.uh-kpi strong{display:block;font-size:25px;margin-top:8px}.uh-kpi small,.uh-muted{color:#c3b9ce}.uh-panel{margin:16px 0}.uh-title{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}.uh-title h2{margin:0}.uh-table{overflow:auto}.uh-table table{min-width:680px;width:100%;border-collapse:collapse}.uh-table th,.uh-table td{padding:10px;border-bottom:1px solid #62547755;text-align:right}.uh-hosts{grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr))}.uh-hosts h3{margin:0 0 6px}.uh-hosts small{overflow-wrap:anywhere;display:block}.uh-badge{display:inline-block;padding:3px 8px;border-radius:8px;border:1px solid #62547766;font-size:13px}.uh-ok{color:#51dfae}.uh-error,.uh-blocked{color:#ff8585}.uh-running,.uh-partial,.uh-checking{color:#f7ce73}.uh-nav{display:flex;flex-wrap:wrap;gap:10px;margin:12px 0}.uh-stage{font-size:14px}.uh-panel h2{font-size:19px}.uh-pager{display:flex;justify-content:center;gap:12px}
</style></head><body><div class="layout"><?php require_once __DIR__.'/views/icons.php';require __DIR__.'/views/sidebar.php';?><main class="main"><div class="uh-wrap"><header class="topbar"><div><h1>محرك الهوستات الموحد</h1><p>WAJED PANEL 2.6.9-HF1 · <?=uh($workerLabel)?> · تحديث تلقائي كل دقيقة</p></div><div class="uh-nav"><a class="secondary-btn" href="hosts.php">إدارة الهوستات</a><a class="secondary-btn" href="server-compatibility.php">التوافق والاختبارات</a><a class="secondary-btn" href="host-monitor.php">تفاصيل الشبكات والتحويل</a></div></header>
<div class="uh-grid">
<div class="uh-kpi"><small>الهوستات النشطة</small><strong><?=uh($active??'—')?> / <?=uh($total)?></strong></div>
<div class="uh-kpi"><small>الحوادث المفتوحة</small><strong><?=uh($incidents??'—')?></strong></div>
<div class="uh-kpi"><small>بانتظار بديل موثّق</small><strong><?=uh($pending??'—')?></strong></div>
<div class="uh-kpi"><small>آخر دورة</small><strong class="uh-<?=uh($latest['state']??'')?>"><?=uh($stateLabels[$latest['state']??'']??'—')?></strong><small><?=uh(udate($latest['completed_at']??$latest['started_at']??null))?> القاهرة</small></div>
<div class="uh-kpi"><small>حماية SHADOW · آخر محاولة</small><strong class="uh-<?=uh($guard['state']??'')?>"><?=uh($stateLabels[$guard['state']??'']??'غير مسجلة')?></strong><small><?=uh(udate($guard['checked_at']??null))?></small></div>
</div>
<section class="uh-panel"><div class="uh-title"><h2>المراحل الحالية</h2><span class="uh-muted"><?=uh($labels[$latest['current_stage']??'']??'لم تبدأ')?></span></div>
<p class="uh-muted">التحويل يعتمد على أدلة تقارير المشاهدة المعتمدة من العملاء. DNS وHTTP وفحص الحساب التجريبي بيانات تشخيص مستقلة؛ لا تمنح صلاحيات ولا تغيّر التوجيه.</p>
<div class="uh-grid"><?php foreach($labels as $key=>$label):if($key==='finished')continue;$event=null;foreach($events as $e)if((int)$e['run_id']===(int)($latest['id']??0)&&$e['stage']===$key){$event=$e;break;}?><div class="uh-kpi uh-stage"><small><?=uh($label)?></small><span class="uh-badge uh-<?=uh($event['state']??'')?>"><?=uh($stateLabels[$event['state']??'']??'بانتظار')?></span><small><?=uh(udate($event['completed_at']??$event['started_at']??null))?></small></div><?php endforeach;?></div>
<p>فحص VPS في آخر دورة: <?=uh($latest['diagnostics_count']??'—')?> · أجهزة تمت مراجعتها: <?=uh($latest['routing_checked']??'—')?> · تحويلات: <?=uh($latest['routing_moved']??'—')?> · بانتظار بديل: <?=uh($latest['routing_waiting']??'—')?> · نبض التشخيص: <?=uh(udate($heartbeat['checked_at']??null))?></p>
</section>
<section class="uh-panel"><div class="uh-title"><h2>سجل العمليات</h2><small>آخر 60 مرحلة · وقت القاهرة</small></div><div class="uh-table"><table><thead><tr><th>الدورة</th><th>المرحلة</th><th>الحالة</th><th>الوقت</th><th>النتيجة</th></tr></thead><tbody>
<?php foreach($events as $e):$detail=json_decode($e['detail'],true);$msg='—';if(is_array($detail)&&isset($detail['reason'])){$msg='السبب: '.(string)$detail['reason'].' · '.(string)($detail['object']??'').' · '.(string)($detail['file']??'').':'.(int)($detail['line']??0);if(isset($detail['sqlite_code']))$msg.=' · SQLite '.(int)$detail['sqlite_code'];}elseif(is_array($detail)){$msg=$e['stage']==='diagnostics'?'تم فحص '.(int)($detail['processed']??0):'فحص '.(int)($detail['checked']??0).' · تحويل '.(int)($detail['moved']??0).' · انتظار '.(int)($detail['waiting']??0).' · أخطاء '.(int)($detail['errors']??0);}elseif($e['detail']==='sqlite_busy')$msg='قاعدة البيانات مشغولة';elseif($e['detail']==='dependency_failed')$msg='مرحلة سابقة لم تنجح';elseif($e['detail']==='stage_failed')$msg='تعذر تنفيذ المرحلة';?><tr><td>#<?=(int)$e['run_id']?></td><td><?=uh($labels[$e['stage']]??$e['stage'])?></td><td class="uh-<?=uh($e['state'])?>"><?=uh($stateLabels[$e['state']]??$e['state'])?></td><td><?=uh(udate($e['completed_at']??$e['started_at']))?></td><td><?=uh($msg)?></td></tr><?php endforeach;?>
<?php if(!$events):?><tr><td colspan="5">لا يوجد سجل بعد. شغّل مهمة WAJED Unified Host Engine.</td></tr><?php endif;?></tbody></table></div></section>
<section class="uh-panel"><div class="uh-title"><h2>حالة كل هوست</h2><small>صفحة <?=uh($page)?> من <?=max(1,(int)ceil($total/24))?></small></div><div class="uh-grid uh-hosts"><?php foreach($hosts as $h):?><article class="uh-kpi"><h3><?=uh($h['name'])?></h3><small dir="ltr"><?=uh($h['base_url'])?></small><span class="uh-badge uh-<?=$h['status']==='active'?'ok':'error'?>"><?=$h['status']==='active'?'نشط':'غير نشط'?></span><?php $diagHost=$h;require __DIR__.'/views/host-diagnostic-card.php';?><a href="server-compatibility.php#host-<?=(int)$h['id']?>">إعدادات واختبار الهوست</a></article><?php endforeach;?></div>
<div class="uh-pager"><?php if($page>1):?><a href="?page=<?=$page-1?>">السابقة</a><?php endif;?><?php if($page*24<$total):?><a href="?page=<?=$page+1?>">التالية</a><?php endif;?></div></section>
</div></main></div></body></html>
