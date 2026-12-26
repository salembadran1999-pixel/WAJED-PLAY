<?php
declare(strict_types=1);

final class FeatureControls {
    public const NAMES = [
        'WAJED_ENABLE_DEVICE_ENROLLMENT' => 'تسجيل الأجهزة',
        'WAJED_ENABLE_DEVICE_METADATA' => 'بيانات الجهاز',
        'WAJED_ENABLE_PLAYLIST_DELIVERY' => 'تسليم قوائم التشغيل',
        'WAJED_ENABLE_PLAYLIST_STATUS' => 'حالة استلام القوائم',
        'WAJED_ENABLE_CONNECTION_REPORTS' => 'تقارير الاتصال',
        'WAJED_ENABLE_SMART_ROUTING' => 'التوجيه الذكي',
        'WAJED_ENABLE_CUSTOMER_REQUESTS' => 'طلبات العملاء',
        'WAJED_ENABLE_APP_UPDATES' => 'تحديثات التطبيق',
    ];
    public const ICONS = ['show_live'=>'البث المباشر','show_movies'=>'الأفلام','show_series'=>'المسلسلات','show_platforms'=>'إظهار أيقونة المنصات','show_requests'=>'طلبات العملاء','show_content_counts'=>'إظهار أعداد القنوات والأفلام والمسلسلات ومحتوى التصنيفات'];
    public static function db(): PDO {
        $path=dirname(__DIR__).'/database/wajed.sqlite';
        if (!is_file($path)) throw new RuntimeException('Database unavailable');
        $db=new PDO('sqlite:'.$path,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
        $db->exec('PRAGMA busy_timeout=1000');
        return $db;
    }
    public static function key(string $name): string {
        return $name==='WAJED_ENABLE_APP_UPDATES' ? 'app_updates_enabled' : 'feature_'.$name;
    }
    public static function defaults(): array {
        $out=[];
        foreach (self::NAMES as $name=>$label) {
            // Native enrollment and reporting were already operational before this screen.
            $env=getenv($name);
            $out[$name]=$env===false ? in_array($name,['WAJED_ENABLE_DEVICE_ENROLLMENT','WAJED_ENABLE_CONNECTION_REPORTS'],true) : $env==='1';
        }
        $out['WAJED_ENABLE_NOTIFICATION_INBOX']=true;
        return $out;
    }
    public static function values(?PDO $db=null): array {
        $flags=self::defaults();
        $icons=array_fill_keys(array_keys(self::ICONS),true);
        $icons['show_content_counts']=false; // Hide content totals unless explicitly enabled by an administrator.
        try {
            $db=$db??self::db();
            $q=$db->prepare('SELECT setting_key,setting_value FROM panel_settings WHERE setting_key LIKE ? OR setting_key=? OR setting_key LIKE ?');
            $q->execute(['feature_%','app_updates_enabled','home_show_%']);
            $saved=$q->fetchAll(PDO::FETCH_KEY_PAIR);
            foreach (self::NAMES as $name=>$label) {
                $v=$saved[self::key($name)]??null;
                if ($v==='1' || $v==='0') $flags[$name]=$v==='1';
            }
            foreach (self::ICONS as $key=>$label) {
                $v=$saved['home_'.$key]??null;
                if ($v==='1' || $v==='0') $icons[$key]=$v==='1';
            }
        } catch (Throwable $e) {
            // Preserve legacy enrollment/reporting defaults; other optional APIs fail closed.
            foreach (self::NAMES as $name=>$label) {
                if (!in_array($name,['WAJED_ENABLE_DEVICE_ENROLLMENT','WAJED_ENABLE_CONNECTION_REPORTS'],true)) $flags[$name]=false;
            }
        }
        return ['features'=>$flags,'icons'=>$icons];
    }
    public static function save(PDO $db,array $flags,array $icons): void {
        $db->beginTransaction();
        try {
            $q=$db->prepare('INSERT INTO panel_settings(setting_key,setting_value) VALUES(?,?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP');
            foreach (self::NAMES as $name=>$label) $q->execute([self::key($name),!empty($flags[$name])?'1':'0']);
            foreach (self::ICONS as $key=>$label) $q->execute(['home_'.$key,!empty($icons[$key])?'1':'0']);
            $db->commit();
        } catch (Throwable $e) { if($db->inTransaction())$db->rollBack(); throw $e; }
    }
}
