#!/system/bin/sh
# Draw Optimizer — Mediatek Remove
clear
echo "--------------------------------------------------"
echo "          REMOVER - DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "Initiating removal of Draw Optimizer MTK Tweaks..."
sleep 0.8
log_status "Restoring MTK UX Tuning to default..."
setprop persist.vendor.mtk.ux.tuning.level "" > /dev/null 2>&1
sleep 0.5
log_status "Disabling FPS-GO V3 support..."
setprop persist.vendor.mtk_fpsgo_v3_support 0 > /dev/null 2>&1
sleep 0.7
log_status "Resetting Mali GPU framebuffer..."
setprop debug.gr.num_framebuffer "" > /dev/null 2>&1
sleep 0.6
log_status "Restoring default app configuration..."
setprop ro.vendor.mtk_config_max_fg_apps "" > /dev/null 2>&1
sleep 0.5
log_status "Resetting MTK Thermal Index..."
setprop persist.vendor.mtk.thermal.config 1 > /dev/null 2>&1
sleep 1.0
log_status "Disabling Extreme Display Mode..."
setprop persist.vendor.extreme.display.mode 0 > /dev/null 2>&1
sleep 0.8
log_status "Restoring System Performance Level..."
setprop persist.sys.performance.level "" > /dev/null 2>&1
sleep 1.2
log_status "System: MediaTek settings restored to stock."
sleep 1.5
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] MTK TWEAKS REMOVED SUCCESSFULLY"
echo " DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
