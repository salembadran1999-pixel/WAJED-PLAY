<?php
declare(strict_types=1);
require_once __DIR__.'/services/AdminAuth.php';
AdminAuth::requireLogin();
header('Cache-Control: no-store');
if (($_SERVER['REQUEST_METHOD'] ?? '') !== 'POST') {
    header('Allow: POST'); http_response_code(405); exit;
}
if (!is_string($_POST['csrf'] ?? null) || !AdminAuth::verifyCsrf($_POST['csrf'])) {
    http_response_code(403); exit;
}
$id=filter_var($_POST['id']??null,FILTER_VALIDATE_INT,['options'=>['min_range'=>1]]);
try {
    if (!$id) throw new InvalidArgumentException('رقم الهوست غير صالح.');
    foreach (['test_username','test_password','media_kind','stream_id','stream_ext'] as $field) {
        if (!is_string($_POST[$field]??null)) throw new InvalidArgumentException('راجع بيانات الاختبار.');
    }
    require_once __DIR__.'/services/PlaybackResponseDiagnostics.php';
    PlaybackResponseDiagnostics::run(AdminAuth::database(),$id,$_POST['test_username'],$_POST['test_password'],$_POST['media_kind'],$_POST['stream_id'],$_POST['stream_ext']);
    $_SESSION['hosts_notice']='تم تسجيل نتيجة اختبار البث؛ راجع بطاقة التشخيص.';
} catch (Throwable $e) {
    $_SESSION['hosts_error']='تعذر اختبار عينة البث. راجع الحساب التجريبي والهوست وإعدادات PHP.';
}
header('Location: hosts.php'.($id?'#host-'.$id:''),true,303);
exit;
