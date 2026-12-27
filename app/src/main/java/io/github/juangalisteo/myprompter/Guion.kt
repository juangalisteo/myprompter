package io.github.juangalisteo.myprompter

/** Duración de un guion que no tiene tiempo máximo. */
const val SIN_LIMITE = 0

/** Velocidad de lectura por defecto y límites del ajuste. */
const val PALABRAS_POR_MINUTO = 150
const val MIN_PALABRAS_POR_MINUTO = 80
const val MAX_PALABRAS_POR_MINUTO = 250
const val PASO_PALABRAS_POR_MINUTO = 10

/** Tamaño de letra en sp, número de líneas visibles y límites de cada ajuste. */
const val TAMANO_LETRA = 30
const val MIN_TAMANO_LETRA = 20
const val MAX_TAMANO_LETRA = 48
const val PASO_TAMANO_LETRA = 2
const val LINEAS_VISIBLES = 3
const val MIN_LINEAS_VISIBLES = 1
const val MAX_LINEAS_VISIBLES = 5

/** Un guion de la lista. */
data class Guion(
    val id: Long = 0,
    val titulo: String = "",
    val texto: String = "",
    val segundos: Int = 60,
    val hecho: Boolean = false,
    val palabrasPorMinuto: Int = PALABRAS_POR_MINUTO,
    val tamanoLetra: Int = TAMANO_LETRA,
    val lineasVisibles: Int = LINEAS_VISIBLES,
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

/** Lo que se tarda en leer el texto, redondeado de 5 en 5 segundos. */
fun segundosLectura(
    palabras: Int,
    palabrasPorMinuto: Int = PALABRAS_POR_MINUTO,
): Int = ((palabras * 60 / palabrasPorMinuto.coerceAtLeast(1) + 2) / 5 * 5).coerceAtLeast(5)

/** Dice cuánto dura el guion y avisa si se pasa del tiempo elegido. */
fun consejoTiempo(
    palabras: Int,
    segundos: Int,
    palabrasPorMinuto: Int = PALABRAS_POR_MINUTO,
): String {
    if (palabras == 0) return "Escribe el guion y te diré cuánto dura."
    val base = if (palabras == 1) "1 palabra" else "$palabras palabras"
    val lectura = segundosLectura(palabras, palabrasPorMinuto)
    val dura = "$base. Dura ${textoDuracion(lectura)}, más o menos"
    // Un margen del 10 %: es un cálculo aproximado.
    val sePasa = segundos != SIN_LIMITE && lectura * 10 > segundos * 11
    return if (sePasa) "$dura: te pasarás de ${textoDuracion(segundos)}." else "$dura."
}
