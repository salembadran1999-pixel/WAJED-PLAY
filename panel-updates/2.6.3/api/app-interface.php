<?php
declare(strict_types=1);
require_once __DIR__.'/../services/FeatureControls.php';
require_once __DIR__.'/../services/PanelServiceStatus.php';
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
header('Pragma: no-cache');
header('Expires: 0');
header('X-Content-Type-Options: nosniff');
if (($_SERVER['REQUEST_METHOD']??'')!=='GET') {
    http_response_code(405);
    header('Allow: GET');
    echo '{"ok":false}';
    exit;
}
// Public display settings only; no account data or credentials.
try {
    $db=FeatureControls::db();
    $status=PanelServiceStatus::read($db);
    $v=FeatureControls::values($db);
    // Optional appearance configuration must never block the service-status response.
    $experience=[];
    try {
        $experiencePath=__DIR__.'/../services/ExperienceSettings.php';
        if(is_file($experiencePath)){
            require_once $experiencePath;
            $experience=ExperienceSettings::read($db);
            try {
                $schedulePath=__DIR__.'/../services/AppearanceSchedule.php';
                if(is_file($schedulePath)){
                    require_once $schedulePath;
                    $experience=AppearanceSchedule::effective($db);
                }
            } catch(Throwable $e) {
                error_log('WAJED optional appearance schedule: '.get_class($e));
            }
        }
    } catch(Throwable $e) {
        error_log('WAJED optional appearance settings: '.get_class($e));
    }
    echo json_encode(['ok'=>true,'icons'=>$v['icons'],
        'customer_requests'=>$v['features']['WAJED_ENABLE_CUSTOMER_REQUESTS'],
        'managed_playlists'=>$v['features']['WAJED_ENABLE_PLAYLIST_DELIVERY'] && $v['features']['WAJED_ENABLE_PLAYLIST_STATUS'],
        'smart_routing'=>$v['features']['WAJED_ENABLE_SMART_ROUTING'] && $v['features']['WAJED_ENABLE_CONNECTION_REPORTS'],
        'service_status'=>$status,'experience'=>(object)array_intersect_key($experience,array_flip(['order','accent','surface','background','icons']))],JSON_UNESCAPED_UNICODE|JSON_THROW_ON_ERROR);
} catch(Throwable $e) {
    error_log('WAJED app interface status: '.get_class($e));
    http_response_code(503);
    echo '{"ok":false}';
}
