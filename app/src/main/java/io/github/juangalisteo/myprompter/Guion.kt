package io.github.juangalisteo.myprompter

/** Duración de un guion que no tiene tiempo máximo. */
const val SIN_LIMITE = 0

/** Un guion de la lista. */
data class Guion(
    val id: Long = 0,
    val titulo: String = "",
    val texto: String = "",
    val segundos: Int = 60,
    val hecho: Boolean = false,
    /** Archivo del PC del que viene, y su contenido resumido para saber si ha cambiado. */
    val archivo: String? = null,
    val huella: String? = null,
)

fun contarPalabras(texto: String): Int =
    texto.split(Regex("\\s+")).count { palabra -> palabra.any { it.isLetterOrDigit() } }

/** 60 -> «1 min», 90 -> «1 min 30 s», 45 -> «45 s». */
fun textoDuracion(segundos: Int): String {
    val min = segundos / 60
    val seg = segundos % 60
    return when {
        segundos == SIN_LIMITE -> "Sin límite"
        min == 0 -> "$seg s"
        seg == 0 -> "$min min"
        else -> "$min min $seg s"
    }
}

/** 75 -> «1:15». */
fun textoReloj(segundos: Int): String = "%d:%02d".format(segundos / 60, segundos % 60)

/** El punto del reloj. Verde: a tiempo. Rojo: te has pasado. Gris: sin límite. */
fun colorTiempo(guion: Guion, segundos: Int): Int = when {
    guion.segundos == SIN_LIMITE -> R.color.tiempo_libre
    segundos > guion.segundos -> R.color.tiempo_pasado
    else -> R.color.tiempo_bien
}

/** Palabras por minuto que salen a la velocidad normal del texto. */
private const val PALABRAS_POR_MINUTO = 150

/** Lo que se tarda en leer el texto, redondeado de 5 en 5 segundos. */
fun segundosLectura(palabras: Int, velocidad: Velocidad): Int {
    val segundos = (palabras * 60 / (PALABRAS_POR_MINUTO * velocidad.factor)).toInt()
    return ((segundos + 2) / 5 * 5).coerceAtLeast(5)
}

/** Lo que dura un guion a la velocidad normal, para la etiqueta de su tarjeta. */
fun segundosGuion(texto: String): Int =
    (contarPalabras(texto) * 60 + PALABRAS_POR_MINUTO - 1) / PALABRAS_POR_MINUTO

/**
 * Dónde está la palabra de más peso de cada frase, para ponerla en rojo.
 * El guion no cambia. Igual que en el PC (pc/APP/web/ventana.js).
 */
fun palabrasConPeso(texto: String, cuantas: Int = Int.MAX_VALUE): List<IntRange> =
    Regex("[^.!?…]+").findAll(texto).mapNotNull { frase ->
        val palabras = Regex("\\p{L}+").findAll(frase.value)
            .filter { it.value.length >= 4 && it.value.lowercase() !in ENLACES }.toList()
        // La primera de la frase solo vale si no hay otra.
        val primera = frase.value.indexOfFirst { it.isLetter() }
        (palabras.filter { it.range.first != primera }.maxByOrNull { it.value.length } ?: palabras.firstOrNull())
            ?.let { frase.range.first + it.range.first..frase.range.first + it.range.last }
    }.take(cuantas).toList()

/** Palabras que piden la siguiente: una línea no debe acabar en ellas. */
private val ENLACES = """a ante bajo con contra de del desde durante en entre hacia hasta para por
según sin sobre tras al el la los las lo un una unos unas y e o u ni que si no mi mis tu tus su sus
me te se le les nos os muy más tan como cuando donde pero aunque porque es son ha he has han hay este
esta estos estas ese esa esos esas cada todo toda todos todas qué cómo cuál quién"""
    .split(Regex("\\s+")).toSet()

/**
 * Parte el texto en líneas que quepan y se lean bien: parecidas de largo, sin palabras sueltas
 * y sin acabar en «el», «de» o «a». Igual que en el PC (pc/APP/web/lectura.js).
 */
fun repartir(texto: String, ancho: Float, medir: (String) -> Float): List<String> =
    texto.split("\n").flatMap { parrafo ->
        partir(parrafo.split(Regex("\\s+")).filter { it.isNotEmpty() }, ancho, medir)
    }

private fun partir(palabras: List<String>, ancho: Float, medir: (String) -> Float): List<String> {
    if (palabras.isEmpty()) return listOf("")
    val total = palabras.size
    // Lo que cuesta repartir desde cada palabra, y dónde acaba esa línea.
    val coste = FloatArray(total + 1)
    val corte = IntArray(total + 1) { total }
    for (i in total - 1 downTo 0) {
        coste[i] = Float.MAX_VALUE
        for (fin in i + 1..total) {
            val largo = medir(palabras.subList(i, fin).joinToString(" "))
            if (largo > ancho && fin > i + 1) break
            val hueco = (1 - largo / ancho).coerceAtLeast(0f)
            var este = 0.3f + hueco * hueco
            val ultima = palabras[fin - 1]
            if (fin < total) {
                if (ultima.lowercase().trim('¿', '¡', '«', '"', '\'', '(') in ENLACES) este += 0.5f
                else if (ultima.last() in ".,;:?!…»)") este -= 0.12f
            } else if (i > 0 && fin - i == 1) {
                este += 0.6f
            }
            if (este + coste[fin] < coste[i]) {
                coste[i] = este + coste[fin]
                corte[i] = fin
            }
        }
    }
    val lineas = mutableListOf<String>()
    var i = 0
    while (i < total) {
        lineas += palabras.subList(i, corte[i]).joinToString(" ")
        i = corte[i]
    }
    return lineas
}

/** El tiempo de un guion que llega del PC: 1, 2 o 5 minutos, el primero en el que quepa. */
fun tiempoParaTexto(texto: String): Int {
    val segundos = contarPalabras(texto) * 60f / PALABRAS_POR_MINUTO
    return listOf(60, 120, 300).firstOrNull { segundos <= it } ?: SIN_LIMITE
}

/** Lo que sube el texto para leer 150 palabras por minuto, sean largas o cortas las líneas. */
fun lineasPorSegundo(lineas: Int, palabras: Int): Float =
    lineas * PALABRAS_POR_MINUTO / 60f / palabras

/** Dice cuánto dura el guion y avisa si se pasa del tiempo elegido. */
fun consejoTiempo(palabras: Int, segundos: Int, velocidad: Velocidad): String {
    if (palabras == 0) return "Escribe el guion y te diré cuánto dura."
    val base = if (palabras == 1) "1 palabra" else "$palabras palabras"
    val lectura = segundosLectura(palabras, velocidad)
    val dura = "$base. Dura ${textoDuracion(lectura)}, más o menos"
    // Un margen del 10 %: es un cálculo aproximado.
    val sePasa = segundos != SIN_LIMITE && lectura * 10 > segundos * 11
    return if (sePasa) "$dura: te pasarás de ${textoDuracion(segundos)}." else "$dura."
}
