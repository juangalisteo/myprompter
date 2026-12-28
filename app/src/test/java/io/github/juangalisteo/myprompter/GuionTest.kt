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
    fun elTiempoDeUnGuionEsElPrimeroEnElQueCabe() {
        fun palabras(cuantas: Int) = List(cuantas) { "hola" }.joinToString(" ")
        assertEquals(60, tiempoParaTexto(palabras(150)))
        assertEquals(120, tiempoParaTexto(palabras(151)))
        assertEquals(300, tiempoParaTexto(palabras(750)))
        assertEquals(SIN_LIMITE, tiempoParaTexto(palabras(751)))
    }

    @Test
    fun lasLineasSeCortanPorElSentido() {
        // Los mismos casos que en pc/pruebas/test_pc.py. Cada letra mide 1.
        val frase = "¿De qué sirve comprender el mundo si todavía no has aprendido " +
            "a comprenderte a ti mismo?"
        fun partida(texto: String, ancho: Float) = repartir(texto, ancho) { it.length.toFloat() }
        assertEquals(
            listOf("¿De qué sirve comprender el mundo", "si todavía no has aprendido", "a comprenderte a ti mismo?"),
            partida(frase, 34f)
        )
        assertEquals(
            listOf("¿De qué sirve comprender", "el mundo si todavía", "no has aprendido", "a comprenderte a ti mismo?"),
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
    fun resumenDelTiempo() {
        assertEquals("", resumenTiempo("  "))
        assertEquals("1 palabra · 0:01", resumenTiempo("Hola."))
        assertEquals("150 palabras · 1:00", resumenTiempo("hola ".repeat(150)))
        assertEquals(120, Guion(texto = "hola ".repeat(151)).segundos)
    }
}
