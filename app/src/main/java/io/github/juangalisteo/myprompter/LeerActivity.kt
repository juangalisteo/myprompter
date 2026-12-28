package io.github.juangalisteo.myprompter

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
        /** Lo que tarda en subir el texto la primera vez, para colocarse. */
        const val AIRE_MS = 1500L
    }

    private val texto by lazy { findViewById<TextView>(R.id.guion) }
    private val raya by lazy { findViewById<View>(R.id.raya) }
    private val boton by lazy { findViewById<ImageButton>(R.id.boton) }
    private val botonVelocidad by lazy { findViewById<TextView>(R.id.velocidad) }
    private val volver by lazy { findViewById<View>(R.id.volver) }

    private val espera = Handler(Looper.getMainLooper())
    private lateinit var giro: Giro
    private var velocidad = Velocidad.NORMAL
    private var palabras = 1
    private var leyendo = false

    /** Lo que ha subido el texto, en píxeles, y el momento del último fotograma. */
    private var avance = 0f
    private var anterior = 0L
    private var sitioRaya = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val guion = BaseDatos.de(this).buscar(intent.getLongExtra("id", 0))
        if (guion == null) {
            finish()
            return
        }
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
        texto.text = guion.texto.trimEnd()
        palabras = contarPalabras(guion.texto).coerceAtLeast(1)

        velocidad = Velocidad.leer(this)
        velocidad.pintar(botonVelocidad)
        botonVelocidad.setOnClickListener {
            velocidad = velocidad.siguiente()
            Velocidad.guardar(this, velocidad)
            velocidad.pintar(botonVelocidad)
        }
        boton.setOnClickListener { if (leyendo) parar() else empezar() }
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
        texto.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> colocar() }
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
        parar()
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
        if (tumbado || leyendo) return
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
        // Si ya había terminado, se empieza otra vez desde el principio.
        if (avance >= tope()) mover(0f)
        leyendo = true
        pintarBotones()
        espera.postDelayed({
            anterior = SystemClock.elapsedRealtime()
            Choreographer.getInstance().postFrameCallback(fotograma)
        }, if (avance == 0f) AIRE_MS else 0L)
    }

    private fun parar() {
        leyendo = false
        espera.removeCallbacksAndMessages(null)
        Choreographer.getInstance().removeFrameCallback(fotograma)
        pintarBotones()
    }

    private val fotograma = object : Choreographer.FrameCallback {
        override fun doFrame(ahora: Long) {
            val ahoraMs = SystemClock.elapsedRealtime()
            val lineas = lineasPorSegundo(texto.lineCount, palabras) * velocidad.factor
            mover(avance + (ahoraMs - anterior) / 1000f * lineas * texto.lineHeight)
            anterior = ahoraMs
            if (avance >= tope()) parar() else Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Hasta dónde sube el texto: la última línea, junto a la marca. */
    private fun tope(): Float {
        val lineas = texto.layout ?: return 0f
        return lineas.getLineTop(lineas.lineCount - 1).toFloat()
    }

    private fun mover(cuanto: Float) {
        avance = cuanto.coerceIn(0f, tope())
        texto.translationY = -avance
        raya.translationY = sitioRaya - avance
    }

    /** Mientras se lee, solo queda el botón de parar. */
    private fun pintarBotones() {
        boton.setBackgroundResource(if (leyendo) R.drawable.boton_parar else R.drawable.boton_grabar)
        boton.contentDescription =
            getString(if (leyendo) R.string.parar_texto else R.string.empezar_texto)
        val otros = if (leyendo) View.INVISIBLE else View.VISIBLE
        volver.visibility = otros
        botonVelocidad.visibility = otros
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
        mover(avance)
    }
}
