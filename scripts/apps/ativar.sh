#!/system/bin/sh
# Draw Optimizer — Ativar apps
# Reverte scripts/apps/desativar.sh
echo "Draw Optimizer — Ativando apps, espere..."
sleep 5
pm enable com.android.chrome
pm enable com.google.android.googlequicksearchbox
pm enable com.google.android.tts
pm enable com.google.android.apps.walletnfcrel
pm enable com.google.android.apps.subscriptions.red
pm enable com.android.hotwordenrollment.xgoogle
pm enable com.facebook.services
pm enable com.facebook.appmanager
pm enable com.facebook.system
pm enable com.google.android.youtube
pm enable com.google.android.apps.maps
pm enable com.google.android.gms.location.history
pm enable com.android.hotwordenrollment.okgoogle
pm enable com.android.providers.userdictionary
pm enable com.google.android.feedback
pm enable com.google.android.apps.wellbeing
pm enable com.google.android.apps.googleassistant
pm enable com.google.android.projection.gearhead
pm enable com.google.android.apps.chromecast.app
pm enable com.android.providers.calendar
pm enable com.google.android.gm
pm enable com.google.android.apps.photos
pm enable com.google.android.calendar
pm enable com.android.providers.calendar
pm enable com.android.vending
sleep 5
echo "Tudo feito!"
