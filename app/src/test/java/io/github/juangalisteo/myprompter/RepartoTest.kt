package io.github.juangalisteo.myprompter

import org.junit.Assert.assertEquals
import org.junit.Test

/** Que el móvil y el PC acaben iguales sin perder nada. */
class RepartoTest {

    private val ahora = 1_000_000L
    private fun alli(archivo: String, texto: String = archivo) =
        GuionPc("$archivo.md", archivo, texto, "h-$texto", creado = 5)
    private fun aqui(id: Long, archivo: String, texto: String = archivo, tocado: Int = LIMPIO, huella: String = "h-$texto") =
        Guion(id, archivo, texto, archivo = "$archivo.md", huella = huella, tocado = tocado, creado = 5)

    private fun ver(
        mios: List<Guion> = emptyList(), pc: List<GuionPc> = emptyList(),
        eliminados: List<Eliminado> = emptyList(), faltaban: Set<String> = emptySet(),
    ) = repartir(mios, eliminados, pc, faltaban, ahora)

    @Test
    fun igualesNoHaceNada() {
        assertEquals(emptyList<Paso>(), ver(listOf(aqui(1, "a")), listOf(alli("a"))))
        assertEquals(emptyList<Paso>(), ver())
    }

    @Test
    fun loNuevoPasaAlOtro() {
        val mio = Guion(1, "b", "texto")
        assertEquals(listOf(Paso.Subir(mio), Paso.Bajar(alli("a"))), ver(listOf(mio), listOf(alli("a"))))
        // Uno en blanco no se manda.
        assertEquals(emptyList<Paso>(), ver(listOf(Guion(1))))
    }

    @Test
    fun elMismoEnLosDosNoSeRepite() {
        val mio = Guion(1, "a", "a")
        assertEquals(listOf(Paso.Enlazar(mio, alli("a"))), ver(listOf(mio), listOf(alli("a"))))
        // Dos iguales aquí y uno allí: el otro se sube.
        val otro = Guion(2, "a", "a")
        assertEquals(listOf(Paso.Enlazar(mio, alli("a")), Paso.Subir(otro)), ver(listOf(mio, otro), listOf(alli("a"))))
    }

    @Test
    fun loCambiadoPasaAlOtro() {
        val mio = aqui(1, "a", "cambiado", CAMBIADO, "h-a")
        assertEquals(listOf(Paso.Cambiar(mio, "a.md", "a")), ver(listOf(mio), listOf(alli("a"))))
        val viejo = aqui(1, "a", "viejo")
        assertEquals(listOf(Paso.PonerAlDia(viejo, alli("a", "nuevo"))), ver(listOf(viejo), listOf(alli("a", "nuevo"))))
        // Cambiado en los dos: se quedan los dos.
        assertEquals(
            listOf(Paso.Separar(mio), Paso.PonerAlDia(mio, alli("a", "otro"))),
            ver(listOf(mio), listOf(alli("a", "otro")))
        )
        // Lo que se cambió aquí antes de esta versión.
        val antes = aqui(1, "a", "cambiado", SIN_SABER, "h-a")
        assertEquals(listOf(Paso.Cambiar(antes, "a.md", "a")), ver(listOf(antes), listOf(alli("a"))))
    }

    @Test
    fun loEliminadoEnElPcSeEliminaAqui() {
        val mio = aqui(1, "a")
        // A la primera no: puede que se esté guardando.
        assertEquals(listOf(Paso.Falta("a.md")), ver(listOf(mio)))
        assertEquals(listOf(Paso.BorrarAqui(mio)), ver(listOf(mio), faltaban = setOf("a.md")))
        // Si aquí se había cambiado, no se pierde.
        val tocado = mio.copy(tocado = CAMBIADO)
        assertEquals(listOf(Paso.Subir(tocado)), ver(listOf(tocado), faltaban = setOf("a.md")))
        // Solo le han cambiado el nombre.
        val otro = alli("z", "a")
        assertEquals(listOf(Paso.PonerAlDia(mio, otro)), ver(listOf(mio), listOf(otro)))
    }

    @Test
    fun elTiempoTambienPasaAlOtro() {
        val mio = aqui(1, "a", tocado = CAMBIADO).copy(segundos = 90)
        assertEquals(listOf(Paso.Cambiar(mio, "a.md", "a")), ver(listOf(mio), listOf(alli("a"))))
        val suyo = alli("a").copy(segundos = 90, huella = "h-a-90")
        assertEquals(listOf(Paso.PonerAlDia(aqui(1, "a"), suyo)), ver(listOf(aqui(1, "a")), listOf(suyo)))
    }

    @Test
    fun elNombreDelArchivoEsElTitulo() {
        // Allí le han cambiado el nombre y aquí el texto: valen los dos cambios.
        val texto = aqui(1, "a", "cambiado", CAMBIADO, "h-a")
        assertEquals(listOf(Paso.Cambiar(texto, "z.md", "z")), ver(listOf(texto), listOf(alli("z", "a"))))
        // Aquí se ha cambiado solo el título.
        val titulo = aqui(1, "a", tocado = CAMBIADO).copy(titulo = "¿b?")
        assertEquals(listOf(Paso.Cambiar(titulo, "a.md", "¿b?")), ver(listOf(titulo), listOf(alli("a"))))
        // Los de antes, cuando el título iba dentro: se quedan con el nombre del archivo.
        val viejo = aqui(1, "a", huella = "otra").copy(titulo = "Prueba1")
        assertEquals(listOf(Paso.PonerAlDia(viejo, alli("a"))), ver(listOf(viejo), listOf(alli("a"))))
        val ejemplo = aqui(1, "MyPrompter", "a", huella = "otra").copy(titulo = "#MyPrompter")
        assertEquals(listOf(Paso.Enlazar(ejemplo, alli("#MyPrompter", "a"))), ver(listOf(ejemplo), listOf(alli("#MyPrompter", "a"))))
        // La primera vez, el mismo guion aunque Windows no admita algún signo.
        val signos = Guion(1, "¿Qué ha/dicho?", "a")
        assertEquals(listOf(Paso.Enlazar(signos, alli("¿Qué ha dicho", "a"))), ver(listOf(signos), listOf(alli("¿Qué ha dicho", "a"))))
    }

    @Test
    fun loEliminadoAquiSeEliminaEnElPc() {
        val hace = { ms: Long -> Eliminado("a.md", "h-a", ahora - ms) }
        // Mientras se puede deshacer, ni se elimina allí ni vuelve a salir aquí.
        assertEquals(emptyList<Paso>(), ver(pc = listOf(alli("a")), eliminados = listOf(hace(3000))))
        assertEquals(listOf(Paso.BorrarAlli(hace(10_000))), ver(pc = listOf(alli("a")), eliminados = listOf(hace(10_000))))
        // Ya no está allí.
        assertEquals(listOf(Paso.Olvidar("a.md")), ver(eliminados = listOf(hace(10_000))))
        // Se ha cambiado allí después: vuelve a salir.
        assertEquals(
            listOf(Paso.Olvidar("a.md"), Paso.Bajar(alli("a", "nuevo"))),
            ver(pc = listOf(alli("a", "nuevo")), eliminados = listOf(hace(10_000)))
        )
    }
}
