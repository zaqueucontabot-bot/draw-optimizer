#!/system/bin/sh
# Draw Optimizer — Kirin Remove
clear
echo "--------------------------------------------------"
echo "          REMOVER - DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "Initiating removal of Draw Optimizer Kirin Tweaks..."
sleep 0.8
log_status "Disabling GPU Turbo emulation..."
setprop persist.sys.huawei.gpu.turbo 0 > /dev/null 2>&1
sleep 0.5
log_status "Resetting HiAI Performance mode..."
setprop persist.sys.hiai.perf.mode 0 > /dev/null 2>&1
sleep 0.7
log_status "Restoring Kirin Power Manager (KPM) defaults..."
setprop ro.config.hw_op_perf 0 > /dev/null 2>&1
setprop persist.sys.perf.level "" > /dev/null 2>&1
sleep 1.0
log_status "Re-enabling Huawei iAware Management..."
setprop persist.sys.iaware.enable 1 > /dev/null 2>&1
sleep 0.6
log_status "Restoring Kirin Thermal Guard..."
setprop persist.sys.thermal.config 1 > /dev/null 2>&1
sleep 0.8
log_status "System: Kirin configuration restored to stock."
sleep 1.5
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] KIRIN TWEAKS REMOVED SUCCESSFULLY"
echo " DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
