<?php
declare(strict_types=1);
require_once __DIR__.'/services/PublicDownloads.php';
header('Cache-Control: no-store');header('X-Content-Type-Options: nosniff');
header("Content-Security-Policy: default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'");
$r=null;$s=['code'=>''];$error=false;
try{$db=PublicDownloads::db();$s=PublicDownloads::settings($db);if($s['enabled'])$r=PublicDownloads::release($db,$s['package']);}catch(Throwable $e){$error=true;error_log('WAJED public page: '.get_class($e));}
if($error)http_response_code(503);
function dl_h($v):string{return htmlspecialchars((string)$v,ENT_QUOTES|ENT_SUBSTITUTE,'UTF-8');}
?><!doctype html>
<html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><meta name="theme-color" content="#170b25"><title>تحميل WAJED PLAY</title>
<style>
*{box-sizing:border-box}html{min-height:100%;background:#10091b;color:#fff;font:16px/1.6 system-ui,-apple-system,Arial,sans-serif}body{margin:0;background:radial-gradient(ellipse at 80% 4%,#532156 0,transparent 52%),radial-gradient(ellipse at 10% 80%,#281444 0,transparent 50%);min-height:100vh}main{max-width:900px;margin:0 auto;padding:30px 18px 40px}.brand{display:flex;justify-content:center;align-items:center;margin-bottom:22px}.brand img{width:145px;height:95px;object-fit:contain}.hero{background:#1d142a;border:1px solid #593969;border-radius:25px;padding:clamp(24px,5vw,48px);text-align:center;box-shadow:0 28px 90px #0005}h1{font-size:clamp(30px,5vw,48px);line-height:1.2;margin:0;color:#fff}h2{font-size:18px;margin:0 0 10px}p{margin:8px 0;color:#c7b7d1}.label{display:inline-flex;border:1px solid #38745d;background:#194531;color:#a6eed1;border-radius:30px;padding:4px 12px;font-size:13px;margin:20px 0 0}.facts{display:flex;align-items:center;justify-content:center;gap:18px;margin:16px 0 20px;color:#e8d4f1;font-size:14px;flex-wrap:wrap}.download{display:block;max-width:470px;margin:0 auto;background:linear-gradient(115deg,#9134ce,#bd3daa);border-radius:14px;color:white;padding:15px 22px;font-size:20px;font-weight:800;text-decoration:none;border:1px solid #d18ad6;box-shadow:0 10px 25px #ac3cca26}.download:focus-visible,.download:hover, a:focus-visible{outline:3px solid #ffde8b;outline-offset:4px}.tiles{display:grid;grid-template-columns:1fr 1fr;gap:16px;margin-top:16px}.tile{padding:24px;border-radius:20px;background:#1c1427;border:1px solid #493250}.tile img{display:block;width:112px;height:112px;border-radius:9px;margin:14px auto}.code{font-size:32px;color:#ffda88;letter-spacing:3px;font-weight:bold;direction:ltr;text-align:center}.tag{font-size:13px;color:#f2cf73}.step{padding-right:22px;margin:8px 0;color:#e2d8e9}.security{margin-top:20px;font-size:13px;color:#a79bb4;text-align:center}.unavailable{margin-top:24px;background:#392638;padding:16px;border-radius:12px}.qr-note{text-align:center;font-size:12px}.sha{overflow-wrap:anywhere;font-size:11px;direction:ltr;color:#afa1ba}@media(max-width:620px){.tiles{grid-template-columns:1fr}.brand{margin-bottom:10px}.hero{padding:24px 15px}.tile{padding:20px}}
</style></head><body><main>
<div class="brand"><img src="assets/images/wajed-logo.png" alt="WAJED PLAY"></div>
<section class="hero"><h1>تحميل WAJED PLAY</h1><p>لأجهزة Android والموبايل والتلفزيون</p>
<?php if($r):?><span class="label">آخر إصدار متاح</span><div class="facts"><span>الإصدار <b dir="ltr"><?=dl_h($r['version_name'])?></b></span><span><?=number_format($r['file_size']/1048576,1)?> MB</span></div>
<a class="download" href="get-apk.php">تحميل التطبيق الآن ↓</a>
<p class="security">ملف APK من المصدر الرسمي للتطبيق. راجع بيانات التثبيت قبل الموافقة.</p>
<details><summary class="tag">بصمة الملف SHA-256</summary><p class="sha"><?=dl_h($r['sha256'])?></p></details>
<?php else:?><div class="unavailable">التحميل غير متاح حالياً. يرجى المحاولة لاحقاً.</div><?php endif;?>
</section>
<div class="tiles">
<section class="tile"><h2>على الموبايل</h2><ol class="step"><li>اضغط تحميل التطبيق.</li><li>افتح ملف APK بعد انتهاء التنزيل.</li><li>وافق على التثبيت إذا طلب Android ذلك.</li></ol><img src="assets/images/wajed-download-qr.png" alt="رمز QR لصفحة التحميل الرسمية"><p class="qr-note">امسح الرمز لفتح صفحة التحميل</p></section>
<section class="tile"><h2>على Android TV</h2><ol class="step"><li>افتح تطبيق Downloader by AFTVnews.</li><li>أدخل الكود أو رابط التحميل.</li><li>نزّل الملف ووافق على التثبيت.</li></ol><?php if($r&&$s['code']!==''):?><p class="code"><?=dl_h($s['code'])?></p><?php else:?><p dir="ltr" style="overflow-wrap:anywhere"><?=dl_h(PublicDownloads::URL)?></p><?php endif;?><p class="tag">متاح لأجهزة Android TV وGoogle TV التي تدعم تثبيت APK.</p></section></div>
<p class="security">التحديثات تحتاج نفس الحزمة والتوقيع. لا تشارك رمز تفعيلك مع الآخرين.</p>
</main></body></html>
