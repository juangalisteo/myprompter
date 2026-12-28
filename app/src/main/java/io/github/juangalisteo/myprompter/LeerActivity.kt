package io.github.juangalisteo.myprompter

import android.animation.ArgbEvaluator
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback

/**
 * El teleprompter en horizontal: solo para leer, sin cámara ni grabación.
 * Se abre al tumbar el móvil en la pantalla de grabar y se cierra al ponerlo de pie.
 */
class LeerActivity : ComponentActivity() {

    private companion object {
        // Los mismos tiempos que al grabar, contados desde que sale el 3.
        /** El 1 da el destello rojo y arranca el reloj. */
        const val DESTELLO_MS = 2333L

        /** Se va el 1. */
        const val FIN_CUENTA_MS = 3000L

        /** Empieza a subir el texto. */
        const val TEXTO_MS = 3833L
    }

    private val texto by lazy { findViewById<TextView>(R.id.guion) }
    private val raya by lazy { findViewById<View>(R.id.raya) }
    private val boton by lazy { findViewById<ImageButton>(R.id.boton) }
    private val botonVelocidad by lazy { findViewById<TextView>(R.id.velocidad) }
    private val volver by lazy { findViewById<View>(R.id.volver) }

    private val cuenta by lazy { findViewById<TextView>(R.id.cuenta) }
    private val reloj by lazy { findViewById<TextView>(R.id.reloj) }
    private val punto by lazy { findViewById<View>(R.id.punto) }

    private val espera = Handler(Looper.getMainLooper())
    private lateinit var giro: Giro
    private var velocidad = Velocidad.NORMAL
    private var palabras = 1
    private enum class Fase { PARADO, CUENTA, LEYENDO }

    private lateinit var guion: Guion
    private var fase = Fase.PARADO

    /** Lo que ha subido el texto, en píxeles, y el momento del último fotograma. */
    private var avance = 0f
    private var anterior = 0L

    /** Si se está moviendo el texto o corriendo el tiempo. */
    private var latiendo = false
    private var relojPintado: Pair<Int, Boolean>? = null

    /** Cuándo ha empezado la cuenta atrás, y lo que marca el reloj. */
    private var inicioCuenta = 0L
    private var relojMs = 0L

    /** Lo que se ve ahora: en marcha y contando. Los botones solo se repintan si cambia. */
    private var aspecto: Pair<Boolean, Boolean>? = null
    private var sitioRaya = 0f
    private var anchoPartido = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val encontrado = BaseDatos.de(this).buscar(intent.getLongExtra("id", 0))
        if (encontrado == null) {
            finish()
            return
        }
        guion = encontrado
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContentView(R.layout.leer)
        quitarBarras()
        // Al girar, Android puede volver a sacarlas: se quitan otra vez.
        @Suppress("DEPRECATION")
        window.decorView.setOnSystemUiVisibilityChangeListener { visibles ->
            if (visibles and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION == 0) espera.post { quitarBarras() }
        }
        palabras = contarPalabras(guion.texto).coerceAtLeast(1)

        velocidad = Velocidad.leer(this)
        velocidad.pintar(botonVelocidad)
        botonVelocidad.setOnClickListener {
            velocidad = velocidad.siguiente()
            Velocidad.guardar(this, velocidad)
            velocidad.pintar(botonVelocidad)
        }
        boton.setOnClickListener { if (fase == Fase.PARADO) empezar() else parar() }
        volver.setOnClickListener { salir() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = salir()
        })

        // El guion se mueve solo: que un toque no lo desplace.
        findViewById<View>(R.id.ventana).setOnTouchListener { _, _ -> true }
        // Los dos lados se apartan del objetivo de la cámara, esté donde esté.
        findViewById<View>(R.id.capa).setOnApplyWindowInsetsListener { capa, margenes ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val hueco = margenes.displayCutout
                val lado = maxOf(hueco?.safeInsetLeft ?: 0, hueco?.safeInsetRight ?: 0)
                capa.setPadding(lado, 0, lado, 0)
            }
            margenes
        }
        texto.addOnLayoutChangeListener { _, izquierda, _, derecha, _, _, _, _, _ ->
            partirTexto(derecha - izquierda - texto.paddingLeft - texto.paddingRight)
            colocar()
        }
        pintar()
        punto.latir()
        giro = Giro(this) { tumbado -> alGirar(tumbado) }
    }

    override fun onResume() {
        super.onResume()
        if (!::giro.isInitialized) return
        giro.escuchar()
        espera.postDelayed({ quitarBarras() }, 300)
    }

    override fun onPause() {
        super.onPause()
        if (!::giro.isInitialized) return
        giro.dejar()
        acabar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) quitarBarras()
    }

    /** Pantalla completa: las barras del móvil taparían los botones. */
    @Suppress("DEPRECATION")
    private fun quitarBarras() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    /** De pie se vuelve a la cámara, salvo que se esté leyendo. */
    private fun alGirar(tumbado: Boolean) {
        if (tumbado || fase != Fase.PARADO) return
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    /** Vuelve a la lista: la pantalla de grabar se cierra también. */
    private fun salir() {
        setResult(RESULT_OK)
        finish()
    }

    // --- Lectura ---

    private fun empezar() {
        val ahora = SystemClock.elapsedRealtime()
        if (avance > 0f && avance < tope() + texto.lineHeight) {
            // Estaba parado a medias: sigue por donde iba, sin repetir la cuenta.
            fase = Fase.LEYENDO
        } else {
            avance = 0f
            relojMs = 0L
            fase = Fase.CUENTA
            inicioCuenta = ahora
        }
        pintar()
        if (latiendo) return
        latiendo = true
        anterior = ahora
        Choreographer.getInstance().postFrameCallback(fotograma)
    }

    /** Para solo el texto: el tiempo sigue corriendo. */
    private fun parar() {
        if (avance == 0f) return acabar()
        fase = Fase.PARADO
        pintar()
    }

    /** Se para todo: ha llegado al final, no había empezado o se sale. */
    private fun acabar() {
        latiendo = false
        Choreographer.getInstance().removeFrameCallback(fotograma)
        if (avance == 0f) relojMs = 0L
        fase = Fase.PARADO
        pintar()
    }

    private val fotograma = object : Choreographer.FrameCallback {
        override fun doFrame(ahora: Long) {
            val ahoraMs = SystemClock.elapsedRealtime()
            val paso = ahoraMs - anterior
            anterior = ahoraMs
            if (fase == Fase.CUENTA) {
                val pasado = ahoraMs - inicioCuenta
                relojMs = (pasado - DESTELLO_MS).coerceAtLeast(0)
                if (pasado >= TEXTO_MS) fase = Fase.LEYENDO
            } else {
                relojMs += paso
                if (fase == Fase.LEYENDO) {
                    val lineas = lineasPorSegundo(texto.lineCount, palabras) * velocidad.factor
                    avance += paso / 1000f * lineas * texto.lineHeight
                    // Un renglón más, para que dé tiempo a leer el último.
                    if (avance >= tope() + texto.lineHeight) return acabar()
                }
            }
            pintar()
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Hasta dónde sube el texto: la última línea, junto a la marca. */
    private fun tope(): Float {
        val lineas = texto.layout ?: return 0f
        return lineas.getLineTop(lineas.lineCount - 1).toFloat()
    }

    private fun mover() {
        val subido = avance.coerceIn(0f, tope())
        texto.translationY = -subido
        raya.translationY = sitioRaya - subido
    }

    private fun pintar() {
        mover()
        val pasado = SystemClock.elapsedRealtime() - inicioCuenta
        val contando = fase == Fase.CUENTA && pasado < FIN_CUENTA_MS
        cuenta.visibility = if (contando) View.VISIBLE else View.GONE
        if (contando) {
            val numero = if (pasado < 1000) "3" else if (pasado < 2000) "2" else "1"
            if (cuenta.text.toString() != numero) cuenta.text = numero
            cuenta.setTextColor(colorCuenta(pasado))
        }
        pintarReloj((relojMs / 1000).toInt())

        val enMarcha = fase != Fase.PARADO
        val nuevo = enMarcha to contando
        if (aspecto == nuevo) return
        aspecto = nuevo
        // El texto se atenúa para que se vea bien el número.
        texto.alpha = if (contando) .35f else 1f

        boton.setBackgroundResource(if (enMarcha) R.drawable.boton_parar else R.drawable.boton_grabar)
        boton.contentDescription =
            getString(if (enMarcha) R.string.parar_texto else R.string.empezar_texto)
        // Mientras se lee, solo queda el botón de parar.
        val otros = if (enMarcha && !contando) View.INVISIBLE else View.VISIBLE
        volver.visibility = otros
        botonVelocidad.visibility = otros
        botonVelocidad.isEnabled = !enMarcha
    }

    /** Un destello rojo cuando arranca el reloj, y otra vez blanco. */
    private fun colorCuenta(pasado: Long): Int {
        val blanco = getColor(R.color.texto)
        if (pasado < DESTELLO_MS) return blanco
        val vuelta = ((pasado - DESTELLO_MS - 350) / 200f).coerceIn(0f, 1f)
        return ArgbEvaluator().evaluate(vuelta, getColor(R.color.tiempo_pasado), blanco) as Int
    }

    private fun pintarReloj(segundos: Int) {
        val nuevo = segundos to (relojMs > 0)
        if (relojPintado == nuevo) return
        relojPintado = nuevo
        reloj.text = textoReloj(segundos)
        punto.backgroundTintList =
            ColorStateList.valueOf(getColor(colorTiempo(guion, segundos, nuevo.second)))
    }

    /** Corta las líneas por el sentido, en cuanto se sabe lo ancha que es la pantalla. */
    private fun partirTexto(ancho: Int) {
        if (ancho <= 0 || ancho == anchoPartido) return
        anchoPartido = ancho
        val lineas = repartir(guion.texto.trim(), ancho - 2f) { texto.paint.measureText(it) }
        texto.post { texto.text = conRojas(lineas.joinToString("\n")) }
    }

    /** La marca, a la altura de la primera línea; la raya, debajo de la última. */
    private fun colocar() {
        val lineas = texto.layout ?: return
        val densidad = resources.displayMetrics.density
        val marca = findViewById<View>(R.id.marca)
        val medidas = marca.layoutParams as FrameLayout.LayoutParams
        val alto = (texto.paint.descent() - texto.paint.ascent()).toInt()
        val arriba = texto.paddingTop + lineas.getLineBaseline(0) + texto.paint.ascent().toInt()
        if (medidas.topMargin != arriba || medidas.height != alto) {
            medidas.topMargin = arriba
            medidas.height = alto
            marca.post { marca.layoutParams = medidas }
        }
        val base = lineas.getLineBaseline(lineas.lineCount - 1) + texto.paint.descent()
        sitioRaya = texto.paddingTop + base + 19 * densidad
        mover()
    }
}
