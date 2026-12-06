#!/system/bin/sh
# Draw Optimizer — Xzen Performance (desativar / remover)
echo "Draw Optimizer — Removendo Xzen Performance"
sleep 2
(
settings delete system activity_manager_constants max_cached_processes
settings delete global activity_manager_constants max_cached_processes
settings delete global activity_manager_max_phantom_processes
settings delete system pointer_speed
settings delete global NON_DISPATCHABLE_HANDLE
settings delete global job_scheduler_constants
settings delete global wifi_scan_always_enabled
settings delete global ota_disable_automatic_update
settings delete global low_power_exceptions
settings delete global native_memtag_sync
settings delete global native_heap_zero_init
settings delete secure location_providers_allowed
settings delete secure location_providers_allowed
settings delete secure location_providers_allowed
settings delete secure location_providers_allowed
) > /dev/null 2>&1 &
echo "Succes"
