"""MyPrompter para PC · arranca el programa.

Proyecto:  MyPrompter (https://github.com/juangalisteo/myprompter)
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import hashlib
import os
import subprocess
import sys
import threading
import time
import traceback
import urllib.request
from pathlib import Path

sys.dont_write_bytecode = True
APP = Path(__file__).resolve().parent
sys.path.insert(0, str(APP))
from servidor import PUERTO, Ajustes, Conexion
from ventana import Ventana, al_frente, cuidar_icono


def apuntar_error(*error):
    with open(APP / "errores.log", "a", encoding="utf-8") as archivo:
        archivo.write(time.strftime("%Y-%m-%d %H:%M:%S\n") + "".join(traceback.format_exception(*error)) + "\n")


def ya_abierto():
    """Si el programa ya está abierto, lo trae al frente en vez de abrir otro."""
    try:
        peticion = urllib.request.Request(f"http://127.0.0.1:{PUERTO}/mostrar", b"", method="POST")
        abridor = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        return abridor.open(peticion, timeout=1).status == 200
    except OSError:
        return False


def preparar(raiz, ajustes, puerto=PUERTO):
    """La conexión con el móvil y la ventana, en marcha pero sin abrir todavía."""
    conexion = Conexion(raiz, Ajustes(ajustes), puerto)
    try:
        conexion.quitar_encabezados()
    except OSError:
        pass  # Alguno está abierto en otro programa: se prueba la próxima vez.
    hay_red = True
    try:
        conexion.arrancar()
        conexion.limpiar()
    except OSError:
        hay_red = False
    if hay_red and not conexion.emparejado:
        conexion.ensenar_codigo()
    ventana = Ventana(conexion, hay_red)
    ventana.arrancar()
    return ventana


def poner_en_el_escritorio():
    """El icono del escritorio se crea la primera vez, y se cambia solo si cambia el dibujo."""
    if sys.platform != "win32":
        return
    try:
        dibujo = hashlib.md5((APP / "myprompter.ico").read_bytes()).hexdigest()[:6]
        icono = APP / f"icono_{dibujo}.ico"
        if icono.exists():
            return
        # Sin esta variable, PowerShell busca sus piezas donde las tiene de fábrica.
        entorno = {k: v for k, v in os.environ.items() if k.upper() != "PSMODULEPATH"}
        hecho = subprocess.run(["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File",
                                str(APP / "crear_acceso_directo.ps1")], env=entorno, stdin=subprocess.DEVNULL,
                               capture_output=True, creationflags=subprocess.CREATE_NO_WINDOW, timeout=60)
        if hecho.returncode:
            icono.unlink(missing_ok=True)  # Se vuelve a probar la próxima vez.
            with open(APP / "errores.log", "a", encoding="utf-8") as archivo:
                archivo.write(time.strftime("%Y-%m-%d %H:%M:%S\n") + hecho.stderr.decode("utf-8", "replace") + "\n")
    except (OSError, subprocess.SubprocessError):
        pass  # Sin icono, el programa funciona igual.


def principal():
    if ya_abierto():
        al_frente()
        return
    # Piezas de la versión anterior, que ya no se usan.
    for vieja in ("dibujos.py", "letra.ttf", "letra_LICENCIA.txt"):
        (APP / vieja).unlink(missing_ok=True)
    ventana = preparar(APP.parent, APP / "ajustes.json")
    threading.Thread(target=cuidar_icono, daemon=True).start()
    threading.Thread(target=poner_en_el_escritorio, daemon=True).start()
    ventana.abrir()
    while not ventana.nadie():
        time.sleep(1)
    ventana.conexion.parar()
    ventana.parar()


if __name__ == "__main__":
    try:
        principal()
    except Exception:
        apuntar_error(*sys.exc_info())
        raise
