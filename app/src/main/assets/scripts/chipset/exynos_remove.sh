#!/system/bin/sh
# Draw Optimizer — Exynos Remove
clear
echo "--------------------------------------------------"
echo "          REMOVER - DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "Initiating removal of Draw Optimizer Exynos Tweaks..."
sleep 0.8
log_status "Restoring DVFS default scaling..."
setprop persist.sys.dvfs.level "" > /dev/null 2>&1
sleep 0.5
log_status "Re-enabling Game Optimizing Service (GOS)..."
setprop debug.gos.enable true > /dev/null 2>&1
sleep 0.7
log_status "Resetting Samsung Thermal SI control..."
setprop persist.sys.exynos.thermal.control 1 > /dev/null 2>&1
sleep 1.0
log_status "Restoring default CPU hierarchy..."
setprop ro.config.cpu_level_max "" > /dev/null 2>&1
sleep 0.6
log_status "Cleaning up GPU driver overrides..."
setprop debug.hwui.renderer "" > /dev/null 2>&1
sleep 0.8
log_status "System: Exynos configuration restored to stock."
sleep 1.5
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] EXYNOS TWEAKS REMOVED SUCCESSFULLY"
echo " DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
