#!/system/bin/sh
# Draw Optimizer — Desativar apps (hibernação)
# ATENÇÃO: desativa Play Store (com.android.vending), Chrome e YouTube.
# O app pede confirmação antes de rodar este arquivo.
# Para reverter, rode scripts/apps/ativar.sh
echo "Draw Optimizer — Desabilitando apps, espere..."
sleep 5
pm disable-user --user 0 com.android.chrome
pm disable-user --user 0 com.google.android.googlequicksearchbox
pm disable-user --user 0 com.google.android.tts
pm disable-user --user 0 com.google.android.apps.walletnfcrel
pm disable-user --user 0 com.google.android.apps.subscriptions.red
pm disable-user --user 0 com.android.hotwordenrollment.xgoogle
pm disable-user --user 0 com.facebook.services
pm disable-user --user 0 com.facebook.appmanager
pm disable-user --user 0 com.facebook.system
pm disable-user --user 0 com.google.android.youtube
pm disable-user --user 0 com.google.android.apps.maps
pm disable-user --user 0 com.google.android.gms.location.history
pm disable-user --user 0 com.android.hotwordenrollment.okgoogle
pm disable-user --user 0 com.android.providers.userdictionary
pm disable-user --user 0 com.google.android.feedback
pm disable-user --user 0 com.google.android.apps.wellbeing
pm disable-user --user 0 com.google.android.apps.googleassistant
pm disable-user --user 0 com.google.android.projection.gearhead
pm disable-user --user 0 com.google.android.apps.chromecast.app
pm disable-user --user 0 com.android.providers.calendar
pm disable-user --user 0 com.google.android.gm
pm disable-user --user 0 com.google.android.apps.photos
pm disable-user --user 0 com.google.android.calendar
pm disable-user --user 0 com.android.providers.calendar
pm disable-user --user 0 com.android.vending
sleep 5
echo "Tudo feito!"
