#!/system/bin/sh
# Draw Optimizer — Xzen Performance (ativar)
# AVISO: este módulo desliga a localização (location_providers_allowed e
# location_mode 0) e mexe em limites térmicos. Para reverter, use off.sh.
dev=DrawOptimizer
ver=1.0
dte=$(date)
echo ""
echo " Draw Optimizer — Xzen Performance "
echo ""
sleep 1
echo " Developer : ${dev} "
echo " Version   : ${ver} "
echo " Date      : ${dte} "
echo ""
sleep 2
echo " Device Info "
echo " DEVICE          = $(getprop ro.product.model) "
echo " BRAND           = $(getprop ro.product.system.brand) "
echo " MODEL           = $(getprop ro.build.product) "
echo " KERNEL          = $(uname -r) "
echo " GPU INFO        = $(getprop ro.hardware.egl) "
echo " CPU INFO        = $(getprop ro.hardware) "
echo " ANDROID VERSION = $(getprop ro.build.version.release)"
echo ""
(
setprop debug.sdm.support_writeback 1
setprop debug.sdm.disable_skip_validate 1
setprop debug.sf_frame_rate_multiple_fences 999
setprop debug.performance_schema 1
setprop debug.performance_schema_max_memory_classes 387
setprop debug.performance_schema_max_socket_classes 10
setprop debug.systemuicompilerfilter speed
setprop debug.sensor.hal 0
setprop debug.composition.type gpu
setprop debug.sf.max_igbp_list_size 46200
setprop debug.hwui.target_cpu_time_percent 160
setprop debug.hwui.target_gpu_time_percent 160
setprop debug.disable.hwacc 0
setprop debug.fb.rgb565 1
setprop debug.egl.force_fxaa false
setprop debug.egl.force_taa false
setprop debug.egl.force_msaa false
setprop debug.egl.force_ssaa false
setprop debug.egl.force_smaa false
setprop debug.egl.force_mlaa false
setprop debug.egl.force_txaa false
setprop debug.egl.force_csaa false
setprop debug.gr.swapinterval 0
setprop debug.sf.send_early_power_session_hint false
setprop debug.sf.send_late_power_session_hint false
setprop debug.sf.gpu_freq_index 7
setprop debug.sf.cpu_freq_index 7
setprop debug.sf.mem_freq_index 7
setprop debug.hwui.skip_empty_damage true
setprop debug.enabletr true
setprop debug.hwui.fps_divisor -1
setprop debug.MB.running 82
setprop debug.MB.inner.running 18
setprop debug.power_management_mode pref_max
settings put global activity_manager_constants max_cached_processes 1024
settings put global activity_manager_max_phantom_processes 2147483647
settings put system pointer_speed 7
settings put global NON_DISPATCHABLE_HANDLE 25
settings put global job_scheduler_constants null
settings put global wifi_scan_always_enabled 0
settings put global ota_disable_automatic_update 0
settings put global low_power_exceptions 1
settings put global native_memtag_sync 1
settings put global native_heap_zero_init 1
settings put system activity_manager_constants max_cached_processes=0,background_settle_time=0,fgservice_min_shown_time=0,fgservice_min_report_time=0,fgservice_screen_on_before_time=0,fgservice_screen_on_after_time=0,content_provider_retain_time=0,gc_timeout=0,gc_min_interval=0,full_pss_min_interval=0,full_pss_lowered_interval=0,power_check_interval=0,power_check_max_cpu_1=0,power_check_max_cpu_2=0,power_check_max_cpu_3=0,power_check_max_cpu_4=0,service_usage_interaction_time=0,usage_stats_interaction_interval=0,service_restart_duration=0,service_reset_run_duration=0,service_restart_duration_factor=0,service_min_restart_time_between=0,service_max_inactivity=0,service_bg_start_timeout=0,CUR_MAX_CACHED_PROCESSES=0,CUR_MAX_EMPTY_PROCESSES=0,CUR_TRIM_EMPTY_PROCESSES=0,CUR_TRIM_CACHED_PROCESSES=0
settings put global battery_tip_constants app_restriction_enabled=false,cpu0_max_pwr=1,cpu1_max_pwr=1,cpu2_max_pwr=1,cpu3_max_pwr=1,cpu4_max_pwr=1,cpu5_max_pwr=1,cpu6_max_pwr=1,cpu7_max_pwr=1
settings put secure location_providers_allowed -network
settings put secure location_providers_allowed -gps,network
settings put secure location_providers_allowed -gps
settings put secure location_providers_allowed -network
settings put secure location_mode 0
) > /dev/null 2>&1
echo "All Script Applied Successfully"
echo "Don't Reboot Your Device"
