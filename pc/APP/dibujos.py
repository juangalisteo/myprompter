"""MyPrompter para PC · los botones de la app del móvil, dibujados con bordes suaves.

Tkinter pinta los círculos con escalones. Aquí se calcula cada píxel y se entrega un PNG con
transparencia, a la medida justa de cada pantalla, sin instalar nada más.
Copyright (C) 2026 Juan Bautista Galisteo Marqués y juanmacasado. Licencia GPL-3.0 o posterior.
"""
import base64
import math
import struct
import zlib

FONDO, TARJETA, GRIS, REDONDO = "#121417", "#1E2126", "#343941", "#3A3F46"
TEXTO, SUAVE, ACENTO, SOBRE_ACENTO = "#F5F6F7", "#A6ADB8", "#FF6B57", "#1A0D0A"
VERDE, ROJO, SIN_TIEMPO = "#34C759", "#FF3B30", "#8E8E93"


def rgb(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5))


def mezclar(uno, otro, cuanto):
    cuanto = min(1, max(0, cuanto))
    return "#%02X%02X%02X" % tuple(round(a + (b - a) * cuanto) for a, b in zip(rgb(uno), rgb(otro)))


# Cada forma devuelve la distancia al borde: negativa por dentro y positiva por fuera.
def circulo(cx, cy, r):
    return lambda x, y: math.hypot(x - cx, y - cy) - r


def aro(cx, cy, r, grosor):
    return lambda x, y: abs(math.hypot(x - cx, y - cy) - r) - grosor / 2


def cuadro(cx, cy, ancho, alto, r):
    def lejos(x, y):
        dx, dy = abs(x - cx) - ancho / 2 + r, abs(y - cy) - alto / 2 + r
        return math.hypot(max(dx, 0), max(dy, 0)) + min(max(dx, dy), 0) - r
    return lejos


def linea(x1, y1, x2, y2, grosor):
    largo = (x2 - x1) ** 2 + (y2 - y1) ** 2

    def lejos(x, y):
        t = min(1, max(0, ((x - x1) * (x2 - x1) + (y - y1) * (y2 - y1)) / largo))
        return math.hypot(x - x1 - t * (x2 - x1), y - y1 - t * (y2 - y1)) - grosor / 2
    return lejos


def arco(cx, cy, r, grosor, abierto):
    """Un aro con el hueco abajo. «abierto» es la mitad del hueco, en grados."""
    hueco = math.radians(abierto)
    puntas = [(cx + s * r * math.sin(hueco), cy + r * math.cos(hueco)) for s in (-1, 1)]

    def lejos(x, y):
        if abs(math.atan2(x - cx, y - cy)) >= hueco:
            return abs(math.hypot(x - cx, y - cy) - r) - grosor / 2
        return min(math.hypot(x - a, y - b) for a, b in puntas) - grosor / 2
    return lejos


def png(ancho, alto, formas, unidad=1.0):
    """«formas» va en unidades del diseño; «unidad» son los píxeles que mide cada una."""
    ancho, alto = round(ancho * unidad), round(alto * unidad)
    formas = [(forma, rgb(color)) for forma, color in formas]
    filas = bytearray()
    for j in range(alto):
        filas.append(0)
        for i in range(ancho):
            x, y = (i + .5) / unidad, (j + .5) / unidad
            r = g = b = a = 0.0
            for forma, (fr, fg, fb) in formas:
                c = .5 - forma(x, y) * unidad
                if c <= 0:
                    continue
                c = min(1.0, c)
                nueva = c + a * (1 - c)
                r, g, b = ((f * c + v * a * (1 - c)) / nueva for f, v in ((fr, r), (fg, g), (fb, b)))
                a = nueva
            filas += bytes((round(r), round(g), round(b), round(a * 255)))
    return empaquetar(ancho, alto, filas)


def velo(ancho, alto, hacia_abajo):
    """Una franja que pasa de transparente a negro, para que el texto se vaya poco a poco."""
    filas = bytearray()
    for j in range(alto):
        cuanto = (j + .5) / alto
        filas += b"\0" + bytes((0, 0, 0, round(255 * (cuanto if hacia_abajo else 1 - cuanto)))) * ancho
    return empaquetar(ancho, alto, filas)


def empaquetar(ancho, alto, filas):
    def trozo(tipo, datos):
        return struct.pack(">I", len(datos)) + tipo + datos + struct.pack(">I", zlib.crc32(tipo + datos))

    cabecera = struct.pack(">IIBBBBB", ancho, alto, 8, 6, 0, 0, 0)
    return base64.b64encode(b"\x89PNG\r\n\x1a\n" + trozo(b"IHDR", cabecera)
                            + trozo(b"IDAT", zlib.compress(bytes(filas), 9)) + trozo(b"IEND", b""))


# --- Los dibujos, con las mismas medidas que en la app ---

def logo():
    lineas = [linea(17, y, x, y, 6) for y, x in ((22, 55), (36, 55), (50, 37))]
    return (72, 72, [(cuadro(36, 36, 72, 72, 18), "#3A3A41"), (cuadro(36, 36, 69, 69, 16.5), "#0B0B0C")]
            + [(forma, TEXTO) for forma in lineas] + [(circulo(51.5, 50, 6.5), ACENTO)])


def grabar_mini():
    return 40, 40, [(circulo(20, 20, 20), GRIS), (aro(20, 20, 10, 2), TEXTO), (circulo(20, 20, 7), ACENTO)]


def grabar():
    return 76, 76, [(aro(38, 38, 36, 4), TEXTO), (circulo(38, 38, 27), ACENTO)]


def parar():
    return 76, 76, [(aro(38, 38, 36, 4), TEXTO), (cuadro(38, 38, 26, 26, 5), ACENTO)]


def redondo(borde=None):
    return 52, 52, [(circulo(26, 26, 26), borde or REDONDO), (circulo(26, 26, 24), REDONDO)]


def volver():
    ancho, alto, formas = redondo()
    return ancho, alto, formas + [(linea(29, 17.5, 21.5, 26, 2.6), TEXTO), (linea(21.5, 26, 29, 34.5, 2.6), TEXTO)]


def velocimetro(rapido):
    ancho, alto, formas = redondo(VERDE if rapido else ACENTO)
    k, m = 28 / 24, 12                      # El icono mide 28 y va centrado en el botón.
    punta = (17 if rapido else 7) * k + m
    centro = (12 * k + m, 13 * k + m)
    return ancho, alto, formas + [
        (arco(12 * k + m, 12.53 * k + m, 9 * k, 2 * k, 56.4), TEXTO),
        (linea(*centro, punta, 8.5 * k + m, 2 * k), TEXTO), (circulo(*centro, 2.2 * k), TEXTO)]


def carpeta():
    k, m = 1, 10                            # El icono mide 24 y va centrado en un botón de 44.
    puntos = [(20, 20), (22, 18), (22, 8), (20, 6), (12, 6), (10.4, 5.1), (9.6, 3.9), (8, 3), (4, 3), (2, 5),
              (2, 18), (4, 20), (20, 20)]
    trazos = [(linea(a * k + m, b * k + m + .5, c * k + m, e * k + m + .5, 2), TEXTO)
              for (a, b), (c, e) in zip(puntos, puntos[1:])]
    return 44, 44, [(circulo(22, 22, 22), TARJETA)] + trazos


def esquina(r, izquierda, arriba, color):
    return r, r, [(circulo(r if izquierda else 0, r if arriba else 0, r), color)]


def raya():
    return 244, 12, [(linea(3, 6, 102, 6, 6), ACENTO), (circulo(122, 6, 6), ACENTO), (linea(142, 6, 241, 6, 6), ACENTO)]


def punto(color):
    return 12, 12, [(circulo(6, 6, 6), color)]
