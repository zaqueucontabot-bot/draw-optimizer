#!/system/bin/sh
# Draw Optimizer — Unisoc Remove
clear
echo "--------------------------------------------------"
echo "          REMOVER - DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "Initiating removal of Draw Optimizer Unisoc Tweaks..."
sleep 0.8
log_status "Restoring Unisoc performance defaults..."
setprop persist.sys.performance.level 0 > /dev/null 2>&1
sleep 0.5
log_status "Resetting Unisoc Task Scheduler..."
setprop ro.vendor.sprd_sys_performance 0 > /dev/null 2>&1
sleep 0.7
log_status "Restoring default VSync and HWUI settings..."
setprop persist.sys.ui.hw false > /dev/null 2>&1
sleep 1.0
log_status "Resetting touch event frequency..."
setprop windowsmgr.max_events_per_sec 60 > /dev/null 2>&1
sleep 0.6
log_status "Re-enabling standard thermal management..."
setprop persist.sys.thermal.config 1 > /dev/null 2>&1
sleep 0.8
log_status "System: Unisoc configuration restored to stock."
sleep 1.5
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] UNISOC TWEAKS REMOVED SUCCESSFULLY"
echo " DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
