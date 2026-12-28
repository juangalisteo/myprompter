"""MyPrompter para PC · la conexión con el móvil, dentro del wifi de casa.

El móvil pregunta por UDP dónde está el PC y después habla con él por HTTP. La primera vez
tiene que decir el código que sale en la ventana; a cambio recibe una llave que ya no caduca.
El PC demuestra que es él firmando un reto con esa misma llave, así que el móvil no le manda
nada a otro equipo que se haga pasar por este.
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import hashlib
import hmac
import json
import re
import random
import secrets
import socket
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote

import guiones

PUERTO = 47811
FALLOS = 5
CONECTADO = 25  # Segundos sin noticias del móvil hasta darlo por desconectado.


class Ajustes:
    """Lo que se recuerda: la llave, la velocidad y los vídeos que ya han llegado."""

    def __init__(self, ruta):
        self.ruta = Path(ruta)
        self.cerrojo = threading.RLock()
        try:
            self.datos = json.loads(self.ruta.read_text("utf-8"))
        except (OSError, ValueError):
            self.datos = {}
        if not self.datos.get("llave"):
            self.poner("llave", secrets.token_hex(32))

    def leer(self, clave, defecto=None):
        with self.cerrojo:
            return self.datos.get(clave, defecto)

    def poner(self, clave, valor):
        with self.cerrojo:
            self.datos[clave] = valor
            nuevo = self.ruta.with_suffix(".nuevo")
            nuevo.write_text(json.dumps(self.datos, ensure_ascii=False, indent=1), "utf-8")
            nuevo.replace(self.ruta)


class Conexion:
    def __init__(self, raiz, ajustes, puerto=PUERTO, al_llamar=lambda: None):
        self.carpeta_guiones = Path(raiz) / "GUIONES"
        self.carpeta_videos = Path(raiz) / "VIDEOS"
        for carpeta in (self.carpeta_guiones, self.carpeta_videos):
            carpeta.mkdir(parents=True, exist_ok=True)
        self.ajustes = ajustes
        self.puerto = puerto
        self.al_llamar = al_llamar
        self.codigo = None
        self.fallos = 0
        self.ultima = 0.0
        self.recibiendo = 0
        self.cerrojo = threading.Lock()
        self.escribir = threading.Lock()
        self.web = self.udp = None

    # --- Estado, para la ventana ---

    @property
    def emparejado(self):
        return bool(self.ajustes.leer("emparejado"))

    @property
    def conectado(self):
        return time.monotonic() - self.ultima < CONECTADO if self.ultima else False

    def ensenar_codigo(self):
        """El código solo vale mientras está en pantalla."""
        self.fallos = 0
        self.codigo = f"{secrets.randbelow(1_000_000):06d}"
        return self.codigo

    def quitar_codigo(self):
        self.codigo = None

    # --- Marcha ---

    def arrancar(self):
        conexion = self

        class Servidor(ThreadingHTTPServer):
            daemon_threads = True
            # En Windows, esta opción dejaría que dos programas usaran el mismo puerto.
            allow_reuse_address = sys.platform != "win32"

            def handle_error(self, peticion, direccion):
                pass  # El móvil se ha ido a medias: no es un fallo del programa.

        class Respuesta(Peticion):
            pass

        Respuesta.conexion = conexion
        # En las pruebas, un puerto al azar: si Windows lo tiene reservado, se prueba con otro.
        for quedan in reversed(range(1 if self.puerto else 50)):
            puerto = self.puerto or random.randrange(20000, 45000)
            self.udp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            try:
                self.web = Servidor(("", puerto), Respuesta)
                self.udp.bind(("", puerto))
                break
            except OSError:
                self.udp.close()
                if self.web:
                    self.web.server_close()
                self.udp = self.web = None
                if not quedan:
                    raise
        self.puerto = self.web.server_address[1]
        threading.Thread(target=self.web.serve_forever, daemon=True).start()
        threading.Thread(target=self._escuchar, daemon=True).start()

    def parar(self):
        if self.udp:
            self.udp.close()
        if self.web:
            self.web.shutdown()
            self.web.server_close()

    def _escuchar(self):
        """Contesta al móvil que pregunta dónde está el PC."""
        while True:
            try:
                datos, quien = self.udp.recvfrom(1024)
            except ConnectionResetError:
                continue  # Windows avisa así de que el que preguntaba ya no está.
            except OSError:
                return
            try:
                pregunta = json.loads(datos)
                reto = pregunta["reto"] if pregunta["app"] == "MyPrompter" else None
            except (ValueError, KeyError, TypeError):
                continue
            if not isinstance(reto, str) or not 16 <= len(reto) <= 128:
                continue
            respuesta = dict(app="MyPrompter", puerto=self.puerto, prueba=self.firmar(reto))
            try:
                self.udp.sendto(json.dumps(respuesta).encode(), quien)
            except OSError:
                pass

    def firmar(self, reto):
        return hmac.new(self.ajustes.leer("llave").encode(), reto.encode(), hashlib.sha256).hexdigest()

    def emparejar(self, codigo):
        with self.cerrojo:
            if not self.codigo:
                return None
            if hmac.compare_digest(self.codigo.encode(), codigo.encode()):
                self.codigo = None
                self.ajustes.poner("emparejado", True)
                self.ultima = time.monotonic()
                return self.ajustes.leer("llave")
            self.fallos += 1
            if self.fallos >= FALLOS:
                self.ensenar_codigo()  # Demasiados intentos: ese código ya no vale.
            return None

    # --- Guiones: lo que se hace en el móvil, también aquí ---

    def lista(self):
        campos = ("archivo", "titulo", "texto", "huella", "creado", "hecho", "segundos")
        return [{c: g[c] for c in campos} for g in self.todos(completa=True)]

    def todos(self, completa=False):
        """Los guiones de la carpeta, con lo que se recuerda de cada uno: si está hecho y su tiempo."""
        with self.escribir:
            lista = guiones.listar(self.carpeta_guiones, completa)
            hechos = set(self.ajustes.leer("hechos", []))
            tiempos = self._cuadrar_tiempos(lista)
            for g in lista:
                g["hecho"] = g["archivo"] in hechos
                g["segundos"] = tiempos.get(g["archivo"], [guiones.MINUTO])[0]
                g["huella"] = guiones.resumir(g["texto"], g["segundos"])
            return lista

    def _hallar(self, archivo):
        return next((r for r in self.carpeta_guiones.glob("*")
                     if r.name == archivo and r.suffix.lower() == ".md"), None)

    def _huella(self, ruta):
        return guiones.resumir(guiones.separar(ruta)[1], self.tiempo(ruta.name))

    def guardar_guion(self, datos):
        """Uno nuevo, o uno cambiado. Si aquí también ha cambiado, no lo pisa: responde 409."""
        archivo, titulo, texto = (str(datos.get(c) or "") for c in ("archivo", "titulo", "texto"))
        if not titulo.strip() and not texto.strip():
            return 400, None
        with self.escribir:
            if archivo:
                ruta = self._hallar(archivo)
                if not ruta:
                    return 404, None
                if self._huella(ruta) != datos.get("huella"):
                    return 409, None
                ruta = ruta.with_name(guiones.cambiar(ruta, titulo, texto))
                self._renombrado(archivo, ruta.name)
                self._poner_tiempo(ruta, datos.get("segundos"))
            else:
                ruta = self.carpeta_guiones / guiones.guardar(self.carpeta_guiones, "", titulo, texto)
                self.poner_hechos({ruta.name: datos.get("hecho") is True})
                self._poner_tiempo(ruta, datos.get("segundos") or guiones.MINUTO)
            return 200, dict(archivo=ruta.name, titulo=ruta.stem, huella=self._huella(ruta))

    def escribir_guion(self, archivo, titulo, texto, segundos):
        """Desde la ventana de aquí. Si lo han borrado mientras se escribía, es uno nuevo."""
        with self.escribir:
            estaba = self._hallar(archivo) is not None
            nuevo = guiones.guardar(self.carpeta_guiones, archivo if estaba else "", titulo, texto)
            if not estaba:
                self.poner_hechos({nuevo: False})  # Uno nuevo empieza por grabar.
            self._renombrado(archivo, nuevo)
            self._poner_tiempo(self.carpeta_guiones / nuevo, segundos)
            return nuevo

    def _renombrado(self, antes, ahora):
        """Si estaba hecho o tenía su tiempo, los conserva con el nombre nuevo."""
        if not antes or antes == ahora:
            return
        if antes in self.ajustes.leer("hechos", []):
            self.poner_hechos({antes: False, ahora: True})
        tiempos = dict(self.ajustes.leer("tiempos", {}))
        if antes in tiempos:
            tiempos[ahora] = tiempos.pop(antes)
            self.ajustes.poner("tiempos", tiempos)

    # El tiempo de cada guion, si no es un minuto. Va con la huella de su texto, para
    # reconocerlo si le cambian el nombre al archivo desde Windows.

    def tiempo(self, archivo):
        return self.ajustes.leer("tiempos", {}).get(archivo, [guiones.MINUTO])[0]

    def _poner_tiempo(self, ruta, segundos):
        if type(segundos) is not int or not 0 < segundos < 6000:
            return  # Sin tiempo: se queda el que tenía.
        antes = self.ajustes.leer("tiempos", {})
        tiempos = {a: t for a, t in antes.items() if a != ruta.name}
        if segundos != guiones.MINUTO:
            tiempos[ruta.name] = [segundos, guiones.resumir(guiones.separar(ruta)[1])]
        if tiempos != antes:
            self.ajustes.poner("tiempos", tiempos)

    def poner_tiempo(self, ruta, segundos):
        with self.escribir:
            self._poner_tiempo(ruta, segundos)

    def olvidar_tiempo(self, archivo):
        self.ajustes.poner("tiempos", {a: t for a, t in self.ajustes.leer("tiempos", {}).items() if a != archivo})

    def _cuadrar_tiempos(self, lista):
        antes = self.ajustes.leer("tiempos", {})
        textos = {g["archivo"]: g["huella"] for g in lista}
        tiempos = {a: [t[0], textos.get(a, t[1])] for a, t in antes.items()}
        for archivo in [a for a in tiempos if a not in textos]:
            nuevo = next((a for a, h in textos.items() if h == tiempos[archivo][1] and a not in tiempos), None)
            if nuevo:
                tiempos[nuevo] = tiempos.pop(archivo)
        if tiempos != antes:
            self.ajustes.poner("tiempos", tiempos)
        return tiempos

    def quitar_encabezados(self):
        """Una sola vez: el título ya no va dentro del archivo, es su nombre."""
        if self.ajustes.leer("titulo_en_el_nombre"):
            return
        for ruta in list(self.carpeta_guiones.glob("*")):
            if ruta.suffix.lower() == ".md" and ruta.is_file():
                self._renombrado(ruta.name, guiones.quitar_encabezado(ruta))
        self.ajustes.poner("titulo_en_el_nombre", True)

    def eliminar_guion(self, datos):
        """A la papelera de Windows. Si ha cambiado aquí desde entonces, se queda."""
        with self.escribir:
            ruta = self._hallar(str(datos.get("archivo") or ""))
            if ruta:
                if self._huella(ruta) != datos.get("huella"):
                    return 409
                guiones.a_la_papelera(ruta)
                self.poner_hechos({ruta.name: False})
                self.olvidar_tiempo(ruta.name)
            return 200

    # --- Hechos ---

    def poner_hechos(self, cuales):
        """El móvil dice cuáles ha grabado ya. De los que no nombra, no se cambia nada."""
        with self.cerrojo:
            antes = set(self.ajustes.leer("hechos", []))
            ahora = (antes - cuales.keys()) | {archivo for archivo, si in cuales.items() if si is True}
            if ahora != antes:
                self.ajustes.poner("hechos", sorted(ahora))

    # --- Vídeos ---

    def videos(self):
        """Los que ya han llegado, aunque después se hayan movido a otra carpeta."""
        hay = {ruta.name for ruta in self.carpeta_videos.glob("*") if ruta.suffix.lower() == ".mp4"}
        return sorted(hay | set(self.ajustes.leer("videos", [])))

    def recibir(self, nombre, entrada, bytes_):
        destino = self.carpeta_videos / nombre
        medias = self.carpeta_videos / f"{nombre}.{secrets.token_hex(4)}.part"
        with self.cerrojo:
            self.recibiendo += 1
        try:
            with medias.open("wb") as salida:
                faltan = bytes_
                while faltan:
                    trozo = entrada.read(min(1 << 18, faltan))
                    if not trozo:
                        raise ConnectionError("El vídeo ha llegado a medias")
                    salida.write(trozo)
                    faltan -= len(trozo)
                    self.ultima = time.monotonic()
            with self.cerrojo:
                if not destino.exists():
                    medias.replace(destino)
                self.ajustes.poner("videos", sorted({*self.ajustes.leer("videos", []), nombre}))
        finally:
            medias.unlink(missing_ok=True)
            with self.cerrojo:
                self.recibiendo -= 1

    def limpiar(self):
        """Quita lo que se quedó a medias la última vez."""
        for resto in self.carpeta_videos.glob("*.mp4.*.part"):
            try:
                resto.unlink()
            except OSError:
                pass


NOMBRE = re.compile(r"[^\\/:*?\"<>|\x00-\x1f]{1,120}\.mp4")


class Peticion(BaseHTTPRequestHandler):
    conexion = None
    protocol_version = "HTTP/1.1"
    timeout = 30

    def log_message(self, *_):
        pass

    def responder(self, codigo, datos=None):
        cuerpo = json.dumps(datos if datos is not None else {}, ensure_ascii=False).encode()
        self.send_response(codigo)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(cuerpo)))
        if codigo >= 400:
            self.send_header("Connection", "close")
            self.close_connection = True
        self.end_headers()
        self.wfile.write(cuerpo)

    def permitido(self):
        dada = self.headers.get("Authorization", "")
        buena = "Bearer " + self.conexion.ajustes.leer("llave")
        if self.conexion.emparejado and hmac.compare_digest(dada.encode(), buena.encode()):
            self.conexion.ultima = time.monotonic()
            return True
        self.responder(401)
        return False

    def largo(self, maximo):
        try:
            valor = int(self.headers.get("Content-Length", ""))
        except ValueError:
            valor = -1
        if 0 <= valor <= maximo:
            return valor
        self.responder(400)
        return None

    def do_GET(self):
        if not self.permitido():
            return
        if self.path == "/guiones":
            try:
                self.responder(200, self.conexion.lista())
            except OSError:
                self.responder(503)
        elif self.path == "/videos":
            self.responder(200, self.conexion.videos())
        else:
            self.responder(404)

    def do_POST(self):
        if self.path in ("/hechos", "/guion", "/eliminar"):
            return self.sincronizar()
        largo = self.largo(200)
        if largo is None:
            return
        cuerpo = self.rfile.read(largo)
        if self.path == "/mostrar" and self.client_address[0] == "127.0.0.1":
            self.conexion.al_llamar()
            self.responder(200)
        elif self.path == "/emparejar":
            try:
                codigo = str(json.loads(cuerpo)["codigo"])
            except (ValueError, KeyError, TypeError):
                return self.responder(400)
            llave = self.conexion.emparejar(codigo)
            self.responder(200, dict(llave=llave)) if llave else self.responder(403)
        else:
            self.responder(404)

    def sincronizar(self):
        if not self.permitido():
            return
        largo = self.largo(1 << 20)
        if largo is None:
            return
        try:
            datos = json.loads(self.rfile.read(largo))
        except ValueError:
            datos = None
        if not isinstance(datos, dict):
            return self.responder(400)
        try:
            if self.path == "/hechos":
                # Si un móvil no lo ha grabado, puede haberlo grabado otro: eso no lo deshace.
                self.conexion.poner_hechos({a: True for a, si in datos.items() if si is True})
                self.responder(200)
            elif self.path == "/guion":
                self.responder(*self.conexion.guardar_guion(datos))
            else:
                self.responder(self.conexion.eliminar_guion(datos))
        except OSError:
            self.responder(500)

    def do_PUT(self):
        if not self.permitido():
            return
        nombre = unquote(self.path.removeprefix("/videos/"))
        if not self.path.startswith("/videos/") or not NOMBRE.fullmatch(nombre) or nombre.startswith("."):
            return self.responder(400)
        largo = self.largo(64 << 30)
        if largo is None:
            return
        if nombre in self.conexion.videos():
            self.close_connection = True
            return self.responder(200)
        try:
            self.conexion.recibir(nombre, self.rfile, largo)
        except OSError:
            self.close_connection = True
            return self.responder(500)
        self.responder(200)
