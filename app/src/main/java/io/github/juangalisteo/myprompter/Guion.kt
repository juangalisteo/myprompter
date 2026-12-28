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
