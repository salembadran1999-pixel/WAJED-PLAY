<?php
declare(strict_types=1);
// shared view, included only by authenticated admin pages
if (!isset($db,$diagHost)) return;
$dhId=(int)$diagHost['id'];$dhUrl=(string)$diagHost['base_url'];
$dhLast=HostDiagnostics::last($db,$dhId,$dhUrl);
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
    <small><?=$dhEsc($dhDate($dhLast['checked_at']))?> · نتيجة لحظة الاختبار وليست مراقبة مباشرة</small>
    <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(125px,1fr));gap:8px;margin:10px 0">
    <?php foreach(['dns'=>'DNS','http'=>'HTTP','api'=>'Xtream API'] as $dhKey=>$dhTitle):$dhItem=$dhReport[$dhKey]??null;?>
      <div style="padding:8px;border:1px solid #62547755;border-radius:8px">
        <small><?=$dhEsc($dhTitle)?></small>
        <div><?=$dhEsc(HostDiagnostics::label($dhItem,$dhKey==='api'))?></div>
        <?php if($dhItem):?><small dir="ltr"><?=(int)($dhItem['ms']??0)?> ms</small><?php endif;?>
        <?php if($dhKey==='dns'&&!empty($dhItem['ip'])):?><small><bdi><?=$dhEsc($dhItem['ip'])?></bdi></small><?php endif;?>
        <?php if($dhKey==='api'&&!empty($dhReport['route'])):?><small><bdi><?=$dhEsc($dhReport['route'])?></bdi></small><?php endif;?>
      </div>
    <?php endforeach;?>
    </div>
  <?php endif;?>
  <small>الفحص لا يرسل بيانات اشتراك ولا يثبت صلاحية الحساب. لا يغير وضع الاتصال أو أولوية الباقات.</small>
</div>
