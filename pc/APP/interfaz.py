"""MyPrompter para PC · la ventana y el teleprompter en horizontal.

Proyecto:  MyPrompter (https://github.com/juangalisteo/myprompter)
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import os
import subprocess
import sys
import time
import tkinter as tk
import tkinter.font as tkfont
import traceback
import urllib.request
from pathlib import Path

sys.dont_write_bytecode = True
APP = Path(__file__).resolve().parent
sys.path.insert(0, str(APP))
import dibujos as d
import guiones
from servidor import PUERTO, Ajustes, Conexion

WINDOWS = sys.platform == "win32"
# Las tres velocidades de la app: normal, lenta y rápida.
VELOCIDADES = (1.0, 0.75, 1.125)

if WINDOWS:
    import ctypes
    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(1)  # Letra nítida.
    except Exception:
        pass
    try:
        # Para que la barra de tareas enseñe el icono de MyPrompter y no el de Python.
        ctypes.windll.shell32.SetCurrentProcessExplicitAppUserModelID("MyPrompter.App")
    except Exception:
        pass


    try:
        # La letra de la app del móvil, solo para este programa: no se instala nada.
        ctypes.windll.gdi32.AddFontResourceExW(str(APP / "letra.ttf"), 0x10, 0)
    except Exception:
        pass


def familia(raiz, *nombres):
    hay = set(tkfont.families(raiz))
    return next((nombre for nombre in nombres if nombre in hay), "TkDefaultFont")


class Dibujos:
    """Guarda cada dibujo ya hecho, para no repetirlo."""

    def __init__(self, raiz):
        self.raiz, self.hechos = raiz, {}

    def __call__(self, cual, *datos, escala=1.0):
        clave = (cual.__name__, datos, round(escala, 3))
        if clave not in self.hechos:
            self.hechos[clave] = tk.PhotoImage(master=self.raiz, data=d.png(*cual(*datos), unidad=escala))
        return self.hechos[clave]

    def redondeado(self, lienzo, x1, y1, x2, y2, r, color, tags=()):
        """Un rectángulo con las cuatro esquinas suaves."""
        r = min(r, (x2 - x1) // 2, (y2 - y1) // 2)
        lienzo.create_rectangle(x1 + r, y1, x2 - r, y2, fill=color, outline="", tags=tags)
        lienzo.create_rectangle(x1, y1 + r, x2, y2 - r, fill=color, outline="", tags=tags)
        for x, izquierda in ((x1, 1), (x2 - r, 0)):
            for y, arriba in ((y1, 1), (y2 - r, 0)):
                lienzo.create_image(x, y, anchor="nw", tags=tags,
                                    image=self(d.esquina, r, izquierda, arriba, color))


class Ventana:
    ANCHO, ALTO = 560, 480
    COLUMNA = 620          # En una ventana grande, el contenido se queda centrado con este ancho.

    def __init__(self, carpeta, puerto=PUERTO):
        self.raiz = tk.Tk()
        self.raiz.withdraw()
        self.raiz.title("MyPrompter")
        self.raiz.configure(bg=d.FONDO)
        self.raiz.report_callback_exception = apuntar_error
        self.escala = self.raiz.winfo_fpixels("1i") / 96
        self.dibujo = Dibujos(self.raiz)
        self.letra = familia(self.raiz, "MyPrompter Roboto", "Segoe UI Semibold", "Roboto Medium", "Roboto", "Inter", "DejaVu Sans")
        self.fina = familia(self.raiz, "Segoe UI", "Roboto", "Inter", "DejaVu Sans")

        self.ajustes = Ajustes(APP / "ajustes.json" if carpeta == APP.parent else Path(carpeta) / "ajustes.json")
        self.conexion = Conexion(carpeta, self.ajustes, puerto, self.pedir_mostrar)
        self.hay_red = True
        try:
            self.conexion.arrancar()
            self.conexion.limpiar()
        except OSError:
            self.hay_red = False
        if self.hay_red and not self.conexion.emparejado:
            self.conexion.ensenar_codigo()

        self.guiones, self.pintado, self.mostrar_ya, self.leyendo = [], None, False, None
        self.lienzo = tk.Canvas(self.raiz, bg=d.FONDO, highlightthickness=0, bd=0)
        self.lienzo.pack(fill="both", expand=True)
        self.lista = tk.Canvas(self.lienzo, bg=d.FONDO, highlightthickness=0, bd=0)
        self.lienzo.bind("<Configure>", lambda e: self.pintar())
        for lienzo in (self.lienzo, self.lista):
            lienzo.bind("<MouseWheel>", lambda e: self.rodar(-1 if e.delta > 0 else 1))
            lienzo.bind("<Button-4>", lambda e: self.rodar(-1))
            lienzo.bind("<Button-5>", lambda e: self.rodar(1))

        ancho, alto = self.px(self.ANCHO), self.px(self.ALTO)
        x = (self.raiz.winfo_screenwidth() - ancho) // 2
        y = max(0, (self.raiz.winfo_screenheight() - alto) // 2 - self.px(20))
        self.raiz.geometry(f"{ancho}x{alto}+{x}+{y}")
        self.raiz.minsize(self.px(420), self.px(320))
        self.poner_icono()
        self.raiz.protocol("WM_DELETE_WINDOW", self.cerrar)
        self.raiz.deiconify()
        self.barra_oscura()
        self.vigilar()

    def px(self, valor):
        return round(valor * self.escala)

    def fuente(self, alto, fina=False):
        return (self.fina if fina else self.letra, -self.px(alto))

    def poner_icono(self):
        try:
            if WINDOWS:
                self.raiz.iconbitmap(default=str(APP / "myprompter.ico"))
            else:
                self.raiz.iconphoto(True, self.dibujo(d.logo))
        except tk.TclError:
            pass

    def barra_oscura(self):
        """La barra de arriba, oscura como el resto."""
        if WINDOWS:
            try:
                self.raiz.update_idletasks()
                marco = ctypes.windll.user32.GetParent(self.raiz.winfo_id())
                ctypes.windll.dwmapi.DwmSetWindowAttribute(marco, 20, ctypes.byref(ctypes.c_int(1)), 4)
            except Exception:
                pass

    def cerrar(self):
        self.conexion.parar()
        self.raiz.destroy()

    def pedir_mostrar(self):
        self.mostrar_ya = True  # Llega de otro hilo: lo hace «vigilar».

    # --- Lo que se ve ---

    def vigilar(self):
        """Mira la carpeta y el móvil, y repinta solo si algo ha cambiado."""
        if self.mostrar_ya:
            self.mostrar_ya = False
            if not self.leyendo:
                self.raiz.deiconify()
                self.raiz.lift()
                self.raiz.focus_force()
        if not self.leyendo:
            self.guiones = [g for g in guiones.listar(self.conexion.carpeta_guiones) if g["texto"]]
            self.pintar(solo_si_cambia=True)
        self.raiz.after(1000, self.vigilar)

    def estado(self):
        if not self.hay_red:
            return d.SIN_TIEMPO, "Sin conexión con el móvil"
        if self.conexion.codigo:
            codigo = self.conexion.codigo
            return d.ACENTO, f"Código para el móvil: {codigo[:3]} {codigo[3:]}"
        if self.conexion.conectado:
            return d.VERDE, "Móvil conectado"
        return d.SIN_TIEMPO, "Móvil sin conectar"

    def tocar_estado(self, _=None):
        """Enseña el código, para unir otro móvil, o lo quita."""
        if not self.hay_red:
            return
        if self.conexion.codigo and self.conexion.emparejado:
            self.conexion.quitar_codigo()
        elif not self.conexion.codigo:
            self.conexion.ensenar_codigo()
        self.pintar()

    def pintar(self, solo_si_cambia=False):
        ancho, alto = self.lienzo.winfo_width(), self.lienzo.winfo_height()
        ahora = (ancho, alto, self.estado(), [(g["archivo"], g["huella"]) for g in self.guiones])
        if ancho < 10 or (solo_si_cambia and ahora == self.pintado):
            return
        self.pintado = ahora
        px, lienzo = self.px, self.lienzo
        lienzo.delete("all")
        columna = min(ancho - px(40), px(self.COLUMNA))
        izq = (ancho - columna) // 2
        der, borde = izq + columna, px(20)
        medio = borde + px(17)
        lienzo.create_image(izq, borde, image=self.dibujo(d.logo, escala=self.escala * 34 / 72), anchor="nw")
        lienzo.create_text(izq + px(46), medio, text="MyPrompter", fill=d.TEXTO, font=self.fuente(20), anchor="w")

        lienzo.create_image(der - px(17), medio, tags="videos",
                            image=self.dibujo(d.carpeta, escala=self.escala * 34 / 44))
        lienzo.tag_bind("videos", "<Button-1>", lambda e: self.abrir_carpeta(self.conexion.carpeta_videos))
        self.mano(lienzo, "videos")
        color, texto = self.estado()
        letras = lienzo.create_text(der - px(46), medio, text=texto, fill=d.SUAVE,
                                    font=self.fuente(13, fina=True), anchor="e", tags="estado")
        lienzo.create_image(lienzo.bbox(letras)[0] - px(11), medio, tags="estado",
                            image=self.dibujo(d.punto, color, escala=self.escala * 8 / 12))
        lienzo.tag_bind("estado", "<Button-1>", self.tocar_estado)
        self.mano(lienzo, "estado")

        arriba, abajo = borde + px(54), alto - borde - px(40)
        self.dibujo.redondeado(lienzo, izq, abajo, der, abajo + px(40), px(12), d.ACENTO, "carpeta")
        lienzo.create_text(ancho // 2, abajo + px(20), text="Abrir la carpeta de guiones",
                           fill=d.SOBRE_ACENTO, font=self.fuente(14), tags="carpeta")
        lienzo.tag_bind("carpeta", "<Button-1>", lambda e: self.abrir_carpeta(self.conexion.carpeta_guiones))
        self.mano(lienzo, "carpeta")

        if self.guiones:
            hueco = abajo - px(14) - arriba
            self.lista.configure(width=columna, height=hueco)
            lienzo.create_window(izq, arriba, window=self.lista, anchor="nw", width=columna, height=hueco)
            self.pintar_lista(columna, hueco)
        else:
            centro = (arriba + abajo) // 2
            lienzo.create_image(ancho // 2, centro - px(20), image=self.dibujo(d.logo, escala=self.escala * 56 / 72))
            lienzo.create_text(ancho // 2, centro + px(32), text="Aún no tienes guiones",
                               fill=d.SUAVE, font=self.fuente(14, fina=True))

    def mano(self, lienzo, cual):
        lienzo.tag_bind(cual, "<Enter>", lambda e: lienzo.configure(cursor="hand2"))
        lienzo.tag_bind(cual, "<Leave>", lambda e: lienzo.configure(cursor=""))

    def pintar_lista(self, ancho, hueco):
        px, lista = self.px, self.lista
        donde = lista.canvasy(0)
        lista.delete("all")
        letra = tkfont.Font(self.raiz, font=self.fuente(15))
        for i, guion in enumerate(self.guiones):
            y = i * px(56)
            self.dibujo.redondeado(lista, 0, y, ancho, y + px(48), px(12), d.TARJETA)
            titulo = guion["titulo"]
            sitio = ancho - px(16 + 8 + 32 + 12)
            if letra.measure(titulo) > sitio:
                while titulo and letra.measure(titulo + "…") > sitio:
                    titulo = titulo[:-1]
                titulo = titulo.rstrip() + "…"
            lista.create_text(px(16), y + px(24), text=titulo, fill=d.TEXTO, font=letra, anchor="w")
            etiqueta = f"leer{i}"
            lista.create_image(ancho - px(24), y + px(24), tags=etiqueta,
                               image=self.dibujo(d.grabar_mini, escala=self.escala * 32 / 40))
            lista.tag_bind(etiqueta, "<Button-1>", lambda e, g=guion: self.leer(g))
            self.mano(lista, etiqueta)
        self.alto_lista = len(self.guiones) * px(56) - px(8)
        lista.configure(scrollregion=(0, 0, ancho, max(self.alto_lista, hueco)))
        lista.yview_moveto(donde / max(self.alto_lista, hueco))

    def rodar(self, hacia):
        if self.guiones and self.alto_lista > self.lista.winfo_height():
            self.lista.configure(yscrollincrement=self.px(24))
            self.lista.yview_scroll(hacia * 2, "units")

    def abrir_carpeta(self, cual):
        carpeta = str(cual)
        if WINDOWS:
            os.startfile(carpeta)
        else:
            subprocess.Popen(["xdg-open", carpeta])

    def leer(self, guion):
        if not self.leyendo:
            self.leyendo = Teleprompter(self, guion)
            self.raiz.withdraw()  # La lista no estorba mientras se lee.

    def al_volver(self):
        self.leyendo = None
        self.raiz.deiconify()
        self.raiz.focus_force()


class Teleprompter:
    """A pantalla completa, en horizontal y sin grabar. Cuenta y sube como el móvil."""

    GRABA = 2 + 1 / 3      # Cuando el 1 da el destello y arranca el reloj.
    SIN_CUENTA = 3.0       # Cuando se va el 1.
    AIRE = GRABA + 1.5     # Cuando empieza a subir el texto.

    def __init__(self, ventana, guion):
        self.ventana, self.guion = ventana, guion
        self.palabras = max(1, guiones.contar_palabras(guion["texto"]))
        self.limite = guiones.limite(guion["texto"])
        velocidad = ventana.ajustes.leer("velocidad", 0)
        self.velocidad = velocidad if velocidad in range(len(VELOCIDADES)) else 0
        self.fase, self.avance, self.segundos, self.antes = "parado", 0.0, 0.0, 0.0
        self.empezo, self.puesto, self.tarea, self.visto = 0.0, 0, None, {}

        self.tapa = tk.Toplevel(ventana.raiz, bg="#000000")
        self.tapa.title("MyPrompter")
        self.tapa.geometry(f"+{ventana.raiz.winfo_x()}+{ventana.raiz.winfo_y()}")
        self.tapa.attributes("-fullscreen", True)
        self.lienzo = tk.Canvas(self.tapa, bg="#000000", highlightthickness=0, bd=0)
        self.lienzo.pack(fill="both", expand=True)
        self.lienzo.bind("<Configure>", lambda e: self.colocar())
        self.tapa.bind("<space>", lambda e: self.pulsar())
        self.tapa.bind("<Escape>", lambda e: self.volver())
        self.tapa.protocol("WM_DELETE_WINDOW", self.volver)
        self.tapa.focus_force()
        self.pantalla_encendida(True)

    # --- Colocar ---

    def colocar(self):
        ancho, alto = self.lienzo.winfo_width(), self.lienzo.winfo_height()
        if ancho < 50 or alto < 50 or (ancho, alto) == getattr(self, "medidas", None):
            return
        self.medidas = ancho, alto
        lienzo = self.lienzo
        lienzo.delete("all")
        self.visto = {}
        # Medida del diseño: una pantalla de 1480 x 832.
        u = self.u = min(ancho / 1480, alto / 832)
        dibujo = self.ventana.dibujo
        letra = self.letra = tkfont.Font(self.tapa, family=self.ventana.letra, size=-round(76 * u))
        self.paso = round(letra.metrics("linespace") * 1.3)
        cuerpo = letra.metrics("ascent") + letra.metrics("descent")
        self.lineas = guiones.repartir(self.guion["texto"], letra.measure, ancho - 2 * 96 * u)
        self.tope = (len(self.lineas) - 1) * self.paso
        self.arriba = arriba = round(132 * u)
        for i, linea in enumerate(self.lineas):
            if linea:
                lienzo.create_text(ancho // 2, arriba + i * self.paso, text=linea, font=letra,
                                   fill=d.TEXTO, anchor="n", tags=("mueve", "texto"))
        lienzo.create_image(ancho // 2, arriba + self.tope + cuerpo + round(34 * u), anchor="n", tags="mueve",
                            image=dibujo(d.raya, escala=u * 2.2))
        self.puesto = 0
        # El texto se desvanece al llegar a los botones y, ya leído, antes del reloj.
        abajo, techo, alto_velo = alto - round(184 * u), round(92 * u), round(44 * u)
        self.velos = [tk.PhotoImage(master=self.tapa, data=d.velo(ancho, alto_velo, si)) for si in (True, False)]
        lienzo.create_image(0, abajo - alto_velo, image=self.velos[0], anchor="nw")
        lienzo.create_image(0, techo, image=self.velos[1], anchor="nw")
        lienzo.create_rectangle(0, abajo, ancho, alto + 2, fill="#000000", outline="")
        lienzo.create_rectangle(0, 0, ancho, techo, fill="#000000", outline="")
        # La marca mide lo que la letra: de lo más alto a lo más bajo.
        base = arriba + letra.metrics("ascent")
        lienzo.create_rectangle(round(56 * u), base - round(76 * .80 * u), round(56 * u) + round(14 * u),
                                base + round(76 * .24 * u), fill=d.ACENTO, outline="")

        # El reloj, arriba a la derecha.
        x, y, medio_alto = ancho - round(128 * u), round(56 * u), round(30 * u)
        dibujo.redondeado(lienzo, x - round(76 * u), y - medio_alto, x + round(76 * u), y + medio_alto,
                          medio_alto, d.TARJETA)
        self.punto = lienzo.create_image(x - round(44 * u), y)
        self.reloj = lienzo.create_text(x + round(16 * u), y, fill=d.TEXTO,
                                        font=(self.ventana.letra, -round(36 * u)))
        self.numero = lienzo.create_text(ancho // 2, round(alto * .43), text="",
                                         font=(self.ventana.letra, -round(250 * u)))

        medio, y = ancho // 2, alto - round(100 * u)
        self.boton = lienzo.create_image(medio, y, tags="boton")
        self.rapidez = lienzo.create_image(medio - round(165 * u), y, tags=("velocidad", "otros"))
        self.una = lienzo.create_text(medio - round(165 * u), y, text="1×", fill=d.TEXTO,
                                      font=(self.ventana.letra, -round(33 * u)), tags=("velocidad", "otros"))
        lienzo.create_image(medio + round(165 * u), y, image=dibujo(d.volver, escala=u * 1.62), tags=("volver", "otros"))
        for cual, que in (("boton", self.pulsar), ("velocidad", self.cambiar), ("volver", self.volver)):
            lienzo.tag_bind(cual, "<Button-1>", lambda e, que=que: que())
            self.ventana.mano(lienzo, cual)
        self.pintar()

    # --- Los botones ---

    @property
    def renglones(self):
        """Líneas que sube cada segundo."""
        return guiones.lineas_por_segundo(len(self.lineas), self.palabras) * VELOCIDADES[self.velocidad]

    @property
    def final(self):
        return self.tope + self.paso  # Un renglón más, para que dé tiempo a leer el último.

    def cambiar(self):
        if self.fase == "parado":
            self.velocidad = (self.velocidad + 1) % len(VELOCIDADES)
            self.ventana.ajustes.poner("velocidad", self.velocidad)
            self.pintar()

    def pulsar(self):
        if not hasattr(self, "lineas"):
            return
        if self.fase != "parado":
            self.parar()
            return
        self.antes = time.perf_counter()
        if 0 < self.avance < self.final:
            self.fase = "leyendo"  # Estaba parado a medias: sigue por donde iba.
        else:
            self.avance = self.segundos = 0.0
            self.fase, self.empezo = "cuenta", self.antes
        self.latir()

    def parar(self):
        if self.tarea:
            self.tapa.after_cancel(self.tarea)
            self.tarea = None
        if self.avance == 0:
            self.segundos = 0.0
        self.fase = "parado"
        self.pintar()

    def volver(self):
        self.parar()
        self.pantalla_encendida(False)
        self.tapa.destroy()
        self.ventana.al_volver()

    # --- El movimiento, siempre con el tiempo real ---

    def latir(self):
        ahora = time.perf_counter()
        if self.fase == "cuenta":
            self.pasado = ahora - self.empezo
            self.segundos = max(0.0, self.pasado - self.GRABA)
            if self.pasado >= self.AIRE:
                self.fase = "leyendo"
        elif self.fase == "leyendo":
            self.segundos += ahora - self.antes
            self.avance += (ahora - self.antes) * self.renglones * self.paso
            if self.avance >= self.final:
                self.avance = self.final
                self.parar()
                return
        self.antes = ahora
        self.pintar()
        self.tarea = self.tapa.after(8, self.latir)

    def poner(self, cosa, **como):
        """Cambia algo del lienzo solo si es distinto, para que el texto suba suave."""
        if self.visto.get(cosa) != como:
            self.visto[cosa] = como
            self.lienzo.itemconfigure(cosa, **como)

    def pintar(self):
        dibujo, u = self.ventana.dibujo, self.u
        sitio = -round(min(self.avance, self.tope))
        if sitio != self.puesto:
            self.lienzo.move("mueve", 0, sitio - self.puesto)
            self.puesto = sitio

        contando = self.fase == "cuenta" and self.pasado < self.SIN_CUENTA
        numero, color = "", d.TEXTO
        if contando:
            numero = "3" if self.pasado < 1 else "2" if self.pasado < 2 else "1"
            if self.pasado >= self.GRABA:  # Un destello rojo y otra vez blanco.
                color = d.mezclar(d.ROJO, d.TEXTO, (self.pasado - self.GRABA - .35) / .2)
        self.poner(self.numero, text=numero, fill=color)
        self.poner("texto", fill="#565656" if contando else d.TEXTO)

        self.poner(self.reloj, text=guiones.texto_reloj(self.segundos))
        pasado = self.limite and int(self.segundos) > self.limite
        tono = d.SIN_TIEMPO if not self.limite else d.ROJO if pasado else d.VERDE
        self.poner(self.punto, image=dibujo(d.punto, tono, escala=u * 1.8))

        en_marcha = self.fase != "parado"
        self.poner(self.boton, image=dibujo(d.parar if en_marcha else d.grabar, escala=u * 1.62))
        self.poner("otros", state="hidden" if en_marcha and not contando else "normal")
        self.tapa.configure(cursor="none" if en_marcha and not contando else "")
        factor = VELOCIDADES[self.velocidad]
        self.poner(self.una, text="1×" if factor == 1 else "")
        cual = dibujo(d.redondo, escala=u * 1.62) if factor == 1 else dibujo(d.velocimetro, factor > 1, escala=u * 1.62)
        self.poner(self.rapidez, image=cual)

    @staticmethod
    def pantalla_encendida(si):
        """Mientras se lee, Windows no apaga la pantalla. Además, afina el reloj del movimiento."""
        if not WINDOWS:
            return
        try:
            ctypes.windll.kernel32.SetThreadExecutionState(0x80000003 if si else 0x80000000)
            (ctypes.windll.winmm.timeBeginPeriod if si else ctypes.windll.winmm.timeEndPeriod)(1)
        except Exception:
            pass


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


if __name__ == "__main__":
    try:
        if not ya_abierto():
            Ventana(APP.parent).raiz.mainloop()
    except Exception:
        apuntar_error(*sys.exc_info())
        raise
