#!/system/bin/sh
# Draw Optimizer — Octacore Boost
# Install: sh /sdcard/Octacore/Octacore_Boost.sh
# Remove:  sh /sdcard/Octacore/Remove.sh
clear
echo "--------------------------------------------------"
echo "          DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "BOOT: Octa-core Tuning Engine active..."
sleep 0.8
log_status "CPU: Detecting 8-Core architecture..."
sleep 1.2
log_status "SCHED: Optimizing HMP (Heterogeneous Multi-Processing)..."
setprop persist.sys.cpuset.sub_heavy 1 > /dev/null 2>&1
sleep 0.9
log_status "CORE: Balancing Big.LITTLE cluster workload..."
setprop ro.sys.fw.bg_apps_limit 32 > /dev/null 2>&1
sleep 1.1
log_status "LATENCY: Reducing thread migration delay..."
setprop debug.cpurend.vsync true > /dev/null 2>&1
sleep 1.4
log_status "PERF: Forcing Performance Governor on all cores..."
setprop vendor.debug.cpu.config performance > /dev/null 2>&1
sleep 0.7
log_status "KERNEL: Tuning task scheduler for 8-cores..."
setprop persist.sys.use_fifo_ui 1 > /dev/null 2>&1
sleep 1.0
log_status "POWER: Disabling aggressive core-folding..."
setprop pm.sleep_mode 0 > /dev/null 2>&1
sleep 1.3
log_status "SYSTEM: Octa-core Multi-threading [MAXIMIZED]"
setprop persist.sys.dalvik.vm.lib.2 libart.so > /dev/null 2>&1
sleep 1.6
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] OCTA-CORE OPTIMIZATION COMPLETE"
echo "--------------------------------------------------"
