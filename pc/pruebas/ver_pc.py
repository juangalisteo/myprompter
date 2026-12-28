"""Abre la ventana y el teleprompter de verdad, los usa y hace capturas en la carpeta indicada."""
import shutil
import sys
import tempfile
import time
from pathlib import Path

sys.dont_write_bytecode = True
PC = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(PC / "APP"))
import interfaz
from PIL import ImageGrab

salida = Path(sys.argv[1])
salida.mkdir(exist_ok=True)
errores = []
interfaz.apuntar_error = lambda *error: (errores.append(error), sys.excepthook(*error))
raiz = Path(tempfile.mkdtemp())
shutil.copytree(PC / "GUIONES", raiz / "GUIONES")
ventana = interfaz.Ventana(raiz, 0)
ventana.raiz.report_callback_exception = interfaz.apuntar_error


def esperar(segundos=60.0, hasta=lambda: False):
    fin = time.perf_counter() + segundos
    while time.perf_counter() < fin and not hasta():
        ventana.raiz.update()
        time.sleep(.002)


def foto(nombre):
    esperar(.3)
    ImageGrab.grab().save(salida / f"{nombre}.png")


esperar(1)
assert ventana.conexion.codigo is None and ventana.estado()[1] == "Móvil sin conectar"
foto("0_sin_unir")
ventana.tocar_estado()
codigo = ventana.conexion.codigo
assert ventana.estado()[1] == f"CÓDIGO {codigo[:3]} {codigo[3:]}"
foto("1_codigo")
for nombre, texto in (("dicho", "# ¿Qué ha dicho?\n\nMañana por la noche\nveremos One Piece."),
                      ("Era de Acuario", "Texto"), ("largo", "# " + "Un título larguísimo " * 8 + "\nHola")):
    (raiz / "GUIONES" / f"{nombre}.md").write_text(texto, "utf-8")
    time.sleep(.05)
esperar(2)
assert len(ventana.guiones) == 4
assert ventana.conexion.emparejar(ventana.conexion.codigo)
esperar(1.2)
assert ventana.estado()[1] == "Móvil conectado"
foto("2_conectado")
for n in range(12):
    (raiz / "GUIONES" / f"lleno{n}.md").write_text(f"Texto {n}", "utf-8")
esperar(1.5)
ventana.rodar(1)
foto("3_lista_llena")

ventana.leer(next(g for g in ventana.guiones if g["titulo"] == "#MyPrompter"))
esperar(1)
lector = ventana.leyendo
lector.tapa.attributes("-topmost", True)
pantalla = (lector.tapa.winfo_width(), lector.tapa.winfo_height())
print("Pantalla", pantalla)
assert pantalla == (ventana.raiz.winfo_screenwidth(), ventana.raiz.winfo_screenheight()), pantalla
foto("4_antes")
lector.tapa.event_generate("<space>")
esperar(.4)
foto("5_tres")
esperar(5, lambda: lector.pasado > lector.GRABA + .05)
ImageGrab.grab().save(salida / "6_uno.png")
esperar(5, lambda: lector.fase == "leyendo")
esperar(.2)
desde, subido, vistas, antes = time.perf_counter(), lector.avance, 0, None
while time.perf_counter() - desde < 4:
    ventana.raiz.update()
    if lector.puesto != antes:
        antes, vistas = lector.puesto, vistas + 1
ritmo = (lector.avance - subido) / lector.paso / (time.perf_counter() - desde)
print(f"Renglones por segundo: {ritmo:.3f} (tocan {lector.renglones:.3f}); movimientos por segundo: {vistas / 4:.0f}")
assert abs(ritmo - lector.renglones) < .05
foto("7_leyendo")
lector.tapa.event_generate("<space>")
esperar(.2)
parado, hora = lector.avance, lector.segundos
esperar(.6)
assert (lector.avance, lector.segundos) == (parado, hora) and lector.fase == "parado"
lector.cambiar()
foto("8_lento")
lector.cambiar()
foto("9_rapido")
lector.cambiar()
lector.pulsar()
esperar(.5)
assert lector.fase == "leyendo" and lector.avance > parado
lector.avance = lector.final - 5
esperar(.8)
assert lector.fase == "parado"
foto("10_final")
lector.tapa.event_generate("<Escape>")
esperar(.5)
assert ventana.leyendo is None and ventana.raiz.winfo_viewable()
foto("11_vuelta")
ventana.cerrar()
assert not errores
print("Todo bien")
