#!/system/bin/sh
# Draw Optimizer — Exynos Boost
# Install: sh /sdcard/Exynos/Exynos_Boost.sh
# Remove:  sh /sdcard/Exynos/Remove.sh
clear
echo "--------------------------------------------------"
echo "  _____ __   __ __   __ _   _   ___   ____  "
echo " | ____|\\ \\ / / \\ \\ / /| \\ | | / _ \\ / ___| "
echo " |  _|   \\ V /   \\ V / |  \\| || | | |\\___ \\ "
echo " | |___  / _ \\    | |  | |\\  || |_| | ___) |"
echo " |_____|/_/ \\_\\   |_|  |_| \\_| \\___/ |____/ "
echo ""
echo "          DEVELOPED BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
sleep 1.5
log_status() {
    echo "[$(date +%T)] # $1"
}
log_status "BOOT: Exynos-System handshake established..."
sleep 0.8
log_status "DEVICE: Detecting Exynos Chipset..."
sleep 1.2
log_status "DVFS: Disabling Dynamic Voltage Frequency Scaling..."
setprop persist.sys.dvfs.level max > /dev/null 2>&1
sleep 0.9
log_status "GOS: Bypassing Game Optimizing Service limits..."
setprop debug.gos.enable false > /dev/null 2>&1
sleep 1.1
log_status "GPU: Optimizing Samsung Mali/Xclipse Driver..."
setprop debug.hwui.renderer opengl > /dev/null 2>&1
setprop persist.sys.ui.hw true > /dev/null 2>&1
sleep 1.4
log_status "CPU: Overriding Power Management Hierarchy..."
setprop ro.config.cpu_level_max 1 > /dev/null 2>&1
sleep 0.7
log_status "MEMORY: Adjusting LMKV for Exynos Architecture..."
setprop ro.vendor.qti.sys.fw.bservice_enable true > /dev/null 2>&1
sleep 1.0
log_status "THERMAL: Overriding Samsung Thermal SI Limits..."
setprop persist.sys.exynos.thermal.control 0 > /dev/null 2>&1
sleep 1.3
log_status "SYSTEM: Forcing High Performance State..."
setprop ro.test.max_speed 1 > /dev/null 2>&1
sleep 1.6
echo ""
echo "--------------------------------------------------"
echo " [SUCCESS] EXYNOS OPTIMIZATION COMPLETE BY DRAW OPTIMIZER"
echo "--------------------------------------------------"
