<?php
declare(strict_types=1);
// shared view, included only by authenticated admin pages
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
  <strong>نتيجة من جهاز العميل</strong>
  <?php if($dhDevice):?><p style="color:<?=$dhDevice['auth']==='ok'?'#36D399':'#f7c55a'?>"><?=$dhEsc(['ok'=>'الجهاز أبلغ بنجاح تحقق Xtream الصريح','failed'=>'الجهاز أبلغ بفشل التحقق','not_confirmed'=>'لم يؤكد الجهاز تحققاً صريحاً'][$dhDevice['auth']]??'غير معروف')?></p><small><?=$dhEsc($dhDate((int)$dhDevice['checked_at']))?> · المحتوى: <?=$dhEsc(['loaded'=>'تم التحميل','cache'=>'من الكاش','partial'=>'تحميل جزئي','failed'=>'تعذر التحميل','not_checked'=>'لم يُختبر'][$dhDevice['catalogue']]??'غير معروف')?> · <?=$dhEsc($dhDevice['reason'])?></small><?php if($dhDevice['last_ok_at']):?><small>آخر تحقق ناجح مُبلغ عنه: <?=$dhEsc($dhDate((int)$dhDevice['last_ok_at']))?></small><?php endif;?><?php else:?><p>لم يصل تقرير من تطبيق محدث بعد.</p><?php endif;?>
  <small>مرتبط بإيصال محاولة التفعيل؛ لا يمثل إثباتاً مستقلاً من المزود ولا يغير صلاحيات الاشتراك.</small>
  <div style="border-top:1px solid #62547766;margin:12px 0"></div>
  <strong>الحساب التجريبي من اللوحة</strong>
  <?php if($dhTest):$tr=$dhTest['report'];?><p><?=$dhEsc(!empty($tr['account_ok'])?'نجح تحقق الحساب التجريبي':(($tr['http']??0)>=200&&($tr['http']??0)<300?'رد السيرفر دون تأكيد صلاحية الحساب':HostDiagnostics::label($tr)))?></p><small><?=$dhEsc($dhDate($dhTest['checked_at']))?> · <?=$dhEsc($tr['route']??'')?> · <?=(int)($tr['ms']??0)?> ms</small><?php else:?><p>لم يُختبر حساب تجريبي.</p><?php endif;?>
  <small>الفحص العام لا يرسل بيانات اشتراك ولا يثبت صلاحية الحساب. لا يغير وضع الاتصال أو أولوية الباقات.</small>
</div>
