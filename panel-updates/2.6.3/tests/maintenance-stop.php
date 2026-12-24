<?php
declare(strict_types=1);
require_once __DIR__.'/../services/PanelServiceStatus.php';
function check(bool $ok,string $reason):void {if(!$ok)throw new RuntimeException($reason);}
$db=new PDO('sqlite::memory:',null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
$db->exec('CREATE TABLE panel_settings(setting_key TEXT PRIMARY KEY, setting_value TEXT, updated_at TEXT DEFAULT CURRENT_TIMESTAMP)');
$db->exec("INSERT INTO panel_settings(setting_key,setting_value) VALUES('other','keep')");
foreach(['maintenance','update'] as $mode){
    PanelServiceStatus::save($db,$mode,'رسالة',15);
    check(PanelServiceStatus::read($db)['mode']===$mode,'activation');
    PanelServiceStatus::stop($db);
    check(PanelServiceStatus::read($db)['mode']==='normal','stop');
    check(PanelServiceStatus::read($db)['ends_at']===0,'reset timer');
}
$start=time()+3600;
PanelServiceStatus::save($db,'maintenance','future',15,$start);
check(PanelServiceStatus::scheduled($db)!==null,'schedule');
PanelServiceStatus::stop($db);
check(PanelServiceStatus::scheduled($db)===null,'cancel schedule');
check(PanelServiceStatus::read($db,$start+60)['mode']==='normal','cancel remains effective');
$db->exec("UPDATE panel_settings SET setting_value='invalid json' WHERE setting_key='app_service_status_v1'");
PanelServiceStatus::stop($db);
check(PanelServiceStatus::read($db)['mode']==='normal','repair invalid status');
PanelServiceStatus::stop($db);
check(PanelServiceStatus::read($db)['mode']==='normal','idempotent');
check($db->query("SELECT setting_value FROM panel_settings WHERE setting_key='other'")->fetchColumn()==='keep','other settings unchanged');
echo "Maintenance stop tests passed.\n";
