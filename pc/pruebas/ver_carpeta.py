"""Solo Windows: con el programa abierto, pulsa «Carpeta» y mira que la carpeta salga la primera."""
import ctypes
import json
import sys
import time
import urllib.request
from ctypes import wintypes
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "APP"))
import ventana

SITIO = "http://127.0.0.1:47821"
user = ctypes.WinDLL("user32")
user.GetForegroundWindow.restype = wintypes.HWND


def delante():
    cual = user.GetForegroundWindow()
    return next((titulo for otra, titulo in ventana.buscar_ventanas("CabinetWClass") if otra == cual), None)


for cual, nombre in (("videos", "VIDEOS"), ("guiones", "GUIONES"), ("videos", "VIDEOS")):  # La última ya está abierta.
    print("Ventanas:", [ascii(titulo) for _, titulo in ventana.buscar_ventanas("Chrome_WidgetWin_1")])
    programa = ventana.ventanas_de_windows()[0]
    assert ventana.poner_delante(programa), "No se ha podido poner delante el programa"
    assert delante() is None
    peticion = urllib.request.Request(SITIO + "/carpeta", json.dumps(dict(cual=cual)).encode(), {"Origin": SITIO})
    urllib.request.urlopen(peticion, timeout=10).read()
    fin = time.time() + 15
    while not (delante() or "").startswith(nombre):
        assert time.time() < fin, f"No ha salido la primera: {delante()!r}, {ventana.buscar_ventanas('CabinetWClass')}"
        time.sleep(.1)
    print("Sale la primera:", delante())
    time.sleep(1.5)
    assert (delante() or "").startswith(nombre), "Se ha vuelto a quedar detrás"
