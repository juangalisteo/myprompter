"""Abre la ventana de verdad en Edge o Chrome, la usa y hace capturas en la carpeta indicada."""
import shutil
import sys
import tempfile
import time
from pathlib import Path

sys.dont_write_bytecode = True
PC = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(PC / "APP"))
import interfaz
import ventana as modulo_ventana
from ventana import WINDOWS
from playwright.sync_api import sync_playwright

salida = Path(sys.argv[1])
salida.mkdir(exist_ok=True)
raiz = Path(tempfile.mkdtemp())
shutil.copytree(PC / "GUIONES", raiz / "GUIONES")
ventana = interfaz.preparar(raiz, raiz / "ajustes.json", 0)
c = ventana.conexion
for video in map(Path, sys.argv[2:]):
    shutil.copy(video, raiz / "VIDEOS")
    time.sleep(.05)


def esperar(que, segundos=8):
    fin = time.time() + segundos
    while not que():
        assert time.time() < fin, "Ha tardado demasiado"
        p.wait_for_timeout(50)


with sync_playwright() as pw:
    nav = pw.chromium.launch(channel="msedge" if WINDOWS else "chrome",
                             args=["--no-sandbox"] if not WINDOWS else [])
    p = nav.new_page(viewport=dict(width=1440, height=880))
    errores = []
    p.on("pageerror", lambda e: errores.append(str(e)))
    p.on("console", lambda m: m.type == "error" and errores.append(m.text))
    foto = lambda nombre: (p.wait_for_timeout(350), p.screenshot(path=salida / f"{nombre}.png"))
    p.goto(ventana.direccion)
    codigo = f"{c.codigo[:3]} {c.codigo[3:]}"
    p.get_by_text(f"Código: {codigo}", exact=True).wait_for()
    foto("1_codigo")
    assert c.emparejar(c.codigo)
    p.wait_for_selector("#movil.si")
    assert p.inner_text("#movil") == "Móvil"

    # Escribir uno nuevo.
    p.get_by_text("Vídeo nuevo", exact=True).click()
    assert p.is_disabled("#ed-guardar")
    p.fill("#ed-titulo", "¿Qué ha dicho?")
    p.fill("#ed-texto", "Mañana por la **noche**\nveremos One Piece.")
    # El tiempo, con las ruedas: ratón, clic y flechas.
    p.click("#ed-reloj")
    numeros = lambda: p.evaluate("[minutos.valor, segundos.valor]")
    assert numeros() == [1, 0]
    p.locator(".rueda").nth(1).hover()
    for _ in range(29):
        p.mouse.wheel(0, 100)
    p.locator(".rueda").nth(1).click(position=dict(x=40, y=120))
    p.wait_for_timeout(500)
    assert numeros() == [1, 30], numeros()
    foto("2_tiempo")
    p.keyboard.press("Escape")
    assert p.evaluate("tiempo") == 60 and not p.locator("#editor").is_hidden()
    p.click("#ed-reloj")
    p.locator(".rueda").nth(1).focus()
    p.keyboard.press("ArrowUp")
    p.click("#tiempo [value=si]")
    assert p.evaluate("tiempo") == 119
    p.click("#ed-reloj")
    # Tocando el número se escribe: 20 minutos y 45 segundos. Un 90 se queda en 59.
    p.locator(".rueda").first.click(position=dict(x=40, y=69))
    foto("2_escribir")
    p.keyboard.type("20")
    p.keyboard.press("Tab")
    p.keyboard.type("90")
    assert numeros() == [20, 59], numeros()
    p.keyboard.type("45")
    assert numeros() == [20, 45], numeros()
    p.evaluate("minutos.poner(1), segundos.poner(30)")
    p.locator(".rueda").first.press("Enter")
    foto("2_editor")
    p.click("#ed-guardar")
    p.locator(".pie b", has_text="¿Qué ha dicho").wait_for()
    nuevo = raiz / "GUIONES" / "¿Qué ha dicho.md"
    assert nuevo.read_text("utf-8") == "Mañana por la **noche**\nveremos One Piece.\n"
    # Cambiarlo: no se pierden las marcas y avisa si se sale sin guardar.
    assert p.locator(".guiones .pie b").all_inner_texts() == ["#MyPrompter", "¿Qué ha dicho"]
    p.locator(".guiones .tapa").nth(1).click()
    assert p.evaluate("tiempo") == 90
    assert "**noche**" in p.input_value("#ed-texto")
    p.fill("#ed-texto", "La conciencia no se busca fuera: se despierta dentro. Cuando observas tus pensamientos sin pelearte con ellos, descubres que tú no eres el ruido, sino quien lo escucha.")
    p.keyboard.press("Escape")
    p.click("#dudas [value=si]")
    esperar(lambda: "La conciencia" in nuevo.read_text("utf-8"))
    # Soltar un archivo.
    suelta = """([nombre, texto]) => { const d = new DataTransfer(); d.items.add(new File([texto], nombre));
        dispatchEvent(new DragEvent('drop', {dataTransfer: d})) }"""
    p.evaluate(suelta, ["Era de Acuario.md", "# Era de Acuario\n\nVivimos un cambio de era. La pregunta no es cuándo empieza, "
                        "sino qué vas a hacer tú con él. Despertar no es un destino, es una decisión de cada mañana."])
    p.locator(".pie b", has_text="Era de Acuario").wait_for()
    p.evaluate("""() => { const d = new DataTransfer(); d.items.add(new File([new Uint8Array([209, 117])], 'viejo.md'));
        dispatchEvent(new DragEvent('drop', {dataTransfer: d})) }""")
    p.locator(".pie b", has_text="viejo").wait_for()
    p.locator(".guiones .tapa", has_text="Ñu").wait_for()
    (raiz / "GUIONES" / "viejo.md").unlink()
    p.locator(".pie b", has_text="viejo").wait_for(state="detached")
    p.evaluate(suelta, ["foto.txt", "x"])
    p.get_by_text("Solo valen archivos .md").wait_for()
    # El menú: con los tres puntos y con el botón derecho; se quita tocando fuera y con Escape.
    ficha = p.locator(".ficha", has_text="Era de Acuario")
    menu = p.locator("#menu")
    ficha.hover()
    ficha.get_by_title("Más opciones").click()
    assert menu.locator("button").all_inner_texts() == ["Editar", "Copiar texto", "Eliminar"]
    foto("14_menu")
    p.mouse.click(700, 340)
    assert menu.is_hidden() and p.locator("#editor").is_hidden()
    ficha.locator(".tapa").click(button="right")
    assert menu.is_visible()
    p.keyboard.press("Escape")
    assert menu.is_hidden()
    ficha.locator(".tapa").click(button="right")
    menu.get_by_text("Eliminar").click()
    esperar(lambda: not (raiz / "GUIONES" / "Era de Acuario.md").exists())
    ficha.wait_for(state="detached")
    foto("15_eliminado")
    p.get_by_text("Deshacer").click()
    ficha.wait_for()
    # Eliminarlo desde dentro, y deshacer.
    ficha.locator(".tapa").click()
    p.click("#ed-eliminar")
    p.wait_for_selector("#editor", state="hidden")
    p.get_by_text("Deshacer").click()
    ficha.wait_for()
    # Lo que se graba en el móvil pasa a «Hechos».
    c.poner_hechos({"Era de Acuario.md": True})
    p.get_by_text("Hechos (1)").click()
    ficha.wait_for()
    assert p.locator(".guiones .ficha").count() == 1
    foto("16_hechos")
    c.poner_hechos({"Era de Acuario.md": False})
    p.get_by_text("Aquí salen los que").wait_for()
    p.get_by_text("Por grabar (3)").click()
    ficha.wait_for()
    p.wait_for_timeout(3200)
    if c.carpeta_videos.glob("*.mp4") and sys.argv[2:]:
        esperar(lambda: p.evaluate("document.querySelectorAll('.videos .tapa[style]').length") == len(sys.argv[2:]), 30)
        p.locator(".videos .tapa").first.click()
        esperar(lambda: p.evaluate("document.querySelector('#cine video').currentTime") > .3)
        foto("5_video")
        p.click("#cine .redondo")
    foto("3_inicio")
    p.click("[data-ver=videos]")
    abiertas = []
    modulo_ventana.abrir_carpeta = lambda cual: abiertas.append(cual.name)
    for hoja, letras in (("videos", "Carpeta • Vídeos"), ("guiones", "Carpeta • Guiones"), ("inicio", "Carpeta")):
        p.click(f"[data-ver={hoja}]")
        assert p.inner_text("#carpeta") == letras
        p.click("#carpeta")
        p.wait_for_timeout(200)
    assert abiertas == ["VIDEOS", "GUIONES", raiz.name], abiertas
    p.click("[data-ver=videos]")
    foto("4_videos")
    if sys.argv[2:]:
        p.locator(".videos .tapa").last.click(button="right")
        menu.get_by_text("Eliminar").click()
        foto("17_eliminar_video")
        p.click("#borrar [value=no]")
        assert len(list(c.carpeta_videos.glob("*.mp4"))) == len(sys.argv[2:])
        p.locator(".videos .tapa").last.click(button="right")
        menu.get_by_text("Eliminar").click()
        p.click("#borrar [value=si]")
        esperar(lambda: len(list(c.carpeta_videos.glob("*.mp4"))) == len(sys.argv[2:]) - 1)
    p.click("[data-ver=inicio]")
    p.set_viewport_size(dict(width=2472 * 2 // 3, height=960))
    foto("6_grande")
    p.set_viewport_size(dict(width=820, height=620))
    foto("7_pequena")
    p.set_viewport_size(dict(width=1440, height=810))

    # El teleprompter.
    p.locator(".ficha", has_text="#MyPrompter").get_by_title("Leer").click()
    esperar(lambda: p.evaluate("!!(lector && lector.lineas)"), 20)
    lector = lambda que: p.evaluate("lector." + que)
    # Los mismos casos que en la app. Cada letra mide 1.
    frase = "¿De qué sirve comprender el mundo si todavía no has aprendido a comprenderte a ti mismo?"
    for ancho, lineas in ((34, ["¿De qué sirve comprender el mundo", "si todavía no has aprendido a", "comprenderte a ti mismo?"]),
                          (28, ["¿De qué sirve comprender", "el mundo si todavía", "no has aprendido a", "comprenderte a ti mismo?"])):
        assert p.evaluate("([t, a]) => repartir(t, x => x.length, a)", [frase, ancho]) == lineas
    for texto, rojas in (("Hola, soy Juan y esta es una prueba rápida de MyPrompter.", ["soy Juan", "MyPrompter"]),
                         ("Soy Juan Galisteo. Hablo de la conciencia.", ["Soy Juan Galisteo", "conciencia"]),
                         ("Hola, soy Juan.", ["soy Juan"]), ("Hola, soy\nJuan.", ["soy\nJuan"]),
                         ("Soy Ana.", ["Soy Ana"]), ("Ahora soy consciente.", ["consciente"])):
        assert p.evaluate("t => { const d = document.createElement('p'); d.append(...resaltar(t, 2)); "
                          "return [d.textContent, ...[...d.querySelectorAll('em')].map(e => e.textContent)] }", texto) == [texto, *rojas]
    foto("8_antes")
    assert p.get_attribute("#reloj", "class") == ""  # Gris hasta que empieza.
    p.keyboard.press("Space")
    p.wait_for_timeout(300)
    foto("9_tres")
    esperar(lambda: p.evaluate("lector.fase === 'leyendo'"), 20)
    a = p.evaluate("[performance.now(), lector.avance]")
    p.wait_for_timeout(3000)
    b = p.evaluate("[performance.now(), lector.avance]")
    ritmo, toca = (b[1] - a[1]) / (b[0] - a[0]) * 1000, lector("ritmo")
    print(f"Líneas por segundo: {ritmo:.3f} (tocan {toca:.3f})")
    assert abs(ritmo - toca) < .03
    foto("10_leyendo")
    assert p.get_attribute("#reloj", "class") == "bien"
    p.keyboard.press("Space")
    quieto, hora = lector("avance"), lector("segundos")
    p.wait_for_timeout(400)
    assert lector("avance") == quieto and lector("fase") == "parado"
    assert lector("segundos") > hora + .3  # El tiempo sigue.
    p.evaluate("lector.segundos = 60")
    p.wait_for_timeout(100)
    assert p.get_attribute("#reloj", "class") == "pasado"
    p.evaluate("lector.segundos = 8")
    p.click("#rapidez")
    foto("11_lento")
    p.click("#rapidez")
    esperar(lambda: ventana.ajustes.leer("velocidad") == 2)
    foto("12_rapido")
    p.click("#rapidez")
    p.click("#marcha")
    p.wait_for_timeout(300)
    assert lector("avance") > quieto
    p.evaluate("lector.avance = lector.final - .05")
    esperar(lambda: p.evaluate("lector.fase === 'parado'"), 20)
    foto("13_final")
    p.click("#salir")
    esperar(lambda: p.evaluate("!lector"), 20)
    assert not ventana.nadie()
    ventana.ultima = 0
    p.goto("about:blank")
    esperar(lambda: ventana.abiertas == 0)
    esperar(ventana.nadie, 12)
    nav.close()
assert not errores, errores
print("Todo bien")
