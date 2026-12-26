<?php
declare(strict_types=1);

/** Only these structured facts leave the worker. Never log exception messages, SQL,
 * URLs, upstream responses, credentials, command lines or stack arguments. */
final class UnifiedHostFault extends RuntimeException {
    public function __construct(public readonly string $reason,public readonly string $object='') {parent::__construct($reason);}
}
final class UnifiedHostRuntime {
    private const LIMIT=262144;
    private const STAGES=['startup','locks','guard_status','guard','database','schema','services','write_reservation','bookkeeping','health','incidents','failover','diagnostics','finished'];
    public function __construct(private string $dir,private string $mode,private string $runId){}
    public static function sqliteCode(Throwable $e):?int {
        return $e instanceof PDOException&&isset($e->errorInfo[1])&&is_numeric($e->errorInfo[1])?(int)$e->errorInfo[1]:null;
    }
    public static function isBusy(Throwable $e):bool {
        $n=self::sqliteCode($e);
        return $e instanceof PDOException&&($n!==null?in_array($n&255,[5,6],true):preg_match('/database (?:is )?(?:locked|busy)/i',$e->getMessage())===1);
    }
    public static function failure(Throwable $e):array {
        $native=self::sqliteCode($e);$reason='php_exception';$object='';
        if($e instanceof UnifiedHostFault){$reason=$e->reason;$object=$e->object;}
        elseif($e instanceof HostProbeBusy){$reason='lock_busy';$object=$e->slot;}
        elseif($e instanceof HostProbeOpenFailure){$reason='lock_open_failed';$object=$e->slot;}
        elseif($e instanceof HostProbeLockFailure){$reason='lock_acquire_failed';$object=$e->slot;}
        elseif($e instanceof PDOException){
            $reason=self::isBusy($e)?'sqlite_busy':match(($native??0)&255){3,8,14,23=>'sqlite_access',10=>'sqlite_io',11,26=>'sqlite_corrupt_or_not_database',13=>'sqlite_full',19=>'sqlite_constraint',1=>'sqlite_schema_or_sql',default=>'sqlite_error'};
            // Recognize exact safe identifiers from the static schema contract, not arbitrary error text.
            if(preg_match('/(?:no such table:|no such column:|has no column named)\s+([a-zA-Z_][a-zA-Z0-9_.]*)/i',$e->getMessage(),$m)){
                $candidate=$m[1];$known=self::knownIdentifier($candidate);
                if($known!==null)$object=$known;
                $reason=str_contains(strtolower($m[0]),'table:')?'sqlite_missing_table':'sqlite_missing_column';
            }
        }elseif($e instanceof TypeError){$reason='php_type_error';}
        elseif($e instanceof Error){$reason='php_runtime_error';}
        $file=basename(str_replace('\\','/',$e->getFile()));
        if(!in_array($file,['UnifiedHostRuntime.php','UnifiedHostEngine.php','HostProbeLock.php','HostDiagnostics.php','unified-host-engine.php','HostHealthService.php','HostIncidentService.php','HostBulkFailoverService.php','HostSelectionService.php','HostRoutingSettings.php','StreamCompatibility.php','HostManagement.php','VerificationReports.php','FeatureControls.php'],true))$file='other_php';
        $out=['reason'=>$reason,'file'=>$file,'line'=>$e->getLine()];
        if($native!==null)$out['sqlite_code']=$native;
        // object is only emitted when derived from our own fixed schema/lock names.
        if($object!==''&&(self::knownIdentifier($object)!==null||in_array($object,['host-monitor.lock','wajed-smart-host-monitor.lock','wajed-unified-host-engine.lock','host-probe','guard.php','pdo_sqlite','curl','proc_open','features.php','database','log'],true)))$out['object']=$object;
        return $out;
    }
    /** Allow only exact predefined schema identifiers. */
    private static function knownIdentifier(string $s):?string {
        foreach(self::schema() as $table=>$columns){
            if($s===$table||in_array($s,$columns,true))return $s;
            foreach($columns as $c)if($s===$table.'.'.$c)return $s;
        }
        // Qualified SQL aliases are stripped only when the column is an approved static name.
        if(str_contains($s,'.')){$last=substr($s,strrpos($s,'.')+1);foreach(self::schema() as $columns)if(in_array($last,$columns,true))return $last;}
        return null;
    }
    public static function schema():array {
        return [
            'hosts'=>['id','name','base_url','status','priority'],
            'packages'=>['id','status'],
            'package_hosts'=>['package_id','host_id','is_enabled','priority'],
            'device_sessions'=>['installation_id','package_id','host_id','status','last_seen_at','country_code','isp_asn','isp_name'],
            'host_connection_reports'=>['id','host_id','installation_id','country_code','isp_asn','isp_name','result','check_type','error_type','latency_ms','created_at'],
            'host_country_health'=>['host_id','country_code','status','total_reports','successful_reports','failed_reports','affected_devices','reporting_devices','reporting_customers','successful_customers','affected_customers','failed_asns','successful_asns','average_latency_ms','last_success_at','last_failure_at','last_checked_at'],
            'host_isp_health'=>['host_id','country_code','isp_asn','isp_name','status','total_reports','successful_reports','failed_reports','affected_devices','reporting_devices','reporting_customers','successful_customers','affected_customers','failed_asns','successful_asns','average_latency_ms','last_success_at','last_failure_at','last_checked_at'],
            'host_incidents'=>['id','host_id','scope','country_code','isp_asn','isp_name','status','affected_devices','affected_customers','failure_rate','error_type','started_at','resolved_at'],
            'host_failover_events'=>['installation_id','package_id','from_host_id','to_host_id','country_code','isp_asn','isp_name','reason','result','created_at'],
            'wajed_unified_runs'=>['id','started_at','completed_at','state','current_stage','diagnostics_count','routing_checked','routing_moved','routing_waiting','routing_errors'],
            'wajed_unified_events'=>['id','run_id','stage','state','started_at','completed_at','detail'],
            'wajed_host_probe'=>['host_id','url_key','report_json','checked_at'],
            'wajed_host_monitor'=>['id','checked_at','processed','state'],
            'wajed_host_probe_success'=>['host_id','url_key','checked_at'],
            'wajed_host_account_probe'=>['host_id','url_key','report_json','checked_at'],
        ];
    }
    public static function verifySchema(PDO $db):void {
        foreach(self::schema() as $table=>$required){
            // Identifiers come only from the fixed schema map above.
            $q=$db->prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?");$q->execute([$table]);$exists=(bool)$q->fetchColumn();$q->closeCursor();
            if(!$exists){if(str_starts_with($table,'wajed_'))continue;throw new UnifiedHostFault('sqlite_missing_table',$table);}
            $q=$db->query('PRAGMA table_info("'.$table.'")');$columns=array_column($q->fetchAll(PDO::FETCH_ASSOC),'name');$q->closeCursor();
            foreach($required as $c)if(!in_array($c,$columns,true))throw new UnifiedHostFault('sqlite_missing_column',$table.'.'.$c);
        }
    }
    /** Check write access without changing any database record or schema. */
    public static function reserve(PDO $db):void {
        $db->exec('BEGIN IMMEDIATE');
        try{/* No write statements. */}finally{$db->exec('ROLLBACK');}
    }
    /** Retry only idempotent bookkeeping operations, never rerun a service/failover. */
    public static function retry(callable $work):mixed {
        for($attempt=0;;$attempt++){
            try{return $work();}
            catch(PDOException $e){if($attempt>=1||!self::isBusy($e))throw $e;usleep(250000);}
        }
    }
    /** Structured JSON lines in ProgramData (outside the website); bounded size.
     * Return false on logging failure so initial checks cannot claim success. */
    public function emit(string $stage,string $status,array $extra=[]):bool {
        if(!in_array($stage,self::STAGES,true))$stage='bookkeeping';
        $row=['version'=>'2.6.9-HF1','utc'=>gmdate('c'),'run'=>$this->runId,'mode'=>$this->mode,'stage'=>$stage,'status'=>$status]+$extra;
        $line=json_encode($row,JSON_UNESCAPED_SLASHES|JSON_INVALID_UTF8_SUBSTITUTE|JSON_THROW_ON_ERROR)."\n";
        if(PHP_SAPI==='cli')fwrite(STDOUT,$line);
        $fp=@fopen($this->dir.'/unified-engine-hf1.log','c+b');
        if($fp===false){if(PHP_SAPI==='cli')fwrite(STDERR,"HF1 log cannot be opened. Check existing monitor directory permissions.\n");return false;}
        try{
            $locked=false;for($i=0;$i<4;$i++){if(@flock($fp,LOCK_EX|LOCK_NB)){$locked=true;break;}usleep(100000);}
            if(!$locked)return false;
            $stat=fstat($fp);
            if(($stat['size']??0)+strlen($line)>self::LIMIT){if(!@ftruncate($fp,0))return false;}
            if(@fseek($fp,0,SEEK_END)!==0)return false;
            return @fwrite($fp,$line)===strlen($line)&&@fflush($fp);
        }finally{@flock($fp,LOCK_UN);fclose($fp);}
    }
}
