<?php
declare(strict_types=1);
// shared view, included only by authenticated admin pages
// Load this dependency here because the shared card is also included by unified-host-monitor.php.
foreach (['ConnectionReportService','PlaybackResponseDiagnostics'] as $diagService) {
    $diagPath=dirname(__DIR__).'/services/'.$diagService.'.php';
    if (is_file($diagPath)) { try { require_once $diagPath; } catch (Throwable $e) { /* optional diagnostics */ } }
}
if (!isset($db,$diagHost)) return;
$dhId=(int)$diagHost['id'];$dhUrl=(string)$diagHost['base_url'];
$dhLast=HostDiagnostics::last($db,$dhId,$dhUrl);$dhReport=[];
$dhDevice=VerificationReports::last($db,$dhId,$dhUrl);
$dhTest=HostDiagnostics::lastAccount($db,$dhId,$dhUrl);
$dhSuccess=HostDiagnostics::lastSuccess($db,$dhId,$dhUrl);
$dhActivation=StreamCompatibility::lastCheck($db,$dhId);
$dhEsc=static fn($v)=>htmlspecialchars((string)$v,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');
$dhDate=static fn(int $t)=>(new DateTimeImmutable('@'.$t))->setTimezone(new DateTimeZone('Africa/Cairo'))->format('Y/m/d H:i:s');
[$dhMessage,$dhState]=HostManagement::activationLabel($dhActivation['result']??null);
$dhColor=match($dhState){'ok'=>'#36D399','pending'=>'#f7c55a','error'=>'#FF8585',default=>'#a3aec5'};
?>
<div style="padding:14px;border:1px solid #62547766;border-radius:12px;margin:12px 0;overflow-wrap:anywhere">
  <strong>آخر محاولة تفعيل</strong>
  <div style="color:<?=$dhColor?>;margin:6px 0"><?=$dhEsc($dhMessage)?></div>
  <?php if($dhActivation):?><small><bdi><?=$dhEsc($dhActivation['result'])?></bdi> · <?=$dhEsc($dhDate((int)$dhActivation['checked_at']))?></small><?php endif;?>
  <div style="border-top:1px solid #62547766;margin:12px 0"></div>
  <strong>اختبار الاتصال من اللوحة</strong>
  <?php if(!$dhLast):?><p>لا يوجد اختبار لهذا الرابط بعد.</p>
  <?php else:$dhReport=$dhLast['report'];?>
    <small><?=$dhEsc($dhDate($dhLast['checked_at']))?> · <?=($dhReport["source"]??"manual")==="worker"?"فحص دوري":"فحص يدوي"?></small>
    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(125px,1fr));gap:8px;margin:10px 0">
    <?php foreach(['dns'=>'DNS','http'=>'HTTP','api'=>'Xtream API'] as $dhKey=>$dhTitle):$dhItem=$dhReport[$dhKey]??null;?>
      <div style="padding:8px;border:1px solid #62547755;border-radius:8px">
        <small><?=$dhEsc($dhTitle)?></small>
        <div><?=$dhEsc(HostDiagnostics::label($dhItem,$dhKey==='api'))?></div>
        <?php if($dhItem):?><small dir="ltr"><?=(int)($dhItem['ms']??0)?> ms</small><?php endif;?>
        <?php if($dhKey==='dns'&&!empty($dhItem['attempts'])):?><small>محاولات DNS: <?=count($dhItem['attempts'])?><?php if(count($dhItem['attempts'])>1&&($dhItem['state']??'')==='ok'):?> · نجحت إعادة المحاولة<?php endif;?></small><?php endif;?>
        <?php if($dhKey==='dns'&&!empty($dhItem['ip'])):?><small><bdi><?=$dhEsc($dhItem['ip'])?></bdi></small><?php endif;?>
        <?php if($dhKey==='api'&&!empty($dhReport['route'])):?><small><bdi><?=$dhEsc($dhReport['route'])?></bdi></small><?php endif;?>
      </div>
    <?php endforeach;?>
    </div>
  <?php endif;?>
  <?php if(!empty($dhReport['dns_comparison'])):?><div><strong>مقارنة DNS (تشخيص فقط)</strong><?php foreach($dhReport['dns_comparison'] as $name=>$r):?><small><?= $dhEsc($name)?> · <?= $dhEsc(['resolved'=>'حل الدومين','nxdomain'=>'الدومين غير موجود','no_public_a'=>'لا يوجد عنوان A عام','unavailable'=>'تعذر الفحص'][$r['state']]??'غير معروف')?> · <?=(int)$r['ms']?> ms</small><?php endforeach;?></div><?php endif;?>
  <?php if($dhSuccess):?><small>آخر HTTP ناجح: <?=$dhEsc($dhDate($dhSuccess))?></small><?php endif;?>
  <div style="border-top:1px solid #62547766;margin:12px 0"></div>
  <strong>استجابة البث حسب نوع المحتوى · آخر 30 يومًا</strong>
  <?php $dhPlayback=[]; if(is_callable(['ConnectionReportService','playbackSummary'])) { try {$dhPlayback=ConnectionReportService::playbackSummary($db,$dhId);}catch(Throwable $e){} } ?>
  <?php if(!$dhPlayback):?><p>لا توجد تقارير تشغيل مصنفة بعد.</p><?php else:?>
    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(125px,1fr));gap:8px;margin:10px 0">
    <?php foreach(['live'=>'القنوات','movie'=>'الأفلام','series'=>'المسلسلات'] as $kind=>$title):$rows=array_values(array_filter($dhPlayback,static fn($r)=>$r['media_kind']===$kind));$ok=array_sum(array_map(static fn($r)=>(int)$r['total'],array_filter($rows,static fn($r)=>$r['result']==='success')));$fail=array_sum(array_map(static fn($r)=>(int)$r['total'],array_filter($rows,static fn($r)=>$r['result']==='failure')));?>
      <div style="padding:8px;border:1px solid #62547755;border-radius:8px">
        <strong><?=$dhEsc($title)?></strong>
        <small>نجاح: <?=$ok?> · تعثر: <?=$fail?></small>
        <?php foreach($rows as $row):if($row['result']==='failure'&&$row['error_type']):?><small><bdi><?=$dhEsc($row['error_type'])?></bdi> · <?=(int)$row['total']?> مرة</small><?php endif;endforeach;?>
        <?php if($rows):?><small>آخر تقرير: <?=$dhEsc((string)$rows[0]['latest'])?> UTC</small><?php endif;?>
      </div>
    <?php endforeach;?>
    </div>
  <?php endif;?>
  <div style="border-top:1px solid #62547766;margin:12px 0"></div>
  <strong>نتيجة من جهاز العميل</strong>
  <?php if($dhDevice):?><p style="color:<?=$dhDevice['auth']==='ok'?'#36D399':'#f7c55a'?>"><?=$dhEsc(['ok'=>'الجهاز أبلغ بنجاح تحقق Xtream الصريح','failed'=>'الجهاز أبلغ بفشل التحقق','not_confirmed'=>'لم يؤكد الجهاز تحققاً صريحاً'][$dhDevice['auth']]??'غير معروف')?></p><small><?=$dhEsc($dhDate((int)$dhDevice['checked_at']))?> · المحتوى: <?=$dhEsc(['loaded'=>'تم التحميل','cache'=>'من الكاش','partial'=>'تحميل جزئي','failed'=>'تعذر التحميل','not_checked'=>'لم يُختبر'][$dhDevice['catalogue']]??'غير معروف')?> · <?=$dhEsc($dhDevice['reason'])?></small><?php if($dhDevice['last_ok_at']):?><small>آخر تحقق ناجح مُبلغ عنه: <?=$dhEsc($dhDate((int)$dhDevice['last_ok_at']))?></small><?php endif;?><?php else:?><p>لم يصل تقرير من تطبيق محدث بعد.</p><?php endif;?>
  <small>مرتبط بإيصال محاولة التفعيل؛ لا يمثل إثباتاً مستقلاً من المزود ولا يغير صلاحيات الاشتراك.</small>
  <div style="border-top:1px solid #62547766;margin:12px 0"></div>
  <strong>الحساب التجريبي من اللوحة</strong>
  <?php if($dhTest):$tr=$dhTest['report'];?><p><?=$dhEsc(!empty($tr['account_ok'])?'نجح تحقق الحساب التجريبي':(($tr['http']??0)>=200&&($tr['http']??0)<300?'رد السيرفر دون تأكيد صلاحية الحساب':HostDiagnostics::label($tr)))?></p><small><?=$dhEsc($dhDate($dhTest['checked_at']))?> · <?=$dhEsc($tr['route']??'')?> · <?=(int)($tr['ms']??0)?> ms</small><?php else:?><p>لم يُختبر حساب تجريبي.</p><?php endif;?>
  <small>الفحص العام لا يرسل بيانات اشتراك ولا يثبت صلاحية الحساب. لا يغير وضع الاتصال أو أولوية الباقات.</small>

  <div style="border-top:1px solid #62547766;margin:12px 0"></div>
  <strong>اختبار استجابة البث الفعلية (HF2)</strong>
  <?php $dhMedia=null; if(is_callable(['PlaybackResponseDiagnostics','last'])) {try {$dhMedia=PlaybackResponseDiagnostics::last($db,$dhId);}catch(Throwable $e){} } ?>
  <?php if($dhMedia):$mr=$dhMedia['report'];$labels=['hls_playlist'=>'قائمة HLS سليمة','mpeg_ts'=>'استجابة MPEG-TS','media_response'=>'استجابة غير مؤكدة','response_unverified'=>'HTTP ناجح لكن نوع البث غير مؤكد','redirect_unverified'=>'تحويل بث يحتاج اختبار الجهاز','auth_required'=>'الحساب يتطلب تحققًا','provider_forbidden'=>'المزود رفض الطلب (403)','stream_not_found'=>'معرّف المحتوى غير موجود (404)']; ?>
    <p><?=$dhEsc($labels[$mr['classification']??'']??('HTTP '.(int)($mr['http']??0).' · '.($mr['state']??'unknown')))?></p>
    <small><?=$dhEsc(['live'=>'قناة','movie'=>'فيلم','series'=>'مسلسل'][$dhMedia['media_kind']]??'محتوى')?> · <?=(int)($mr['http']??0)?> · <?=(int)($mr['ms']??0)?> ms · <?= (int)($mr['bytes']??0)?> بايت · تحويلات: <?=(int)($mr['redirects']??0)?></small>
    <?php if(!empty($mr['redirect_state'])):?><small>اللوحة لم تتبع التحويل خارج النطاق الآمن؛ اختبر التشغيل من الجهاز.</small><?php endif;?>
  <?php else:?><p>لم يتم اختبار عينة بث بعد.</p><?php endif;?>
  <?php if(is_callable(['PlaybackResponseDiagnostics','run'])): ?><form action="playback-probe.php" method="post" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:8px;margin-top:10px">
    <input type="hidden" name="csrf" value="<?=$dhEsc(AdminAuth::csrf())?>">
    <input type="hidden" name="id" value="<?=$dhId?>">
    <input type="hidden" name="action" value="probe_media">
    <input name="test_username" autocomplete="off" placeholder="اسم مستخدم تجريبي" required>
    <input name="test_password" type="password" autocomplete="new-password" placeholder="كلمة مرور تجريبية" required>
    <select name="media_kind"><option value="live">قناة</option><option value="movie">فيلم</option><option value="series">مسلسل</option></select>
    <input name="stream_id" placeholder="معرّف المحتوى" pattern="[A-Za-z0-9_-]{1,128}" required>
    <select name="stream_ext"><option value="ts">TS</option><option value="m3u8">M3U8</option><option value="mp4">MP4</option><option value="mkv">MKV</option><option value="avi">AVI</option><option value="direct">رابط مباشر دون بادئة أو امتداد</option></select>
    <button class="secondary-btn" type="submit">اختبار عينة البث</button>
  </form><?php endif; ?>
  <small>استخدم حسابًا تجريبيًا مصرحًا به ومعرّفًا معروفًا. تُرسل عينة Range محدودة؛ لا تُحفظ بيانات الدخول أو رابط التشغيل أو محتوى العينة.</small>

</div>
