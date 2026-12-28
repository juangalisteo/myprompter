"""MyPrompter para PC · la ventana: una página que solo existe dentro de este ordenador.

Se abre con Edge, que viene con Windows, sin las barras del navegador y con su propio perfil
dentro de esta carpeta: no toca el navegador, el historial ni las contraseñas de nadie.
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import json
import os
import re
import subprocess
import sys
import threading
import time
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, unquote, urlsplit

import guiones

WINDOWS = sys.platform == "win32"
APP = Path(__file__).resolve().parent
PUERTOS = (*range(47821, 47830), 0)
AL_PRINCIPIO, AL_CERRAR = 120, 8  # Segundos sin ninguna ventana hasta apagar el programa.
TIPOS = {".html": "text/html; charset=utf-8", ".css": "text/css; charset=utf-8", ".js": "text/javascript; charset=utf-8",
         ".woff2": "font/woff2", ".ttf": "font/ttf", ".svg": "image/svg+xml", ".ico": "image/x-icon"}


def grabado(nombre):
    """Cuándo se grabó, que va en el nombre: MyPrompter_20261228_035710.mp4."""
    fecha = re.search(r"_(\d{8}_\d{6})\.mp4$", nombre, re.I)
    try:
        return time.mktime(time.strptime(fecha.group(1), "%Y%m%d_%H%M%S")) if fecha else None
    except (ValueError, OverflowError):
        return None


class Ventana:
    def __init__(self, conexion, hay_red=True):
        self.conexion, self.ajustes, self.hay_red = conexion, conexion.ajustes, hay_red
        self.cerrojo = threading.Lock()
        self.abiertas, self.vino, self.ultima = 0, False, time.monotonic()
        self.vez, self.eliminado = 0, None
        conexion.al_llamar = self.llamar

    # --- Marcha ---

    def arrancar(self):
        class Servidor(ThreadingHTTPServer):
            daemon_threads = True
            allow_reuse_address = not WINDOWS

            def handle_error(self, *_):
                pass  # La ventana se ha cerrado a medias.

        class Respuesta(Pagina):
            ventana = self

        for puerto in PUERTOS:
            try:
                self.web = Servidor(("127.0.0.1", puerto), Respuesta)
                break
            except OSError:
                continue
        self.sitio = f"127.0.0.1:{self.web.server_address[1]}"
        self.direccion = f"http://{self.sitio}/"
        threading.Thread(target=self.web.serve_forever, daemon=True).start()

    def parar(self):
        self.web.shutdown()
        self.web.server_close()

    def abrir(self):
        navegador = buscar_navegador()
        if not navegador:
            webbrowser.open(self.direccion)
            return
        perfil = self.ajustes.ruta.parent / "ventana"
        subprocess.Popen([navegador, f"--app={self.direccion}", f"--user-data-dir={perfil}", "--window-size=1440,920",
                          "--no-first-run", "--no-default-browser-check", "--disable-extensions", "--disable-sync",
                          "--disable-background-mode", "--disable-features=Translate", "--disk-cache-size=1048576"])

    def llamar(self):
        """Han vuelto a pulsar el icono: si no hay ninguna ventana, se abre otra."""
        with self.cerrojo:
            hay = self.abiertas
        if not hay:
            self.abrir()

    def entra(self):
        with self.cerrojo:
            self.abiertas, self.vino = self.abiertas + 1, True

    def sale(self):
        with self.cerrojo:
            self.abiertas, self.ultima = self.abiertas - 1, time.monotonic()

    def nadie(self):
        """Ya no queda ninguna ventana, ni un vídeo a medio llegar."""
        with self.cerrojo:
            espera = AL_CERRAR if self.vino else AL_PRINCIPIO
            return not self.abiertas and not self.conexion.recibiendo and time.monotonic() - self.ultima > espera

    # --- Lo que se enseña ---

    def estado(self):
        c = self.conexion
        movil = "sin red" if not self.hay_red else "si" if c.conectado else "no"
        videos = []
        for ruta in c.carpeta_videos.glob("*"):
            try:
                if ruta.suffix.lower() == ".mp4":
                    datos = ruta.stat()
                    videos.append(dict(archivo=ruta.name, fecha=grabado(ruta.name) or datos.st_mtime, bytes=datos.st_size))
            except OSError:
                pass
        return dict(movil=movil, codigo=c.codigo, velocidad=self.ajustes.leer("velocidad", 0), guiones=c.todos(), videos=sorted(videos, key=lambda v: v["fecha"]))

    # --- Eliminar, con vuelta atrás ---

    def eliminar(self, ruta):
        """Lo manda a la papelera de Windows. Un guion se puede además deshacer desde la ventana."""
        es_guion = ruta.suffix.lower() == ".md"
        hechos = self.ajustes.leer("hechos", [])
        copia = (ruta, ruta.read_bytes(), ruta.stat().st_mtime, ruta.name in hechos,
                 self.conexion.tiempo(ruta.name)) if es_guion else None
        guiones.a_la_papelera(ruta)
        if not es_guion:
            return {}
        self.conexion.poner_hechos({ruta.name: False})
        self.conexion.olvidar_tiempo(ruta.name)
        with self.cerrojo:
            self.vez += 1
            self.eliminado = (self.vez, copia)
            return dict(cual=self.vez)

    def deshacer(self, cual):
        with self.cerrojo:
            if not self.eliminado or self.eliminado[0] != cual:
                return False
            ruta, contenido, fecha, hecho, segundos = self.eliminado[1]
            self.eliminado = None
        if ruta.exists():
            return False  # Entretanto se ha guardado otro con ese nombre.
        ruta.write_bytes(contenido)
        os.utime(ruta, (fecha, fecha))
        self.conexion.poner_hechos({ruta.name: hecho})
        self.conexion.poner_tiempo(ruta, segundos)
        return True

    def tocar_movil(self):
        """Enseña el código, para unir otro móvil, o lo quita."""
        c = self.conexion
        if c.codigo and c.emparejado:
            c.quitar_codigo()
        elif self.hay_red and not c.codigo:
            c.ensenar_codigo()


class Pagina(BaseHTTPRequestHandler):
    ventana = None
    protocol_version = "HTTP/1.1"

    def log_message(self, *_):
        pass

    def de_casa(self):
        """Solo contesta a su propia página, no a otra web que esté abierta en el navegador."""
        propia = self.headers.get("Host") == self.ventana.sitio
        origen = self.headers.get("Origin")
        if self.command == "POST":
            propia = propia and origen == f"http://{self.ventana.sitio}"
        if propia and self.headers.get("Sec-Fetch-Site", "none") in ("none", "same-origin"):
            return True
        self.responder(403)
        return False

    def responder(self, codigo, datos=None):
        self.cabeceras(codigo, "application/json; charset=utf-8",
                       cuerpo := json.dumps(datos if datos is not None else {}, ensure_ascii=False).encode())
        self.wfile.write(cuerpo)

    def cabeceras(self, codigo, tipo, cuerpo=None, **otras):
        self.send_response(codigo)
        self.send_header("Content-Type", tipo)
        if cuerpo is not None:
            self.send_header("Content-Length", str(len(cuerpo)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        for nombre, valor in otras.items():
            self.send_header(nombre.replace("_", "-"), valor)
        if codigo >= 400:
            self.send_header("Connection", "close")
            self.close_connection = True
        self.end_headers()

    def guion(self, archivo):
        """La ruta de un guion que ya está en la carpeta; si no, nada."""
        carpeta = self.ventana.conexion.carpeta_guiones
        return next((r for r in carpeta.glob("*") if r.name == archivo and r.suffix.lower() == ".md"), None)

    def video_de(self, archivo):
        carpeta = self.ventana.conexion.carpeta_videos
        return next((r for r in carpeta.glob("*") if r.name == archivo and r.suffix.lower() == ".mp4"), None)

    def do_GET(self):
        if not self.de_casa():
            return
        partes = urlsplit(self.path)
        ruta = unquote(partes.path)
        if ruta == "/vivo":
            self.contar()
        elif ruta == "/guion":
            datos = parse_qs(partes.query)
            hallado = self.guion(datos.get("archivo", [""])[0])
            if not hallado:
                return self.responder(404)
            titulo, texto = guiones.separar(hallado) if "limpio" in datos else guiones.leer(hallado)
            self.responder(200, dict(titulo=titulo, texto=texto, segundos=self.ventana.conexion.tiempo(hallado.name)))
        elif ruta.startswith("/video/"):
            self.video(ruta.removeprefix("/video/"))
        else:
            nombre = "index.html" if ruta == "/" else ruta[1:]
            hallado = next((r for r in (APP / "web").iterdir() if r.name == nombre and r.suffix in TIPOS), None)
            if not hallado:
                return self.responder(404)
            cuerpo = hallado.read_bytes()
            self.cabeceras(200, TIPOS[hallado.suffix], cuerpo, Content_Security_Policy="default-src 'self'; "
                           "style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-ancestors 'none'")
            self.wfile.write(cuerpo)

    def contar(self):
        """Avisa a la página cada vez que cambia algo. De paso, dice cuántas ventanas hay."""
        self.close_connection = True
        self.cabeceras(200, "text/event-stream; charset=utf-8", Connection="close")
        self.ventana.entra()
        antes = None
        try:
            while True:
                ahora = json.dumps(self.ventana.estado(), ensure_ascii=False)
                self.wfile.write((f"data: {ahora}\n\n" if ahora != antes else ": sigo\n\n").encode())
                self.wfile.flush()
                antes = ahora
                time.sleep(.7)
        except OSError:
            pass
        finally:
            self.ventana.sale()

    def video(self, nombre):
        hallado = self.video_de(nombre)
        if not hallado:
            return self.responder(404)
        with hallado.open("rb") as entrada:
            total = os.fstat(entrada.fileno()).st_size
            trozo = re.fullmatch(r"bytes=(\d*)-(\d*)", self.headers.get("Range", ""))
            desde, hasta = 0, total - 1
            if trozo and trozo.group(1):
                desde = int(trozo.group(1))
                hasta = min(int(trozo.group(2) or hasta), hasta)
            elif trozo and trozo.group(2):
                desde = max(0, total - int(trozo.group(2)))
            if trozo and desde > hasta:
                return self.cabeceras(416, "video/mp4", b"", Content_Range=f"bytes */{total}")
            otras = dict(Accept_Ranges="bytes", Content_Length=str(hasta - desde + 1))
            if trozo:
                otras["Content_Range"] = f"bytes {desde}-{hasta}/{total}"
            self.cabeceras(206 if trozo else 200, "video/mp4", **otras)
            entrada.seek(desde)
            faltan = hasta - desde + 1
            while faltan and (datos := entrada.read(min(1 << 18, faltan))):
                self.wfile.write(datos)
                faltan -= len(datos)

    def do_POST(self):
        if not self.de_casa():
            return
        try:
            largo = int(self.headers.get("Content-Length", ""))
            datos = json.loads(self.rfile.read(largo)) if 0 < largo <= 4_000_000 else None
        except ValueError:
            datos = None
        if not isinstance(datos, dict):
            return self.responder(400)
        ventana, conexion = self.ventana, self.ventana.conexion
        try:
            if self.path == "/guion":
                archivo, titulo, texto = (str(datos.get(c) or "") for c in ("archivo", "titulo", "texto"))
                if not texto.strip():
                    return self.responder(400)
                nuevo = conexion.escribir_guion(archivo, titulo, texto, datos.get("segundos"))
                self.responder(200, dict(archivo=nuevo, titulo=nuevo[:-3]))
            elif self.path == "/soltar":
                nombre = str(datos.get("nombre", ""))
                if not nombre.lower().endswith(".md"):
                    return self.responder(400)
                destino = guiones.nombre_libre(conexion.carpeta_guiones, nombre[:-3])
                destino.write_text(str(datos.get("contenido", "")), "utf-8")
                self.responder(200, dict(archivo=destino.name))
            elif self.path == "/eliminar":
                hallado = self.guion(str(datos.get("archivo", ""))) or self.video_de(str(datos.get("archivo", "")))
                if not hallado:
                    return self.responder(404)
                self.responder(200, ventana.eliminar(hallado))
            elif self.path == "/deshacer":
                self.responder(200 if ventana.deshacer(datos.get("cual")) else 404)
            elif self.path == "/carpeta":
                abrir_carpeta({"guiones": conexion.carpeta_guiones, "videos": conexion.carpeta_videos}
                              .get(datos.get("cual"), conexion.carpeta_guiones.parent))
                self.responder(200)
            elif self.path == "/movil":
                ventana.tocar_movil()
                self.responder(200)
            elif self.path == "/velocidad" and datos.get("cual") in (0, 1, 2):
                ventana.ajustes.poner("velocidad", datos["cual"])
                self.responder(200)
            else:
                self.responder(404)
        except OSError:
            self.responder(500)


# --- Windows ---

def buscar_navegador():
    if not WINDOWS:
        return None
    casas = [os.environ.get(c) for c in ("ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA")]
    for cual in (r"Microsoft\Edge\Application\msedge.exe", r"Google\Chrome\Application\chrome.exe"):
        for casa in casas:
            if casa and (ruta := Path(casa) / cual).is_file():
                return str(ruta)
    return None


def abrir_carpeta(carpeta):
    if WINDOWS:
        antes = {cual for cual, _ in buscar_ventanas("CabinetWClass")}
        os.startfile(str(carpeta))
        threading.Thread(target=traer_carpeta, args=(carpeta.name, antes), daemon=True).start()
    else:
        subprocess.Popen(["xdg-open", str(carpeta)])


def traer_carpeta(nombre, antes):
    """Windows la deja detrás, porque quien la abre no es la ventana en la que se ha pulsado."""
    for _ in range(50):
        time.sleep(.1)
        ahora = buscar_ventanas("CabinetWClass")
        nuevas = [cual for cual, _ in ahora if cual not in antes]
        # Si ya estaba abierta, no sale una nueva: es la que lleva su nombre.
        cuales = nuevas or [cual for cual, titulo in ahora if titulo.startswith(nombre)]
        if cuales:
            poner_delante(cuales[0])
            return


# El título de la página, que no se ve: la barra de la ventana se queda limpia.
SIN_TITULO = "\u200e"
MARCA = "MyPrompter.Ventana"


def buscar_ventanas(clase):
    """Las ventanas a la vista de esa clase, con su título."""
    import ctypes
    from ctypes import wintypes as w

    user = ctypes.WinDLL("user32")
    mirar = ctypes.WINFUNCTYPE(w.BOOL, w.HWND, w.LPARAM)
    user.EnumWindows.argtypes = [mirar, w.LPARAM]
    user.GetWindowTextW.argtypes = user.GetClassNameW.argtypes = [w.HWND, w.LPWSTR, ctypes.c_int]
    user.IsWindowVisible.argtypes = [w.HWND]
    halladas, texto = [], ctypes.create_unicode_buffer(256)

    def cada_una(cual, _):
        if user.IsWindowVisible(cual) and user.GetClassNameW(cual, texto, 256) and texto.value == clase:
            user.GetWindowTextW(cual, texto, 256)
            halladas.append((cual, texto.value))
        return True

    user.EnumWindows(mirar(cada_una), 0)
    return halladas


def ventanas_de_windows():
    """Las ventanas de MyPrompter que hay abiertas: por su nombre o, si Edge se lo cambia, por su marca."""
    import ctypes
    from ctypes import wintypes as w

    user = ctypes.WinDLL("user32")
    user.GetPropW.argtypes, user.GetPropW.restype = [w.HWND, w.LPCWSTR], w.HANDLE
    return [cual for cual, titulo in buscar_ventanas("Chrome_WidgetWin_1")
            if titulo in ("MyPrompter", SIN_TITULO) or user.GetPropW(cual, MARCA)]


def poner_delante(cual):
    """La pone la primera. Dice si lo ha conseguido."""
    import ctypes
    from ctypes import wintypes as w

    user = ctypes.WinDLL("user32")
    user.IsIconic.argtypes = user.SetForegroundWindow.argtypes = user.BringWindowToTop.argtypes = [w.HWND]
    user.ShowWindow.argtypes = [w.HWND, ctypes.c_int]
    user.GetForegroundWindow.restype = w.HWND
    user.keybd_event.argtypes = [w.BYTE, w.BYTE, w.DWORD, ctypes.c_size_t]
    if user.IsIconic(cual):
        user.ShowWindow(cual, 9)
    for _ in range(5):
        # Windows solo se lo permite al último que ha tocado el teclado: una tecla que no existe.
        user.keybd_event(0xE8, 0, 0, 0)
        user.keybd_event(0xE8, 0, 2, 0)
        user.SetForegroundWindow(cual)
        user.BringWindowToTop(cual)
        time.sleep(.1)
        if user.GetForegroundWindow() == cual:
            return True
    return False


def al_frente():
    """Trae delante la ventana que ya estaba abierta."""
    if WINDOWS:
        for cual in ventanas_de_windows()[:1]:
            poner_delante(cual)


def cuidar_icono():
    """El icono y el nombre de la barra de tareas: los de la página van vacíos."""
    if not WINDOWS:
        return
    try:
        import ctypes
        from ctypes import wintypes as w

        user = ctypes.WinDLL("user32")
        user.LoadImageW.argtypes = [w.HINSTANCE, w.LPCWSTR, w.UINT, ctypes.c_int, ctypes.c_int, w.UINT]
        user.LoadImageW.restype = w.HANDLE
        user.SetPropW.argtypes = [w.HWND, w.LPCWSTR, w.HANDLE]
        user.SendMessageTimeoutW.argtypes = [w.HWND, w.UINT, w.WPARAM, w.LPARAM, w.UINT, w.UINT,
                                             ctypes.POINTER(ctypes.c_size_t)]
        iconos = [(cual, user.LoadImageW(None, str(APP / "myprompter.ico"), 1, lado, lado, 0x10))
                  for cual, lado in ((1, 48), (0, 24))]
        nombre = ctypes.cast(ctypes.create_unicode_buffer("MyPrompter"), ctypes.c_void_p).value
        while True:
            for ventana in ventanas_de_windows():
                user.SetPropW(ventana, MARCA, 1)
                user.SendMessageTimeoutW(ventana, 0x0C, 0, nombre, 2, 500, ctypes.byref(ctypes.c_size_t()))
                for cual, icono in iconos:
                    ahora = ctypes.c_size_t()
                    user.SendMessageTimeoutW(ventana, 0x7F, cual, 0, 2, 500, ctypes.byref(ahora))
                    if icono and ahora.value != icono:
                        user.SendMessageTimeoutW(ventana, 0x80, cual, icono, 2, 500, ctypes.byref(ahora))
            time.sleep(1.5)
    except Exception:
        pass  # Sin esto, el programa funciona igual, con el icono normal.
