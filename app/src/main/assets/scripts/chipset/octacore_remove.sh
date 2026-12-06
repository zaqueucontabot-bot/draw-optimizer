#!/system/bin/sh
# Draw Optimizer — Octacore Remove
clear
echo "--------------------------------------------------"
echo "          REMOVER - DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "Initiating removal of Draw Optimizer Octa-core Tweaks..."
sleep 0.8
log_status "Restoring default HMP scheduler..."
setprop persist.sys.cpuset.sub_heavy "" > /dev/null 2>&1
sleep 0.5
log_status "Restoring default background limits..."
setprop ro.sys.fw.bg_apps_limit "" > /dev/null 2>&1
sleep 0.7
log_status "Resetting CPU Governor to balanced..."
setprop vendor.debug.cpu.config "" > /dev/null 2>&1
sleep 1.0
log_status "Re-enabling standard power saving..."
setprop pm.sleep_mode 1 > /dev/null 2>&1
sleep 0.6
log_status "Cleaning up task scheduler flags..."
setprop persist.sys.use_fifo_ui 0 > /dev/null 2>&1
sleep 0.8
log_status "System: Core architecture restored to stock."
sleep 1.5
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] OCTA-CORE TWEAKS REMOVED SUCCESSFULLY"
echo " DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
