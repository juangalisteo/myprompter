#!/bin/bash
# Instala la app en el móvil virtual, pasa las pruebas y recoge las capturas.
APP=io.github.juangalisteo.myprompter
rm -rf salida && mkdir -p salida
sleep 15
timeout 30 adb shell wm density 480 || true
sleep 5
timeout 30 adb shell settings put system screen_off_timeout 1800000 || true
timeout 30 adb shell settings put secure immersive_mode_confirmations confirmed || true
timeout 120 adb install -g app/build/outputs/apk/debug/app-debug.apk
timeout 120 adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
# La prueba avisa por el registro cuando toca tumbar el móvil o ponerlo de pie.
adb logcat -s Girar:I | while read -r linea; do
  case "$linea" in
    *tumbado*) adb emu sensor set acceleration 9.81:0:0 ;;
    *depie*) adb emu sensor set acceleration 0:9.81:0 ;;
  esac
done &
timeout 540 adb shell am instrument -w $APP.test/androidx.test.runner.AndroidJUnitRunner | tee salida/resultado.txt
pkill -f "logcat -s Girar" || true
adb logcat -d > salida/registro.txt
adb pull /sdcard/Android/data/$APP/files/fotos salida/ || true
grep -q "^OK (" salida/resultado.txt
