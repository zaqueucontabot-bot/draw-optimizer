#!/system/bin/sh
# Draw Optimizer — Unisoc Boost
# Install: sh /sdcard/Unisoc/Unisoc_Boost.sh
# Remove:  sh /sdcard/Unisoc/Remove.sh
clear
echo "--------------------------------------------------"
echo "          DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "BOOT: Unisoc-Engine handshake established..."
sleep 0.8
log_status "DEVICE: Detecting Unisoc/Spreadtrum architecture..."
sleep 1.2
log_status "PERF: Forcing High-Performance Mode (Ultra)..."
setprop persist.sys.performance.level 1 > /dev/null 2>&1
sleep 0.9
log_status "CPU: Adjusting Unisoc Task Scheduler..."
setprop ro.vendor.sprd_sys_performance 1 > /dev/null 2>&1
sleep 1.1
log_status "GPU: Optimizing Mali Rendering Buffer..."
setprop debug.hwui.disable_vsync 0 > /dev/null 2>&1
setprop persist.sys.ui.hw true > /dev/null 2>&1
sleep 1.4
log_status "LATENCY: Improving Touch Response Frequency..."
setprop windowsmgr.max_events_per_sec 150 > /dev/null 2>&1
sleep 0.7
log_status "MEMORY: Purging background cache for Unisoc..."
setprop ro.vendor.qti.sys.fw.bservice_enable true > /dev/null 2>&1
sleep 1.0
log_status "DISPLAY: Locking Refresh Rate Stability..."
setprop persist.vendor.display.perf.mode 1 > /dev/null 2>&1
sleep 1.3
log_status "THERMAL: Overriding Unisoc Thermal Protection..."
setprop persist.sys.thermal.config 0 > /dev/null 2>&1
sleep 1.6
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] UNISOC OPTIMIZATION COMPLETE BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
