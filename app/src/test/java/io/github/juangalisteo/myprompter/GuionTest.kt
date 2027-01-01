package io.github.juangalisteo.myprompter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuionTest {

    @Test
    fun contarPalabrasIgnoraEspaciosYSoloSignos() {
        assertEquals(0, contarPalabras(""))
        assertEquals(0, contarPalabras("   "))
        assertEquals(0, contarPalabras("... ---"))
        assertEquals(4, contarPalabras("hola mundo, ¿qué tal?"))
        assertEquals(2, contarPalabras("uno\n  dos"))
    }

    @Test
    fun textoRelojConDosCifrasDeSegundos() {
        assertEquals("0:00", textoReloj(0))
        assertEquals("1:05", textoReloj(65))
        assertEquals("1:15", textoReloj(75))
        assertEquals("59:59", textoReloj(3599))
    }

    @Test
    fun lineasPorSegundoLeeCientoCincuentaPalabrasPorMinuto() {
        // 150 palabras en 60 líneas: una línea por segundo.
        assertEquals(1f, lineasPorSegundo(60, 150), 0.001f)
        assertEquals(0.5f, lineasPorSegundo(30, 150), 0.001f)
    }

    @Test
    fun elPuntoPasaARojoAlLlegarASuTiempo() {
        val normal = Guion(texto = "hola ".repeat(400))
        assertEquals(R.color.tiempo_libre, colorTiempo(normal, 0, false))
        assertEquals(R.color.tiempo_bien, colorTiempo(normal, 59, true))
        assertEquals(R.color.tiempo_pasado, colorTiempo(normal, 60, true))
        assertEquals(R.color.tiempo_bien, colorTiempo(normal.copy(segundos = 90), 89, true))
        assertEquals(R.color.tiempo_pasado, colorTiempo(normal.copy(segundos = 90), 90, true))
    }

    @Test
    fun lasLineasSeCortanPorElSentido() {
        // Los mismos casos que en pc/pruebas/ver_pc.py. Cada letra mide 1.
        val frase = "¿De qué sirve comprender el mundo si todavía no has aprendido " +
            "a comprenderte a ti mismo?"
        fun partida(texto: String, ancho: Float) = repartir(texto, ancho) { it.length.toFloat() }
        assertEquals(
            listOf("¿De qué sirve comprender el mundo", "si todavía no has aprendido a", "comprenderte a ti mismo?"),
            partida(frase, 34f)
        )
        assertEquals(
            listOf("¿De qué sirve comprender", "el mundo si todavía", "no has aprendido a", "comprenderte a ti mismo?"),
            partida(frase, 28f)
        )
        assertEquals(listOf("Uno", "", "Dos"), partida("Uno\n\nDos", 30f))
        assertEquals(listOf("Supercalifragilístico"), partida("Supercalifragilístico", 5f))
    }

    @Test
    fun laPalabraDeMasPesoDeCadaFrase() {
        fun rojas(texto: String) = palabrasConPeso(texto, 2).map { texto.substring(it) }
        assertEquals(listOf("conciencia", "pensamientos"),
            rojas("La conciencia no se busca fuera. Cuando observas tus pensamientos, despiertas. Mira detenidamente."))
        assertEquals(listOf("cambio", "pregunta"), rojas("Vivimos un cambio de era.\nLa pregunta es otra."))
        assertEquals(listOf("rojo"), rojas("Va en rojo."))
        assertEquals(listOf("Hola"), rojas("Hola"))
        assertEquals(emptyList<String>(), rojas("Es para que no."))
        assertEquals(emptyList<String>(), rojas(""))
        assertEquals(listOf(0, 1, 60), listOf(0, 1, 150).map { segundosGuion("hola ".repeat(it)) })
    }

    @Test
    fun elAgenteSabeDeQueTrataElGuion() {
        val guion = "¿De qué sirve comprender el mundo si todavía no has aprendido a comprenderte a ti mismo? " +
            "Significa responder automáticamente desde la comprensión."
        assertEquals(listOf("comprender", "comprensión"), palabrasConPeso(guion).map { guion.substring(it) })
        // «Está» sale más veces, pero solo acompaña.
        val silencio = "El silencio no está vacío. Está lleno de respuestas."
        assertEquals(listOf("silencio", "respuestas"), palabrasConPeso(silencio).map { silencio.substring(it) })
        // Si la importante no se ve en la tarjeta, la mejor de las que se ven.
        val otro = "Lo que percibimos está estrechamente unido a nuestra propia energía, y todo es energía."
        assertEquals(listOf("energía"), palabrasConPeso(otro).map { otro.substring(it) })
        assertEquals(listOf("percibimos"), palabrasConPeso(otro, alcance = 40).map { otro.substring(it) })
    }

    @Test
    fun quienSePresentaVaEnRojo() {
        // Los mismos casos están en pc/pruebas/ver_pc.py.
        fun rojas(texto: String) = palabrasConPeso(texto, 2).map { texto.substring(it) }
        assertEquals(listOf("soy Juan", "MyPrompter"), rojas("Hola, soy Juan y esta es una prueba rápida de MyPrompter."))
        assertEquals(listOf("Soy Juan Galisteo", "conciencia"), rojas("Soy Juan Galisteo. Hablo de la conciencia."))
        assertEquals(listOf("soy Juan"), rojas("Hola, soy Juan."))
        assertEquals(listOf("soy\nJuan"), rojas("Hola, soy\nJuan."))
        assertEquals(listOf("Soy Ana"), rojas("Soy Ana."))
        // Sin nombre, como siempre.
        assertEquals(listOf("consciente"), rojas("Ahora soy consciente."))
    }

    @Test
    fun laFirmaEsLaMismaQueEnElPc() {
        // El mismo caso está en pc/pruebas/test_pc.py.
        assertEquals("1765a82a976240f2d58397aaf57bb6d18b38c27b2a7c0d3604a197feb5fd1989", Pc.firmar("llave de prueba", "reto de prueba"))
    }

    @Test
    fun giroSoloCuentaSiEstaClaro() {
        assertEquals(true, estaTumbado(90))
        assertEquals(true, estaTumbado(270))
        assertEquals(false, estaTumbado(0))
        assertEquals(false, estaTumbado(350))
        assertEquals(null, estaTumbado(45))
        assertEquals(null, estaTumbado(180))
        assertEquals(null, estaTumbado(-1))
    }

    @Test
    fun elTiempoSaleDelTexto() {
        assertEquals(0, segundosGuion("  "))
        assertEquals(1, segundosGuion("Hola."))
        assertEquals(60, segundosGuion("hola ".repeat(150)))
    }
}
