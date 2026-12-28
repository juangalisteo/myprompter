package io.github.juangalisteo.myprompter

/** El tiempo de un guion mientras no se ponga otro. */
const val MINUTO = 60

/** Un guion de la lista. */
data class Guion(
    val id: Long = 0,
    val titulo: String = "",
    val texto: String = "",
    val hecho: Boolean = false,
    /** Archivo del PC del que viene, y su contenido resumido para saber si ha cambiado. */
    val archivo: String? = null,
    val huella: String? = null,
    /** Si se ha cambiado aquí desde la última vez que se unió con el PC. */
    val tocado: Int = LIMPIO,
    /** Cuándo se creó, en milisegundos: da el orden de la lista. */
    val creado: Long = 0,
    /** Su tiempo: al llegar, el punto verde pasa a rojo. */
    val segundos: Int = MINUTO,
)

fun contarPalabras(texto: String): Int =
    texto.split(Regex("\\s+")).count { palabra -> palabra.any { it.isLetterOrDigit() } }

/** 75 -> «1:15». */
fun textoReloj(segundos: Int): String = "%d:%02d".format(segundos / 60, segundos % 60)

/** El tiempo se escribe como en un microondas: 1, 3 y 0 son 1:30. Igual que en el PC. */
fun tiempoEscrito(escrito: String): String {
    val cifras = escrito.filter { it in '0'..'9' }.trimStart('0').takeLast(4).padStart(3, '0')
    return cifras.dropLast(2) + ":" + cifras.takeLast(2)
}

/** «1:30» -> 90. */
fun leerTiempo(escrito: String): Int =
    tiempoEscrito(escrito).split(":").let { it[0].toInt() * 60 + it[1].toInt() }

/**
 * El título como nombre de archivo de Windows, que es como sale en el PC.
 * Igual que nombre_valido en pc/APP/guiones.py.
 */
fun nombreValido(titulo: String): String =
    titulo.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1f]"), " ").trim().replace(Regex("\\s+"), " ")
        .take(80).trim(' ', '.')

/** El punto del reloj. Verde: a tiempo. Rojo: ha llegado a su tiempo. */
fun colorTiempo(guion: Guion, segundos: Int): Int = when {
    segundos >= guion.segundos -> R.color.tiempo_pasado
    else -> R.color.tiempo_bien
}

/** Palabras por minuto que salen a la velocidad normal del texto. */
private const val PALABRAS_POR_MINUTO = 150

/** Lo que dura un guion a la velocidad normal, con 150 palabras por minuto. */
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

/** «aprendido a / comprenderte»: la «a» se queda arriba y la línea siguiente empieza por el verbo. */
private val VERBO =
    Regex("[aeií]r(me|te|se|l[aeo]s?|nos|os)*[^\\p{L}]*$", RegexOption.IGNORE_CASE)

/** Cuánto importa que las líneas midan lo mismo. */
private const val PAREJAS = 2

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
            var este = 0.3f + PAREJAS * hueco * hueco
            val ultima = palabras[fin - 1]
            if (fin < total) {
                val siguiente = palabras[fin]
                if (ultima.lowercase() == "a" && VERBO.containsMatchIn(siguiente)) este -= 0.12f
                else if (siguiente.lowercase() == "a" && fin + 1 < total && VERBO.containsMatchIn(palabras[fin + 1])) este += 0.8f
                else if (ultima.lowercase().trim('¿', '¡', '«', '"', '\'', '(') in ENLACES) este += 0.8f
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

/** Lo que sube el texto para leer 150 palabras por minuto, sean largas o cortas las líneas. */
fun lineasPorSegundo(lineas: Int, palabras: Int): Float =
    lineas * PALABRAS_POR_MINUTO / 60f / palabras
