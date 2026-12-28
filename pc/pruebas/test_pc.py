"""Pruebas del programa del PC. Se pasan con: python pc/pruebas/test_pc.py"""
import http.client
import json
import os
import socket
import sys
import tempfile
import time
import unittest
from pathlib import Path
from urllib.parse import quote

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "APP"))
import guiones
import servidor
from servidor import Ajustes, Conexion
from ventana import Ventana


class Guiones(unittest.TestCase):
    def test_titulo_y_texto(self):
        # El título es siempre el nombre del archivo; un encabezado al principio sobra.
        casos = {
            "Hola.": "Hola.",
            "# Otro nombre\n\nHola.\nAdiós.": "Hola.\nAdiós.",
            "#Pegado\r\nHola.": "Hola.",
            "# Solo": "",
            "## Apartado\nHola.": "Apartado\nHola.",
            "#uno y #dos\nHola.": "#uno y #dos\nHola.",
        }
        with tempfile.TemporaryDirectory() as sitio:
            ruta = Path(sitio) / "Prueba - copia.md"
            for dentro, texto in casos.items():
                ruta.write_text(dentro, "utf-8")
                self.assertEqual(guiones.separar(ruta), ("Prueba - copia", texto))

    def test_un_texto_que_empieza_por_almohadilla(self):
        with tempfile.TemporaryDirectory() as sitio:
            sitio = Path(sitio)
            for texto in ("#hashtag\nHola", "# Uno\nHola"):
                guiones.guardar(sitio, "", "a", texto)
                self.assertEqual(guiones.leer(sitio / "a.md"), ("a", texto))
                self.assertEqual(guiones.separar(sitio / "a.md"), ("a", texto))
                (sitio / "a.md").unlink()

    def test_quitar_lo_de_antes(self):
        with tempfile.TemporaryDirectory() as sitio:
            raiz = Path(sitio)
            pc = Conexion(raiz, Ajustes(raiz / "ajustes.json"), puerto=0)
            dentro = {"MyPrompter.md": "# #MyPrompter\n\nHola **ya**\n", "Prueba - copia.md": "# Prueba1\n\nUno\n\nDos\n",
                      "Doble.md": "# Doble\n\n# Otro\nUno\n", "Sin.md": "Tal cual\r\n"}
            for nombre, texto in dentro.items():
                (pc.carpeta_guiones / nombre).write_bytes(texto.encode())
                os.utime(pc.carpeta_guiones / nombre, (1e9, 1e9))
            pc.poner_hechos({"MyPrompter.md": True, "Prueba - copia.md": True})
            pc.quitar_encabezados()
            quedan = lambda: {r.name: r.read_bytes().decode() for r in pc.carpeta_guiones.iterdir()}
            esperado = {"#MyPrompter.md": "Hola **ya**\n", "Prueba - copia.md": "Uno\n\nDos\n",
                        "Doble.md": "\\# Otro\nUno\n", "Sin.md": "Tal cual\r\n"}
            normal = lambda d: {n: t.replace("\r\n", "\n") for n, t in d.items()}
            self.assertEqual(normal(quedan()), normal(esperado))
            self.assertEqual({r.stat().st_mtime for r in pc.carpeta_guiones.iterdir()}, {1e9})
            self.assertEqual(sorted(pc.ajustes.leer("hechos")), ["#MyPrompter.md", "Prueba - copia.md"])
            self.assertEqual(pc.lista()[0]["titulo"], "#MyPrompter")
            pc.ajustes.poner("titulo_en_el_nombre", False)  # Aunque se repita, no quita nada más.
            pc.quitar_encabezados()
            self.assertEqual(normal(quedan()), normal(esperado))

    def test_marcas_fuera(self):
        casos = {
            "**Negrita** y *cursiva* y _otra_": "Negrita y cursiva y otra",
            "- Uno\n- Dos": "Uno\nDos",
            "> Cita": "Cita",
            "[Mi web](https://x.es)": "Mi web",
            "Uno\n\n---\n\nDos": "Uno\n\nDos",
            "mi_archivo_nuevo y 2 * 3 * 4": "mi_archivo_nuevo y 2 * 3 * 4",
            "5 - 3 = 2": "5 - 3 = 2",
            "¿Sí? ¡No! #hashtag @yo": "¿Sí? ¡No! #hashtag @yo",
            "1. Primero": "1. Primero",
        }
        for antes, despues in casos.items():
            self.assertEqual(guiones.limpiar(antes), despues)

    def test_carpeta(self):
        with tempfile.TemporaryDirectory() as sitio:
            sitio = Path(sitio)
            (sitio / "a.md").write_bytes("# Ñu\nAño".encode("cp1252"))
            (sitio / "b.MD").write_bytes(b"\xef\xbb\xbf# Be\nTexto")
            (sitio / "c.txt").write_text("No es un guion")
            self.assertEqual({g["titulo"] for g in guiones.listar(sitio)}, {"a", "b"})
            self.assertEqual({g["texto"] for g in guiones.listar(sitio)}, {"Año", "Texto"})

    def test_guardar(self):
        with tempfile.TemporaryDirectory() as sitio:
            sitio = Path(sitio)
            self.assertEqual(guiones.guardar(sitio, "", "¿Qué/ha: dicho?", "Hola **ya**"), "¿Qué ha dicho.md")
            self.assertEqual(guiones.leer(sitio / "¿Qué ha dicho.md"), ("¿Qué ha dicho", "Hola **ya**"))
            self.assertEqual(guiones.guardar(sitio, "", "¿Qué/ha: dicho?", "Otro"), "¿Qué ha dicho 2.md")
            self.assertEqual(guiones.guardar(sitio, "¿Qué ha dicho.md", "Nuevo", "Hola"), "Nuevo.md")
            self.assertEqual(guiones.leer(sitio / "Nuevo.md"), ("Nuevo", "Hola"))
            self.assertFalse((sitio / "¿Qué ha dicho.md").exists())
            # No puede haber dos iguales, y si ya tiene el suyo se queda con él.
            self.assertEqual(guiones.guardar(sitio, "¿Qué ha dicho 2.md", "Nuevo", "Otro"), "Nuevo 2.md")
            self.assertEqual(guiones.guardar(sitio, "Nuevo 2.md", "Nuevo", "Otro"), "Nuevo 2.md")
            self.assertEqual(guiones.guardar(sitio, "Nuevo 2.md", "nuevo 2", "Otro"), "nuevo 2.md")
            self.assertEqual(guiones.leer(sitio / "Nuevo.md"), ("Nuevo", "Hola"))
            self.assertEqual(guiones.guardar(sitio, "", "", "Uno dos tres cuatro cinco seis"), "Uno dos tres cuatro cinco.md")
            self.assertEqual(guiones.nombre_libre(sitio, "CON").name, "CON guion.md")
            self.assertEqual(guiones.nombre_libre(sitio, "../a").parent, sitio)
            self.assertEqual(guiones.nombre_libre(sitio, "#MyPrompter").name, "#MyPrompter.md")
            self.assertEqual(guiones.nombre_libre(sitio, "???").name, "Guion.md")


class LaVentana(unittest.TestCase):
    def setUp(self):
        self.sitio = tempfile.TemporaryDirectory()
        raiz = Path(self.sitio.name)
        self.pc = Conexion(raiz, Ajustes(raiz / "ajustes.json"), puerto=0)
        self.ventana = Ventana(self.pc)
        self.ventana.arrancar()
        (raiz / "VIDEOS" / "a b.mp4").write_bytes(bytes(range(100)))

    def tearDown(self):
        self.ventana.parar()
        self.sitio.cleanup()

    def pedir(self, forma, ruta, datos=None, **cabeceras):
        c = http.client.HTTPConnection(self.ventana.sitio, timeout=5)
        c.request(forma, ruta, datos and json.dumps(datos), {n.replace("_", "-"): v for n, v in cabeceras.items()})
        r = c.getresponse()
        cuerpo = r.read()
        c.close()
        return r.status, cuerpo

    def test_solo_contesta_a_su_pagina(self):
        self.assertEqual(self.pedir("GET", "/")[0], 200)
        self.assertEqual(self.pedir("GET", "/", Host="malo.com")[0], 403)
        self.assertEqual(self.pedir("GET", "/", Sec_Fetch_Site="cross-site")[0], 403)
        guion = dict(titulo="Uno", texto="Hola")
        self.assertEqual(self.pedir("POST", "/guion", guion)[0], 403)
        self.assertEqual(self.pedir("POST", "/guion", guion, Origin="http://malo.com")[0], 403)
        self.assertEqual(self.pedir("POST", "/guion", guion, Origin="http://" + self.ventana.sitio)[0], 200)

    def test_no_se_sale_de_la_carpeta(self):
        for ruta in ("/..%2Fajustes.json", "/guion?archivo=..%2Fajustes.json", "/video/..%2Fajustes.json", "/ajustes.json"):
            self.assertEqual(self.pedir("GET", ruta)[0], 404, ruta)
        malo = dict(archivo="../a.md", titulo="a", texto="a")
        self.assertEqual(self.pedir("POST", "/guion", malo, Origin="http://" + self.ventana.sitio)[0], 200)
        self.assertEqual([r.name for r in self.pc.carpeta_guiones.iterdir()], ["a.md"])
        self.assertFalse((self.pc.carpeta_guiones.parent / "a.md").exists())

    def mandar(self, ruta, **datos):
        codigo, cuerpo = self.pedir("POST", ruta, datos, Origin="http://" + self.ventana.sitio)
        return codigo, json.loads(cuerpo)

    def test_eliminar_y_deshacer(self):
        ruta = self.pc.carpeta_guiones / "uno.md"
        ruta.write_bytes("# Uno\r\nHola ñ".encode("cp1252"))
        antes, fecha = ruta.read_bytes(), ruta.stat().st_mtime
        self.pc.poner_hechos({"uno.md": True})
        self.assertTrue(self.ventana.estado()["guiones"][0]["hecho"])
        codigo, datos = self.mandar("/eliminar", archivo="uno.md")
        self.assertEqual((codigo, ruta.exists()), (200, False))
        self.assertEqual(self.mandar("/eliminar", archivo="uno.md")[0], 404)
        self.assertEqual(self.mandar("/deshacer", cual=datos["cual"] + 1)[0], 404)
        self.assertEqual(self.mandar("/deshacer", cual=datos["cual"])[0], 200)
        self.assertEqual((ruta.read_bytes(), round(ruta.stat().st_mtime, 2)), (antes, round(fecha, 2)))
        self.assertTrue(self.ventana.estado()["guiones"][0]["hecho"])
        self.assertEqual(self.mandar("/deshacer", cual=datos["cual"])[0], 404)  # Solo una vez.

    def test_cambiar_el_titulo_cambia_el_archivo(self):
        uno = self.mandar("/guion", titulo="¿Uno?", texto="Hola")[1]
        self.assertEqual(uno, dict(archivo="¿Uno.md", titulo="¿Uno"))
        self.pc.poner_hechos({"¿Uno.md": True})
        dos = self.mandar("/guion", archivo="¿Uno.md", titulo="Dos", texto="Hola")[1]
        self.assertEqual(dos, dict(archivo="Dos.md", titulo="Dos"))
        self.assertEqual([(g["archivo"], g["hecho"]) for g in self.pc.lista()], [("Dos.md", True)])

    def test_el_tiempo(self):
        ver = lambda: [(g["archivo"], g["segundos"]) for g in self.pc.lista()]
        self.mandar("/guion", titulo="Uno", texto="Hola")
        self.assertEqual(ver(), [("Uno.md", 60)])
        huella = self.pc.lista()[0]["huella"]
        self.mandar("/guion", archivo="Uno.md", titulo="Dos", texto="Hola", segundos=90)
        self.assertEqual(ver(), [("Dos.md", 90)])
        self.assertNotEqual(self.pc.lista()[0]["huella"], huella)  # Así se entera el móvil.
        self.assertEqual(json.loads(self.pedir("GET", "/guion?archivo=Dos.md")[1])["segundos"], 90)
        # Aunque se cambie el texto o el nombre desde Windows, y al deshacer.
        ruta = self.pc.carpeta_guiones / "Dos.md"
        ruta.write_text("Adiós", "utf-8")
        self.assertEqual(ver(), [("Dos.md", 90)])
        ruta.rename(ruta.with_name("Tres.md"))
        self.assertEqual(ver(), [("Tres.md", 90)])
        cual = self.mandar("/eliminar", archivo="Tres.md")[1]["cual"]
        self.assertEqual(self.pc.ajustes.leer("tiempos"), {})
        self.mandar("/deshacer", cual=cual)
        self.assertEqual(ver(), [("Tres.md", 90)])
        for malo in (0, -5, 6000, "90", True, None):
            self.mandar("/guion", archivo="Tres.md", titulo="Tres", texto="Adiós", segundos=malo)
        self.assertEqual(ver(), [("Tres.md", 90)])
        self.mandar("/guion", archivo="Tres.md", titulo="Tres", texto="Adiós", segundos=60)
        self.assertEqual((ver(), self.pc.ajustes.leer("tiempos")), ([("Tres.md", 60)], {}))

    def test_deshacer_no_pisa_otro_guion(self):
        ruta = self.pc.carpeta_guiones / "uno.md"
        ruta.write_text("Viejo", "utf-8")
        cual = self.mandar("/eliminar", archivo="uno.md")[1]["cual"]
        ruta.write_text("Nuevo", "utf-8")
        self.assertEqual(self.mandar("/deshacer", cual=cual)[0], 404)
        self.assertEqual(ruta.read_text("utf-8"), "Nuevo")

    def test_eliminar_solo_lo_suyo(self):
        for malo in ("../ajustes.json", "ajustes.json", "", "..", "C:\\a.md"):
            self.assertEqual(self.mandar("/eliminar", archivo=malo)[0], 404, malo)
        self.assertTrue(self.pc.ajustes.ruta.exists())
        self.pc.ajustes.poner("videos", ["a b.mp4"])
        self.assertEqual(self.mandar("/eliminar", archivo="a b.mp4")[0], 200)
        self.assertFalse((self.pc.carpeta_videos / "a b.mp4").exists())
        self.assertIn("a b.mp4", self.pc.videos())  # El móvil no lo vuelve a mandar.

    def test_video_a_trozos(self):
        todo = bytes(range(100))
        self.assertEqual(self.pedir("GET", "/video/a%20b.mp4"), (200, todo))
        self.assertEqual(self.pedir("GET", "/video/a%20b.mp4", Range="bytes=10-19"), (206, todo[10:20]))
        self.assertEqual(self.pedir("GET", "/video/a%20b.mp4", Range="bytes=90-"), (206, todo[90:]))
        self.assertEqual(self.pedir("GET", "/video/a%20b.mp4", Range="bytes=-5"), (206, todo[95:]))
        self.assertEqual(self.pedir("GET", "/video/a%20b.mp4", Range="bytes=100-")[0], 416)


class ConElMovil(unittest.TestCase):
    def setUp(self):
        self.sitio = tempfile.TemporaryDirectory()
        self.raiz = Path(self.sitio.name)
        self.pc = Conexion(self.raiz, Ajustes(self.raiz / "ajustes.json"), puerto=0)
        self.pc.arrancar()

    def tearDown(self):
        self.pc.parar()
        self.sitio.cleanup()

    def pedir(self, forma, ruta, cuerpo=None, llave=None, cabeceras=None):
        c = http.client.HTTPConnection("127.0.0.1", self.pc.puerto, timeout=5)
        cabeceras = dict(cabeceras or {})
        if llave:
            cabeceras["Authorization"] = "Bearer " + llave
        c.request(forma, ruta, cuerpo, cabeceras)
        r = c.getresponse()
        datos = json.loads(r.read())
        c.close()
        return r.status, datos

    def unir(self):
        return self.pedir("POST", "/emparejar", json.dumps(dict(codigo=self.pc.ensenar_codigo())))[1]["llave"]

    def test_firma_igual_que_en_el_movil(self):
        self.pc.ajustes.poner("llave", "llave de prueba")
        self.assertEqual(self.pc.firmar("reto de prueba"), "1765a82a976240f2d58397aaf57bb6d18b38c27b2a7c0d3604a197feb5fd1989")

    def test_contesta_a_quien_pregunta(self):
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.settimeout(3)
        s.sendto(b"basura", ("127.0.0.1", self.pc.puerto))
        s.sendto(json.dumps(dict(app="MyPrompter", reto="a" * 32)).encode(), ("127.0.0.1", self.pc.puerto))
        datos = json.loads(s.recv(1024))
        s.close()
        self.assertEqual(datos["puerto"], self.pc.puerto)
        self.assertEqual(datos["prueba"], self.pc.firmar("a" * 32))

    def test_sin_codigo_no_se_entra(self):
        for ruta in ("/guiones", "/videos"):
            self.assertEqual(self.pedir("GET", ruta)[0], 401)
        self.assertEqual(self.pedir("POST", "/emparejar", json.dumps(dict(codigo="000000")))[0], 403)
        # Ni con la llave buena, si nadie ha dicho todavía el código.
        self.assertEqual(self.pedir("GET", "/guiones", llave=self.pc.ajustes.leer("llave"))[0], 401)

    def test_a_los_cinco_fallos_cambia_el_codigo(self):
        codigo = self.pc.ensenar_codigo()
        malo = "000000" if codigo != "000000" else "111111"
        for _ in range(servidor.FALLOS):
            self.assertEqual(self.pedir("POST", "/emparejar", json.dumps(dict(codigo=malo)))[0], 403)
        self.assertNotEqual(self.pc.codigo, codigo)

    def test_guiones(self):
        llave = self.unir()
        (self.raiz / "GUIONES" / "uno.md").write_text("# Uno\nHola ñ", "utf-8")
        (self.raiz / "GUIONES" / "vacio.md").write_text("# Vacío", "utf-8")
        codigo, lista = self.pedir("GET", "/guiones", llave=llave)
        self.assertEqual([(g["archivo"], g["titulo"], g["texto"]) for g in lista], [("uno.md", "uno", "Hola ñ"), ("vacio.md", "vacio", "")])
        self.assertTrue(self.pc.conectado)

    def test_lo_del_movil_tambien_aqui(self):
        llave = self.unir()
        carpeta = self.raiz / "GUIONES"
        mandar = lambda ruta, con=llave, **datos: self.pedir("POST", ruta, json.dumps(datos), con)
        self.assertEqual(mandar("/guion", None, titulo="a", texto="b")[0], 401)
        self.assertEqual(mandar("/eliminar", None, archivo="a.md", huella="")[0], 401)
        # Uno nuevo.
        codigo, uno = mandar("/guion", titulo="¿Qué tal?", texto="Hola\n\nadiós", hecho=True, segundos=150)
        self.assertEqual((codigo, uno["archivo"], uno["titulo"]), (200, "¿Qué tal.md", "¿Qué tal"))
        en_lista = self.pedir("GET", "/guiones", llave=llave)[1][0]
        self.assertEqual((en_lista["titulo"], en_lista["texto"], en_lista["huella"], en_lista["hecho"]),
                         ("¿Qué tal", "Hola\n\nadiós", uno["huella"], True))
        self.assertEqual(en_lista["segundos"], 150)
        # Cambiado: cambia el nombre del archivo, sigue hecho y lo que sigue igual no pierde sus marcas.
        (carpeta / "marcas.md").write_text("# Uno\n\nHola **ya**\n", "utf-8")
        self.pc.poner_hechos({"marcas.md": True})
        huella = next(g for g in self.pc.lista() if g["archivo"] == "marcas.md")["huella"]
        codigo, dos = mandar("/guion", archivo="marcas.md", huella=huella, titulo="Dos", texto="Hola ya")
        self.assertEqual((codigo, dos["archivo"], (carpeta / "Dos.md").read_text("utf-8")), (200, "Dos.md", "Hola **ya**\n"))
        self.assertFalse((carpeta / "marcas.md").exists())
        self.assertIn("Dos.md", self.pc.ajustes.leer("hechos"))
        (carpeta / "Dos.md").rename(carpeta / "marcas.md")
        (carpeta / "marcas.md").write_text("Otra cosa", "utf-8")
        # Si aquí ha cambiado mientras tanto, ni se pisa ni se elimina.
        self.assertEqual(mandar("/guion", archivo="marcas.md", huella=huella, titulo="Tres", texto="x")[0], 409)
        self.assertEqual(mandar("/eliminar", archivo="marcas.md", huella=huella)[0], 409)
        self.assertTrue((carpeta / "marcas.md").exists())
        # Eliminado.
        (carpeta / "marcas.md").write_text("Hola ya", "utf-8")
        self.assertEqual(mandar("/eliminar", archivo="marcas.md", huella=dos["huella"])[0], 200)
        self.assertFalse((carpeta / "marcas.md").exists())
        self.assertEqual(mandar("/eliminar", archivo="marcas.md", huella=dos["huella"])[0], 200)
        self.assertEqual(mandar("/guion", archivo="marcas.md", huella="", titulo="a", texto="b")[0], 404)
        # Solo los guiones de la carpeta.
        for malo in ("../ajustes.json", "..\\ajustes.json", "ajustes.json"):
            self.assertEqual(mandar("/guion", archivo=malo, huella="", titulo="a", texto="b")[0], 404)
            mandar("/eliminar", archivo=malo, huella="")
        self.assertTrue((self.raiz / "ajustes.json").exists())
        self.assertEqual(mandar("/guion", titulo=" ", texto="")[0], 400)

    def test_si_no_se_puede_mirar_no_dice_que_no_hay(self):
        llave = self.unir()
        (self.raiz / "GUIONES").rmdir()
        self.assertEqual(self.pedir("GET", "/guiones", llave=llave)[0], 503)

    def test_hechos(self):
        llave = self.unir()
        mandar = lambda datos, con=llave: self.pedir("POST", "/hechos", json.dumps(datos), con)[0]
        self.assertEqual(mandar({"a.md": True}, None), 401)
        self.assertEqual(mandar({"a.md": True, "b.md": False}), 200)
        self.assertEqual(self.pc.ajustes.leer("hechos"), ["a.md"])
        self.assertEqual(mandar({"b.md": True}), 200)  # De «a» no dice nada: se queda como estaba.
        self.assertEqual(self.pc.ajustes.leer("hechos"), ["a.md", "b.md"])
        # Otro móvil que no lo ha grabado no lo deshace.
        self.assertEqual(mandar({"a.md": False}), 200)
        self.assertEqual(self.pc.ajustes.leer("hechos"), ["a.md", "b.md"])
        self.assertEqual(mandar(["a.md"]), 400)

    def test_dos_moviles(self):
        """Los dos se unen con su código, y lo que hace uno lo ve el otro."""
        uno, dos = self.unir(), self.unir()
        ver = lambda llave: [(g["archivo"], g["hecho"]) for g in self.pedir("GET", "/guiones", llave=llave)[1]]
        self.pedir("POST", "/guion", json.dumps(dict(titulo="Desde uno", texto="Hola")), uno)
        self.assertEqual(ver(dos), [("Desde uno.md", False)])
        self.pedir("POST", "/hechos", json.dumps({"Desde uno.md": True}), dos)
        self.pedir("POST", "/hechos", json.dumps({"Desde uno.md": False}), uno)
        self.assertEqual((ver(uno), ver(dos)), ([("Desde uno.md", True)],) * 2)
        for llave, nombre in ((uno, "a.mp4"), (dos, "b.mp4")):
            self.assertEqual(self.pedir("PUT", "/videos/" + nombre, b"x" * 9, llave)[0], 200)
        self.assertEqual(sorted(self.pc.videos()), ["a.mp4", "b.mp4"])

    def test_videos(self):
        llave = self.unir()
        nombre, datos = "¿Qué_ha_20261228.mp4".replace("¿", ""), bytes(range(256)) * 5000
        ruta = "/videos/" + quote(nombre)
        self.assertEqual(self.pedir("PUT", ruta, datos, llave)[0], 200)
        guardado = self.raiz / "VIDEOS" / nombre
        self.assertEqual(guardado.read_bytes(), datos)
        # Si se mueve a otra carpeta, no se vuelve a pedir.
        guardado.unlink()
        self.assertEqual(self.pedir("GET", "/videos", llave=llave)[1], [nombre])

    def test_video_a_medias(self):
        llave = self.unir()
        s = socket.create_connection(("127.0.0.1", self.pc.puerto))
        s.sendall(f"PUT /videos/a.mp4 HTTP/1.1\r\nHost: x\r\nAuthorization: Bearer {llave}\r\n"
                  "Content-Length: 1000\r\n\r\nabc".encode())
        time.sleep(.3)
        s.close()
        time.sleep(.5)
        self.assertEqual(list((self.raiz / "VIDEOS").iterdir()), [])
        self.assertEqual(self.pedir("GET", "/videos", llave=llave)[1], [])

    def test_no_se_sale_de_la_carpeta(self):
        llave = self.unir()
        for malo in ("..%2Fa.mp4", "..%5Ca.mp4", "C%3Aa.mp4", "a.exe", ".mp4", "%00.mp4"):
            self.assertEqual(self.pedir("PUT", "/videos/" + malo, b"x", llave)[0], 400, malo)


if __name__ == "__main__":
    unittest.main(verbosity=2)
