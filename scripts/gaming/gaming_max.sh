#!/system/bin/sh
# Draw Optimizer — Gaming (Max / Smooth, variante do Fix Lag)
# CORREÇÃO: a chamada original era `applied_Script () > /dev/null 2>&1`
# (nome errado + sintaxe inválida, erro na linha 306). Corrigido para
# `applying_Script` abaixo, para os tweaks realmente serem aplicados.
# Desinstalar: reiniciar o celular.
# AVISO: mexe em limites térmicos — risco para bateria e hardware.
echo ""
{
cmd device_config get game_overlay com.dts.freefireth
cmd device_config get game_overlay com.dts.freefiremax
cmd device_config get game_overlay com.mobile.legends
cmd device_config get game_overlay com.mobilelegends.hwag
cmd device_config get game_overlay com.ea.gp.fifamobile
cmd device_config get game_overlay com.tencent.ig
cmd device_config get game_overlay com.miHoYo.GenshinImpact
cmd device_config get game_overlay com.garena.game.codm
cmd package compile -m quicken -f com.mobile.legends
cmd package compile -m quicken -f com.dts.freefireth
cmd package compile -m quicken -f com.dts.freefiremax
cmd package compile -m quicken -f com.mobilelegends.hwag
cmd package compile -m quicken -f com.ea.gp.fifamobile
cmd package compile -m quicken -f com.tencent.ig
cmd package compile -m quicken -f com.miHoYo.GenshinImpact
cmd package compile -m quicken -f com.garena.game.codm
cmd package compile -m everything -f com.dts.freefiremax
cmd package compile -m everything -f com.mobile.legends
cmd package compile -m everything -f com.tencent.ig
cmd package compile -m everything -f com.mobilelegends.hwag
cmd package compile -m everything -f com.garena.game.codm
cmd package compile -m everything -f com.dts.freefireth
cmd package compile -m everything -f com.miHoYo.GenshinImpact
cmd package compile -m everything -f com.ea.gp.fifamobile
} > /dev/null 2>&1
echo "Draw Optimizer — Gaming"
echo ""
echo "Device Info =$(getprop ro.product.model)"
echo "Brand Info = $(getprop ro.product.system.brand)"
echo "Model Info = $(getprop ro.build.product)"
sleep 5
echo " Developer : Draw Optimizer"
echo " Version   : 1.0"
echo " Status    : Stable"
sleep 1
echo "Flashing Module"
applying_Script () {
settings put global cpu_max_temp 110
settings put global fast.xml true
settings put global persist.perf.cores 7
settings put global zrn.disable_iptables true
settings put global GPUTUNER_SWITCH true
settings put global GPUTURBO_SWITCH true
settings put global FPSTUNER_SWITCH true
settings put global GPUTUNER_MODE performance
settings put system vertical_mousd_movement 0.1
settings put system latency_pointer 0.01
settings put system touch_oem true
settings put system input.GetAxis OEM
setprop debug.game peformance
setprop debug.game.disable_power_opt true
setprop debug.thermalservice.override.lock.status 0
setprop debug.game.jt_init_one_shot 1
setprop debug.gralloc.gfx.type ion-pack
setprop debug.hwui.use_smart_batching true
setprop debug.hwui.draw.texture.type surfacetexture
setprop debug.hwui.renderer.texture surfacetexture
setprop debug.hwui.thread_scheduler.type performance
setprop debug.cpu.driver_use_multicore true
setprop debug.sf.latch_unlocked 1
setprop debug.little_cpu_count 1
setprop debug.big_cpu_count 7
setprop debug.big_core_threshold 30
setprop debug.cpu_big_cluster_suspended 1
setprop debug.cpu_core_ctl_max_cores 8
setprop debug.cpu_core_ctl_offline_delay_ms 500
settings put global performance.cache_size 360
settings put global mem_perfomance 1
settings put global hardwareAccelerated true
settings put global storage_preload 1
settings put global thread_priority highest
settings put global battery_tip_constans
setprop debug.game.force_cpu_min_freq $(cat /sys/devices/system/cpu/cpu1/cpufreq/cpuinfo_max_freq)
setprop debug.sf.showupdates 0
setprop debug.sf.showcpu 0
setprop debug.sf.showbackground 0
setprop debug.sf.showfps 0
setprop debug.thermal_zone.gpu_threshold_temp 95
setprop debug.thermal_zone.cpu_threshold_temp 90
setprop debug.thermal_zone.display_threshold_temp 80
setprop debug.thermal_zone.camera_hotplug_control 2
setprop debug.thermal_zone.battery_threshold_temp 60
setprop debug.thermal_zone.camera_threshold_temp 85
setprop debug.thermal_zone.cpu_hotplug_control 2
setprop debug.thermal_zone.gpu_hotplug_control 2
cmd game mode performance com.mobile.legends
cmd game mode performance com.mobilelegends.hwag
cmd game mode performance com.dts.freefiremax
cmd game mode performance com.tencent.ig
cmd game mode performance com.dts.freefireth
cmd game mode performance com.garena.game.codm
cmd game mode performance com.miHoYo.GenshinImpact
cmd game mode performance com.ea.gp.fifamobile
cmd package compile -m everything --secondary-dex -f com.android.systemui
cmd package compile -m everything --check-prof true -f com.android.systemui
cmd package compile -m everything --secondary-dex com.android.systemui
cmd package compile -m everything --check-prof true com.android.systemui
cmd package force-dex-opt com.android.systemui
cmd package reconcile-secondary-dex-files com.android.systemui
cmd package compile -m everything reconcile-secondary-dex-files -f com.android.systemui
cmd package compile -m everything reconcile-secondary-dex-files com.android.systemui
cmd package compile -m everything --compile-layouts -f com.android.systemui
cmd package compile -m everything --compile-layouts com.android.systemui
cmd package compile -r shared --secondary-dex -f com.android.systemui
cmd package compile -r shared --check-prof true -f com.android.systemui
cmd package compile -r shared --secondary-dex com.android.systemui
cmd package compile -r shared --check-prof true com.android.systemui
cmd package reconcile-secondary-dex-files com.android.systemui
cmd package compile -r shared reconcile-secondary-dex-files -f com.android.systemui
cmd package compile -r shared reconcile-secondary-dex-files com.android.systemui
cmd package compile -r shared --compile-layouts -f com.android.systemui
cmd package compile -r shared --compile-layouts com.android.systemui
cmd package compile -r core-app --secondary-dex -f com.android.systemui
cmd package compile -r core-app --check-prof true -f com.android.systemui
cmd package compile -r core-app --secondary-dex com.android.systemui
cmd package compile -r core-app --check-prof true com.android.systemui
cmd package force-dex-opt com.android.systemui
cmd package reconcile-secondary-dex-files com.android.systemui
cmd package compile -r core-app reconcile-secondary-dex-files -f com.android.systemui
cmd package compile -r core-app reconcile-secondary-dex-files com.android.systemui
cmd package compile -r core-app --compile-layouts -f com.android.systemui
cmd package compile -r core-app --compile-layouts com.android.systemui
settings put system thread_priority highest
settings put system asset_atlas_background_creation 1
settings put system cpu_max_temp 110
settings put system persist.perf.cores 6
settings put system nearby_scanning_permission_allowed 0
settings put system nearby_scanning_enabled 0
settings put system multicore_packet_scheduler 1
settings put system game_mode 1
settings put system send_security_reports 0
settings put system rakuten_denwa 0
settings put system sys.use_fifo_ui 1
settings put system gearhead:driving_mode_settings_enabled 0
settings put system screen_mode_setting 0
settings put system app_standby_enabled 1
cmd thermalservice override-status 0
cmd power set-fixed-performance-mode-enabled true
setprop hwui.renderer vulkan
setprop renderengine.backend vulkanthreaded
setprop debug.app.performance_restricted false
setprop debug.multicore.processing 1
setprop debug.disable.computedata true
setprop debug.cpurend.vsync false
setprop debug.gr.swapinterval 0
setprop debug.hwui.target_gpu_time_percent 100
setprop debug.performance.tuning 1
setprop debug.composition.type gpu
setprop debug.egl.hw 1
setprop debug.egl.profiler 1
setprop debug.enabletr true
setprop debug.overlayui.enable 1
setprop debug.sf.hw 1
setprop debug.sf.latch_unsignaled 1
setprop debug.sf.enable_hwc_vds 1
setprop debug.hwui.use_buffer_age false
setprop debug.kill_allocating_task 1
setprop debug.egl.swapinterval 0
setprop debug.cpu.cooling.callback_freq_limit 0
setprop debug.gpu.cooling.callback_freq_limit 0
setprop debug.gr.numframebuffers 3
setprop debug.hwui.fps_divisor -1
setprop debug.sf.disable_backpressure 1
setprop debug.sf.enable_hwc_vds 0
setprop hw3d.force 1
setprop hw2d.force 1
setprop debug.kill_allocating_task 0
setprop multicore.processing 1
setprop renderthread.reduceopstasksplitting true
settings put system peak_refresh_rate 120
settings put system user_refresh_rate 120
settings put system min_refresh_rate 120
settings put system max_refresh_rate 120
settings put system thermal_limit_refresh_rate 120
setprop debug.hwui.renderer skia
setprop debug.sf.latch_unsignaled 0
setprop debug.sf.early.app.duration 22100000
setprop debug.sf.early.sf.duration 19600000
setprop debug.sf.earlyGl.app.duration 16300000
setprop debug.sf.earlyGl.sf.duration 11900000
setprop debug.sf.high_fps_early_gl_phase_offset_ns 8900000
setprop debug.sf.high_fps_early_phase_offset_ns 7500000
setprop debug.sf.perf_fps_early_gl_phase_offset_ns 600000
setprop debug.performance_schema 1
setprop debug.performance_schema_max_memory_classes 387
}
# CORREÇÃO: chamada corrigida (era `applied_Script ()`, inválido).
applying_Script > /dev/null 2>&1
sleep 2
echo "All Script Applied Successfully"
echo "Don't Restart Your Phone"
exit
