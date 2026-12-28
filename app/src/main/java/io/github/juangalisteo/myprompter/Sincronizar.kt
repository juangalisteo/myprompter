package io.github.juangalisteo.myprompter

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.IOException
import java.util.concurrent.Executors

/**
 * Une la lista de guiones con el PC. Los guiones van y vienen solos; los vídeos se mandan cuando
 * se toca el icono. Vive fuera de las pantallas, para que cambiar de una a otra no corte nada.
 */
class Sincronizar private constructor(private val contexto: Context) {

    enum class Estado { APAGADO, CONECTADO, PASANDO }

    private val pc = Pc(contexto)
    private val hilo = Executors.newSingleThreadExecutor()
    private val pantalla = Handler(Looper.getMainLooper())

    var estado = Estado.APAGADO
        private set

    /** Lo que mira la lista: cambia el icono, o han llegado guiones. */
    var alCambiar: (() -> Unit)? = null
    var alLlegarGuiones: (() -> Unit)? = null

    private var mirando = false
    private var ocupado = false
    private var desde = 0L

    // --- Los guiones, solos ---

    private val vuelta = object : Runnable {
        override fun run() {
            if (!mirando) return
            if (!ocupado) enOtroHilo { mirarPc() }
            pantalla.postDelayed(this, CADA_MS)
        }
    }

    /** Mientras se ve la lista, busca el PC cada poco. */
    fun mirar(si: Boolean) {
        mirando = si
        pantalla.removeCallbacks(vuelta)
        if (si) vuelta.run()
    }

    private fun mirarPc() {
        if (!pc.unido || !pc.buscar()) return poner(Estado.APAGADO)
        traerGuiones()
        poner(Estado.CONECTADO)
    }

    private fun traerGuiones() {
        val datos = BaseDatos.de(contexto)
        val faltan = igualar(datos, emptySet())
        if (faltan.isNotEmpty()) {
            Thread.sleep(VOLVER_A_MIRAR_MS)
            igualar(datos, faltan)
        }
        // Solo los hechos: de los demás no dice nada, porque puede haberlos grabado otro móvil.
        val hechos = datos.listar().filter { it.hecho }.mapNotNull { it.archivo }.associateWith { true }
        if (hechos.isNotEmpty()) pc.hechos(hechos)
    }

    /** Deja los mismos guiones en los dos sitios. Devuelve los que faltan en el PC. */
    private fun igualar(datos: BaseDatos, faltaban: Set<String>): Set<String> {
        val delPc = pc.guiones()
        val faltan = mutableSetOf<String>()
        var cambios = false
        try {
            for (paso in repartir(datos.listar(), datos.eliminados(), delPc, faltaban, System.currentTimeMillis())) {
                when (paso) {
                    is Paso.Falta -> if (pc.alDia) faltan += paso.archivo
                    is Paso.Subir -> if (pc.alDia) {
                        if (subir(datos, paso.guion, paso.guion.copy(archivo = null, huella = null))) cambios = true
                    }
                    is Paso.Cambiar -> if (pc.alDia) {
                        val guion = paso.guion.copy(archivo = paso.archivo, titulo = paso.titulo)
                        if (subir(datos, paso.guion, guion)) cambios = true
                    }
                    is Paso.BorrarAlli -> if (pc.alDia) pc.eliminar(paso.eliminado)
                    is Paso.Olvidar -> datos.olvidarEliminado(paso.archivo)
                    else -> if (datos.aplicar(paso)) cambios = true
                }
            }
            // Lo grabado con otro móvil también está hecho aquí.
            val hechos = delPc.filter { it.hecho }.map { it.archivo }.toSet()
            for (guion in datos.listar().filter { !it.hecho && it.archivo in hechos }) {
                datos.marcarHecho(guion.id)
                cambios = true
            }
        } finally {
            if (cambios) pantalla.post { alLlegarGuiones?.invoke() }
        }
        return faltan
    }

    /** Dice si aquí le ha cambiado el nombre: allí es el del archivo y no puede repetirse. */
    private fun subir(datos: BaseDatos, mio: Guion, guion: Guion): Boolean {
        val quedo = pc.guardar(guion) ?: return false
        return datos.subido(mio, quedo)
    }

    // --- El icono ---

    /** Trae los guiones y manda los vídeos que falten. Si aún no están unidos, pide el código. */
    fun tocar(pedirCodigo: () -> Unit) {
        if (ocupado) return
        ocupado = true
        desde = SystemClock.elapsedRealtime()
        poner(Estado.PASANDO)
        enOtroHilo {
            var final = Estado.APAGADO
            try {
                if (pc.unido && pc.buscar()) {
                    traerGuiones()
                    mandarVideos()
                    final = Estado.CONECTADO
                } else if (pc.buscar(cualquiera = true)) {
                    // La primera vez, o si el programa del PC es nuevo.
                    pantalla.postDelayed(pedirCodigo, MINIMO_MS)
                }
            } finally {
                acabar(final)
            }
        }
    }

    /** Une el móvil y el PC. Si el código no es ese, vuelve a pedirlo. */
    fun unir(codigo: String, alFallar: () -> Unit) {
        if (ocupado) return
        ocupado = true
        desde = SystemClock.elapsedRealtime()
        poner(Estado.PASANDO)
        enOtroHilo {
            var final = Estado.APAGADO
            try {
                if (pc.unir(codigo)) {
                    // Puede ser otro PC: se juntan los guiones de los dos y no se borra ninguno.
                    BaseDatos.de(contexto).desligar()
                    traerGuiones()
                    final = Estado.CONECTADO
                } else {
                    pantalla.postDelayed(alFallar, MINIMO_MS)
                }
            } finally {
                acabar(final)
            }
        }
    }

    private fun mandarVideos() {
        val estan = pc.videos()
        for (video in Galeria.videos(contexto)) {
            if (video.nombre in estan) continue
            val entrada = contexto.contentResolver.openInputStream(video.sitio) ?: continue
            entrada.use { pc.mandar(video.nombre, video.bytes, it) }
        }
    }

    // --- Entre hilos ---

    private fun enOtroHilo(trabajo: () -> Unit) = hilo.execute {
        try {
            trabajo()
        } catch (e: SinPermiso) {
            pc.olvidar()
            poner(Estado.APAGADO)
        } catch (e: Exception) {
            // El PC se ha apagado o se ha ido el wifi: se vuelve a intentar en la próxima vuelta.
            poner(Estado.APAGADO)
        }
    }

    private fun acabar(final: Estado) {
        // Al menos un momento en rojo, para que se note que ha hecho algo.
        val falta = MINIMO_MS - (SystemClock.elapsedRealtime() - desde)
        pantalla.postDelayed({
            ocupado = false
            cambiar(final)
        }, falta.coerceAtLeast(0))
    }

    private fun poner(nuevo: Estado) {
        pantalla.post { if (!ocupado || nuevo == Estado.PASANDO) cambiar(nuevo) }
    }

    private fun cambiar(nuevo: Estado) {
        if (estado == nuevo) return
        estado = nuevo
        alCambiar?.invoke()
    }

    companion object {
        private const val CADA_MS = 5000L
        private const val MINIMO_MS = 900L
        private const val VOLVER_A_MIRAR_MS = 3000L

        @Volatile
        private var unica: Sincronizar? = null

        fun de(contexto: Context): Sincronizar = unica ?: synchronized(this) {
            unica ?: Sincronizar(contexto.applicationContext).also { unica = it }
        }
    }
}
