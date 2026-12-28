#!/bin/bash
# Instala la app en el móvil virtual, pasa las pruebas y recoge las capturas.
APP=io.github.juangalisteo.myprompter
# Si es el segundo intento, se guarda lo que pasó en el primero.
pkill -f servidor_prueba.py || true
rm -rf anterior && mv salida anterior 2> /dev/null || true
mkdir -p salida && mv anterior salida/intento1 2> /dev/null || true
sleep 15
timeout 30 adb shell wm density 480 || true
sleep 5
timeout 30 adb shell settings put system screen_off_timeout 1800000 || true
timeout 30 adb shell settings put secure immersive_mode_confirmations confirmed || true
timeout 120 adb install -g app/build/outputs/apk/debug/app-debug.apk
timeout 120 adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
# El programa del PC, con dos guiones y el código 123456.
PC=$(mktemp -d)
mkdir "$PC/GUIONES"
printf '# Esta línea sobra\n\nMañana por la **noche**\nveremos One Piece.\n\n- Nos vemos en el _salón_.\n' > "$PC/GUIONES/¿Qué ha dicho.md"
printf 'Un guion que no lleva título.\n' > "$PC/GUIONES/Sin título.md"
python3 pc/pruebas/servidor_prueba.py "$PC" 123456 > salida/pc.txt 2>&1 &

# La prueba avisa por el registro cuando toca tumbar el móvil o ponerlo de pie.
adb logcat -s Girar:I | while read -r linea; do
  case "$linea" in
    *tumbado*) adb emu sensor set acceleration 9.81:0:0 ;;
    *depie*) adb emu sensor set acceleration 0:9.81:0 ;;
    *pccambia*)
      mv "$PC/GUIONES/¿Qué ha dicho.md" "$PC/GUIONES/¿Qué ha dicho ahora.md"
      printf 'Hola.\n' > "$PC/GUIONES/Nuevo de ahora.md" ;;
    *pcborra*)
      printf 'Otro texto.\n' > "$PC/GUIONES/¿Qué ha dicho ahora.md"
      mv "$PC/GUIONES/Desde el móvil.md" "$PC/del_movil.md" ;;
    *pcotro*)
      # Hace de segundo móvil: ha grabado uno y no sabe nada de los demás.
      python3 - "$PC/ajustes.json" <<'FIN'
import json, sys, urllib.request
llave = json.load(open(sys.argv[1], encoding="utf-8"))["llave"]
datos = json.dumps({"¿Cambiado aquí.md": True, "¿Qué ha dicho ahora.md": False}).encode()
urllib.request.urlopen(urllib.request.Request("http://127.0.0.1:47811/hechos", datos, {"Authorization": "Bearer " + llave}))
FIN
      ;;
    *pcapaga*) pkill -f servidor_prueba.py ;;
  esac
done &
timeout 660 adb shell am instrument -w $APP.test/androidx.test.runner.AndroidJUnitRunner | tee salida/resultado.txt
pkill -f "logcat -s Girar" || true
adb logcat -d > salida/registro.txt
adb pull /sdcard/Android/data/$APP/files/fotos salida/ || true

# Los vídeos del PC tienen que ser idénticos a los del móvil.
iguales=0
for video in "$PC"/VIDEOS/*; do
  adb pull "/sdcard/Movies/MyPrompter/$(basename "$video")" del_movil.mp4 > /dev/null || exit 1
  cmp "$video" del_movil.mp4 || exit 1
  iguales=$((iguales + 1))
done
# Y el guion grabado en el móvil sale como hecho en el PC.
grep -A3 '"hechos"' "$PC/ajustes.json" | grep -q 'ahora.md' || { echo "El PC no sabe lo que está hecho"; exit 1; }
grep -A9 '"tiempos"' "$PC/ajustes.json" | grep -q '90' || { echo "El PC no sabe el tiempo"; exit 1; }
# En la carpeta tiene que haber lo mismo que en el móvil.
ls "$PC/GUIONES"
test "$(ls "$PC/GUIONES" | wc -l)" = 2 && test -f "$PC/GUIONES/¿Qué ha dicho ahora.md" || { echo "La carpeta no está igual que el móvil"; exit 1; }
grep -q "Cambiado en el móvil." "$PC/GUIONES/¿Cambiado aquí.md" || { echo "No ha llegado el cambio"; exit 1; }
grep -q "Escrito aquí." "$PC/del_movil.md" || { echo "No ha llegado el nuevo"; exit 1; }
echo "Vídeos iguales en el PC: $iguales" | tee -a salida/resultado.txt
test "$iguales" -ge 1 || exit 1
grep -q "^OK (" salida/resultado.txt
