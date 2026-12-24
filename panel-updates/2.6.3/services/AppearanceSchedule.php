<?php
declare(strict_types=1);
require_once __DIR__.'/ExperienceSettings.php';

final class AppearanceSchedule {
    const KEY='wajed_appearance_schedule_v1';
    static function read(PDO $db):array {
        $q=$db->prepare('SELECT setting_value FROM panel_settings WHERE setting_key=?');
        $q->execute([self::KEY]);
        $v=json_decode((string)$q->fetchColumn(),true);
        return is_array($v)?$v:[];
    }
    static function effective(PDO $db,?int $now=null):array {
        $base=ExperienceSettings::read($db);$v=self::read($db);$now??=time();
        if(empty($v['enabled'])||$now<(int)($v['start']??0)||$now>=(int)($v['end']??0))return $base;
        $theme=ExperienceSettings::clean(is_array($v['theme']??null)?$v['theme']:[]);
        foreach(['accent','surface','background'] as $k)if($theme[$k]!=='')$base[$k]=$theme[$k];
        foreach($theme['icons'] as $k=>$url)if($url!=='')$base['icons'][$k]=$url;
        return $base;
    }
    static function date(string $s):int {
        $d=DateTimeImmutable::createFromFormat('!Y-m-d\TH:i',$s,new DateTimeZone('Africa/Cairo'));
        if(!$d||$d->format('Y-m-d\TH:i')!==$s)throw new InvalidArgumentException('Invalid date');
        return $d->getTimestamp();
    }
    static function save(PDO $db,array $v):void {
        if(empty($v['enabled'])){$data=['enabled'=>false];}
        else {
            $start=self::date((string)($v['start']??''));$end=self::date((string)($v['end']??''));
            if($end<=$start||$end-$start>366*86400)throw new InvalidArgumentException('Invalid interval');
            $data=['enabled'=>true,'start'=>$start,'end'=>$end,'theme'=>ExperienceSettings::clean($v)];
        }
        $q=$db->prepare('INSERT INTO panel_settings(setting_key,setting_value) VALUES(?,?) ON CONFLICT(setting_key) DO UPDATE SET setting_value=excluded.setting_value,updated_at=CURRENT_TIMESTAMP');
        $q->execute([self::KEY,json_encode($data,JSON_THROW_ON_ERROR)]);
    }
}
