package io.github.juangalisteo.myprompter

import android.Manifest
import android.animation.ArgbEvaluator
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.MediaController
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import java.io.File
import java.util.concurrent.Executors

/**
 * Pantalla 3: graba con la cámara frontal mientras el guion sube solo.
 * El texto es una capa de la pantalla, así que nunca sale en el vídeo.
 */
class GrabarActivity : ComponentActivity() {

    private companion object {
        const val LINEAS_VISIBLES = 4

        /** Lo que tarda en irse el 1 desde que empieza a grabar. */
        const val FIN_CUENTA_MS = 667L

        /** Lo que tarda en subir el texto desde que empieza a grabar. */
        const val AIRE_MS = 1500L

        /** Lo que tarda en empezar a grabar desde que sale el 1. */
        const val ESPERA_MS = 333L
    }

    private enum class Estado { ESPERA, CUENTA, GRABANDO, CERRANDO, REVISION, GUARDANDO }

    private val camara by lazy { findViewById<PreviewView>(R.id.camara) }
    private val texto by lazy { findViewById<TextView>(R.id.guion) }
    private val raya by lazy { findViewById<View>(R.id.raya) }
    private val cuenta by lazy { findViewById<TextView>(R.id.cuenta) }
    private val reloj by lazy { findViewById<TextView>(R.id.reloj) }
    private val punto by lazy { findViewById<ImageView>(R.id.punto) }
    private val volver by lazy { findViewById<View>(R.id.volver) }
    private val botonVelocidad by lazy { findViewById<TextView>(R.id.velocidad) }
    private val pausa by lazy { findViewById<ImageButton>(R.id.pausa) }
    private val boton by lazy { findViewById<ImageButton>(R.id.boton) }
    private val video by lazy { findViewById<VideoView>(R.id.video) }

    private lateinit var guion: Guion
    private var palabras = 1
    private var estado = Estado.ESPERA
    private var velocidad = Velocidad.NORMAL
    private var proveedor: ProcessCameraProvider? = null
    private var captura: VideoCapture<Recorder>? = null
    private var grabacion: Recording? = null
    private var toma: File? = null
    /** Momento en que la cámara empieza a grabar: desde ahí cuenta el reloj. */
    private var inicioVideo = 0L

    /** Momento en que empieza a subir el texto. Vale 0 mientras no ha llegado. */
    private var inicio = 0L
    private var cancelada = false

    /** Momento en que se paró el texto. Vale 0 si está subiendo. */
    private var pausadaDesde = 0L

    /** Lo que marca el reloj y si está en marcha: solo se repinta si cambia. */
    private var relojPintado: Pair<Int, Boolean>? = null

    /** Altura de la raya del final cuando el texto no se ha movido. */
    private var sitioRaya = 0f

    /** La revisión estaba en marcha al salir de la app: hay que reanudarla al volver. */
    private var reanudarVideo = false
    private var posicionVideo = 0

    private val espera = Handler(Looper.getMainLooper())
    private val disco = Executors.newSingleThreadExecutor()

    private val pedirPermisos =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (tienePermisos()) prepararCamara() else avisarPermisos()
        }

    /** Al tumbar el móvil se pasa al teleprompter en horizontal, sin cámara. */
    private val leer = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // Se ha salido con el botón de volver, no poniendo el móvil de pie.
        if (it.resultCode == RESULT_OK) finish()
    }
    private lateinit var giro: Giro

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val encontrado = BaseDatos.de(this).buscar(intent.getLongExtra("id", 0))
        if (encontrado == null || contarPalabras(encontrado.texto) == 0) {
            Toast.makeText(this, R.string.falta_texto, Toast.LENGTH_SHORT).show()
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
        setContentView(R.layout.grabar)
        carpetaTomas().listFiles()?.forEach { it.delete() }

        // Así se ve el encuadre exacto que se graba, sin recortes.
        camara.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        camara.scaleType = PreviewView.ScaleType.FIT_CENTER
        prepararTexto()
        pintarReloj(0)

        boton.isEnabled = false
        boton.setOnClickListener { pulsarBoton() }
        volver.setOnClickListener { atras() }
        pausa.setOnClickListener { pausarOSeguir() }
        velocidad = Velocidad.leer(this)
        velocidad.pintar(botonVelocidad)
        botonVelocidad.setOnClickListener {
            velocidad = velocidad.siguiente()
            Velocidad.guardar(this, velocidad)
            velocidad.pintar(botonVelocidad)
        }
        findViewById<View>(R.id.repetir).setOnClickListener { preguntarDescartar { repetir() } }
        findViewById<View>(R.id.guardar).setOnClickListener { guardarToma() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = atras()
        })

        giro = Giro(this) { tumbado -> alGirar(tumbado) }
        if (tienePermisos()) prepararCamara() else pedirPermisos.launch(permisos())
    }

    private fun alGirar(tumbado: Boolean) {
        // Con la cuenta atrás, la toma o la revisión en marcha, girar no hace nada.
        if (!tumbado || estado != Estado.ESPERA) return
        leer.launch(Intent(this, LeerActivity::class.java).putExtra("id", guion.id))
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    override fun onResume() {
        super.onResume()
        if (::giro.isInitialized) {
            giro.escuchar()
            // Pudo cambiarse en horizontal.
            velocidad = Velocidad.leer(this)
            velocidad.pintar(botonVelocidad)
        }
        // Si se dieron los permisos desde los ajustes del móvil, seguimos.
        if (::guion.isInitialized && proveedor == null && tienePermisos()) prepararCamara()
        // Al volver de segundo plano, la revisión sigue donde estaba.
        if (estado == Estado.REVISION) {
            video.seekTo(posicionVideo)
            if (reanudarVideo) video.start()
            reanudarVideo = false
        }
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) ajustarPantalla()
    }

    /** Pantalla completa al grabar; al revisar, con la barra del móvil para que no tape los botones. */
    @Suppress("DEPRECATION")
    private fun ajustarPantalla() {
        if (estado == Estado.REVISION || estado == Estado.GUARDANDO) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            return
        }
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    override fun onPause() {
        super.onPause()
        if (::giro.isInitialized) giro.dejar()
        // Fuera de la app no debe seguir sonando la revisión. Se hace aquí y no en onStop()
        // porque, al llegar allí, Android ya ha cerrado el reproductor.
        if (estado == Estado.REVISION) {
            reanudarVideo = reanudarVideo || video.isPlaying
            video.pause()
            posicionVideo = video.currentPosition
        }
    }

    override fun onStop() {
        super.onStop()
        // Una llamada o salir de la app: se corta la toma, pero no se pierde.
        if (estado == Estado.CUENTA) volverAEspera()
        if (estado == Estado.GRABANDO) parar()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (estado == Estado.REVISION || estado == Estado.GUARDANDO) video.stopPlayback()
        espera.removeCallbacksAndMessages(null)
        Choreographer.getInstance().removeFrameCallback(fotograma)
        grabacion?.close()
        disco.shutdown()
    }

    // --- Permisos ---

    private fun permisos(): Array<String> {
        val lista = mutableListOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            lista += Manifest.permission.WRITE_EXTERNAL_STORAGE
        }
        return lista.toTypedArray()
    }

    private fun tienePermisos() = permisos().all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun avisarPermisos() {
        AlertDialog.Builder(this)
            .setMessage(R.string.permisos)
            .setCancelable(false)
            .setNegativeButton(R.string.volver) { _, _ -> finish() }
            .setPositiveButton(R.string.abrir_ajustes) { _, _ ->
                val app = Uri.fromParts("package", packageName, null)
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
            }
            .show()
    }

    // --- Cámara ---

    private fun prepararCamara() {
        val futuro = ProcessCameraProvider.getInstance(this)
        futuro.addListener({
            if (isDestroyed) return@addListener
            try {
                proveedor = futuro.get()
                encenderCamara()
            } catch (e: Exception) {
                avisar(R.string.sin_camara)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun encenderCamara() {
        val actual = proveedor ?: return
        try {
            val formato = ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .build()
            val vista = Preview.Builder().setResolutionSelector(formato).build()
            vista.setSurfaceProvider(camara.surfaceProvider)

            val calidad = QualitySelector.from(
                Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.FHD)
            )
            val nueva = VideoCapture.withOutput(
                Recorder.Builder().setQualitySelector(calidad).build()
            )
            val frontal = CameraSelector.DEFAULT_FRONT_CAMERA
            val elegida =
                if (actual.hasCamera(frontal)) frontal else CameraSelector.DEFAULT_BACK_CAMERA

            actual.unbindAll()
            actual.bindToLifecycle(this, elegida, vista, nueva)
            captura = nueva
            boton.isEnabled = true
        } catch (e: Exception) {
            boton.isEnabled = false
            avisar(R.string.sin_camara)
        }
    }

    // --- Grabación ---

    private fun pulsarBoton() {
        when (estado) {
            Estado.ESPERA -> contar()
            Estado.CUENTA -> volverAEspera()
            Estado.GRABANDO -> parar()
            else -> Unit
        }
    }

    /**
     * Cuenta atrás: 3, 2, 1. La cámara empieza a grabar un tercio de segundo después de
     * salir el 1, que lo avisa con un destello rojo. El texto arranca poco después.
     */
    private fun contar() {
        estado = Estado.CUENTA
        cancelada = false
        inicio = 0L
        ponerBoton(parar = true)
        // La velocidad se elige antes: ya no cambia en esta toma.
        botonVelocidad.isEnabled = false
        mostrarCuenta("3")
        espera.postDelayed({ mostrarCuenta("2") }, 1000)
        espera.postDelayed({ mostrarCuenta("1") }, 2000)
        espera.postDelayed({ empezar() }, 2000 + ESPERA_MS)
    }

    /** Se llama cuando la cámara ya está grabando de verdad: arranca el reloj. */
    private fun terminarCuenta() {
        inicioVideo = SystemClock.elapsedRealtime()
        Choreographer.getInstance().postFrameCallback(fotograma)
        espera.postDelayed({
            cuenta.visibility = View.GONE
            // Escondidos mientras se lee, para no tocarlos sin querer.
            volver.visibility = View.INVISIBLE
            botonVelocidad.visibility = View.INVISIBLE
        }, FIN_CUENTA_MS)
        espera.postDelayed({
            inicio = SystemClock.elapsedRealtime()
            pausa.visibility = View.VISIBLE
        }, AIRE_MS)
    }

    /** Para solo el texto, o lo sigue por donde iba. El vídeo y el tiempo no se paran. */
    private fun pausarOSeguir() {
        if (estado != Estado.GRABANDO) return
        val ahora = SystemClock.elapsedRealtime()
        if (pausadaDesde == 0L) {
            pausadaDesde = ahora
        } else {
            inicio += ahora - pausadaDesde
            pausadaDesde = 0L
        }
        ponerPausa(seguir = pausadaDesde != 0L)
    }

    private fun ponerPausa(seguir: Boolean) {
        pausa.isEnabled = true
        pausa.setImageResource(if (seguir) R.drawable.ic_continuar else R.drawable.ic_pausa)
        pausa.contentDescription = getString(if (seguir) R.string.continuar else R.string.pausa)
    }

    private fun quitarPausa() {
        pausadaDesde = 0L
        pausa.visibility = View.INVISIBLE
        ponerPausa(seguir = false)
    }

    /**
     * Destello del 1 cuando la cámara ya graba: rojo y, enseguida, otra vez blanco. Se pinta
     * con el tiempo real, así se ve aunque el ahorro de batería quite las animaciones.
     */
    private fun pintarDestello(pasadoMs: Long) {
        val vuelta = ((pasadoMs - 350) / 200f).coerceIn(0f, 1f)
        val color = ArgbEvaluator()
            .evaluate(vuelta, getColor(R.color.tiempo_pasado), getColor(R.color.texto)) as Int
        cuenta.setTextColor(color)
    }

    private fun mostrarCuenta(valor: String) {
        cuenta.text = valor
        cuenta.setTextColor(getColor(R.color.texto))
        cuenta.visibility = View.VISIBLE
    }

    private fun quitarCuenta() {
        espera.removeCallbacksAndMessages(null)
        cuenta.visibility = View.GONE
    }

    private fun volverAEspera() {
        quitarCuenta()
        Choreographer.getInstance().removeFrameCallback(fotograma)
        estado = Estado.ESPERA
        quitarPausa()
        volver.visibility = View.VISIBLE
        botonVelocidad.visibility = View.VISIBLE
        botonVelocidad.isEnabled = true
        ponerBoton(parar = false)
        moverTexto(0f)
        pintarReloj(0)
    }

    @SuppressLint("MissingPermission")
    private fun empezar() {
        val actual = captura
        if (actual == null || !tienePermisos()) {
            volverAEspera()
            return
        }
        val archivo = File(carpetaTomas(), "toma_${System.currentTimeMillis()}.mp4")
        toma = archivo
        estado = Estado.GRABANDO
        try {
            grabacion = actual.output
                .prepareRecording(this, FileOutputOptions.Builder(archivo).build())
                .withAudioEnabled()
                .start(ContextCompat.getMainExecutor(this)) { alGrabar(it) }
        } catch (e: Exception) {
            avisar(R.string.error_grabar)
            volverAEspera()
        }
    }

    private fun alGrabar(evento: VideoRecordEvent) {
        if (isDestroyed) return
        when (evento) {
            is VideoRecordEvent.Start -> if (estado == Estado.GRABANDO) terminarCuenta()
            is VideoRecordEvent.Finalize -> {
                grabacion = null
                quitarCuenta()
                if (cancelada || inicio == 0L) {
                    // Se paró antes de que arrancara el texto: no hay toma que revisar.
                    toma?.delete()
                    toma = null
                    if (!cancelada) avisar(R.string.error_grabar)
                    volverAEspera()
                    return
                }
                Choreographer.getInstance().removeFrameCallback(fotograma)
                // Si se cortó por salir de la app o por falta de espacio, la toma suele servir.
                val aprovechable = !evento.hasError() ||
                    evento.error == VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE ||
                    evento.error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE
                val archivo = toma
                if (aprovechable && archivo != null && archivo.length() > 0) {
                    revisar(archivo)
                } else {
                    avisar(R.string.error_grabar)
                    volverAEspera()
                }
            }
            else -> Unit
        }
    }

    private fun parar() {
        estado = Estado.CERRANDO
        cancelada = inicio == 0L
        quitarCuenta()
        quitarPausa()
        Choreographer.getInstance().removeFrameCallback(fotograma)
        grabacion?.stop()
    }

    // --- Texto ---

    /** Coloca la primera línea junto a la marca de lectura. */
    private fun prepararTexto() {
        val densidad = resources.displayMetrics.density
        val margen = (6 * densidad).toInt()
        // Sin renglones vacíos al final, para que la raya quede junto a la última frase.
        texto.text = conRojas(guion.texto.trimEnd())
        // De diez minutos en adelante, el tiempo tiene una cifra más.
        val cifra = if (segundosGuion(guion.texto) >= 540 || guion.segundos >= 600) (10 * densidad).toInt() else 0
        texto.setPadding(texto.paddingLeft, margen, texto.paddingRight + cifra, margen)

        palabras = contarPalabras(guion.texto).coerceAtLeast(1)

        val marca = findViewById<View>(R.id.marca)
        texto.post {
            // Las líneas, parecidas de largo y cortadas por el sentido, como en horizontal.
            val ancho = texto.width - texto.paddingLeft - texto.paddingRight - 2f
            val lineas = repartir(guion.texto.trimEnd(), ancho) { texto.paint.measureText(it) }
            texto.text = conRojas(lineas.joinToString("\n"))
        }
        texto.post {
            val medidas = marca.layoutParams as FrameLayout.LayoutParams
            medidas.topMargin = margen
            findViewById<View>(R.id.tiempo).apply {
                layoutParams = (layoutParams as FrameLayout.LayoutParams).apply { topMargin = margen }
            }
            medidas.height = texto.lineHeight
            marca.layoutParams = medidas
            colocarRaya(margen, densidad)
            // Solo se ven 4 líneas, la última desvanecida, para que el texto no tape la cara.
            val ventana = findViewById<View>(R.id.ventana)
            ventana.layoutParams = ventana.layoutParams.apply {
                height = margen + texto.lineHeight * LINEAS_VISIBLES + margen
            }
        }
        // El guion se mueve solo: que un toque no lo desplace.
        findViewById<View>(R.id.ventana).setOnTouchListener { _, _ -> true }

        colocarPanel()
    }

    /** La raya del final: debajo de la última línea y siempre igual de larga. */
    private fun colocarRaya(margen: Int, densidad: Float) {
        val lineas = texto.layout ?: return
        val ultima = lineas.lineCount - 1
        val base = lineas.getLineBaseline(ultima) + texto.paint.descent()
        sitioRaya = margen + base + 19 * densidad
        moverTexto(texto.translationY)
    }

    /** El texto y la raya del final suben a la vez. */
    private fun moverTexto(altura: Float) {
        texto.translationY = altura
        raya.translationY = sitioRaya + altura
    }

    /** El panel empieza donde empieza la imagen de la cámara, y el texto, por debajo del objetivo. */
    private fun colocarPanel() {
        val panel = findViewById<View>(R.id.panel)
        val lugar = IntArray(2)
        val aire = (26 * resources.displayMetrics.density).toInt()
        camara.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            // La cámara, a lo ancho y en 16:9, deja una franja negra arriba y otra abajo.
            val franja = ((camara.height - camara.width * 16 / 9) / 2).coerceAtLeast(0)
            val objetivo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                window.decorView.rootWindowInsets?.displayCutout?.safeInsetTop ?: 0
            } else {
                0
            }
            val sitio = maxOf(objetivo - franja, aire)
            val medidas = panel.layoutParams as FrameLayout.LayoutParams
            if (panel.paddingTop != sitio || medidas.topMargin != franja) panel.post {
                panel.setPadding(0, sitio, 0, 0)
                panel.layoutParams = medidas.apply { topMargin = franja }
            }
        }
        // Suelto, baja hasta justo encima de los botones, para no taparlos nunca.
        Mover.preparar(panel, findViewById(R.id.ventana)) {
            pausa.getLocationOnScreen(lugar)
            (lugar[1] - aire - panel.height - panel.top).toFloat()
        }
    }

    /** Mueve el texto en cada fotograma según el tiempo real transcurrido. */
    private val fotograma = object : Choreographer.FrameCallback {
        override fun doFrame(ahora: Long) {
            val ahoraMs = SystemClock.elapsedRealtime()
            if (inicio == 0L) pintarDestello(ahoraMs - inicioVideo)
            val lineas = texto.layout
            if (lineas != null && inicio != 0L) {
                // Con el texto parado, el vídeo y el tiempo siguen.
                val hasta = if (pausadaDesde != 0L) pausadaDesde else ahoraMs
                val avance = (hasta - inicio) / 1000f *
                    lineasPorSegundo(texto.lineCount, palabras) * velocidad.factor * texto.lineHeight
                val ultima = lineas.getLineTop(lineas.lineCount - 1).toFloat()
                moverTexto(-avance.coerceAtMost(ultima))
            }
            pintarReloj(((ahoraMs - inicioVideo) / 1000).toInt())
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun pintarReloj(segundos: Int) {
        val nuevo = segundos to (estado == Estado.GRABANDO)
        if (relojPintado == nuevo) return
        relojPintado = nuevo
        reloj.text = textoReloj(segundos)
        punto.pintarPunto(colorTiempo(guion, segundos, nuevo.second))
    }

    private fun ponerBoton(parar: Boolean) {
        boton.setBackgroundResource(if (parar) R.drawable.boton_parar else R.drawable.boton_grabar)
        boton.contentDescription =
            getString(if (parar) R.string.parar_descripcion else R.string.grabar_descripcion)
    }

    // --- Revisión de la toma ---

    private fun revisar(archivo: File) {
        estado = Estado.REVISION
        ajustarPantalla()
        proveedor?.unbindAll()
        captura = null
        boton.isEnabled = false
        findViewById<View>(R.id.capaCamara).visibility = View.GONE
        findViewById<View>(R.id.capaRevision).visibility = View.VISIBLE

        val mandos = MediaController(this)
        mandos.setAnchorView(video)
        video.setMediaController(mandos)
        video.setOnErrorListener { _, _, _ ->
            avisar(R.string.error_grabar)
            true
        }
        reanudarVideo = false
        posicionVideo = 0
        video.setVideoURI(Uri.fromFile(archivo))
        // Si la toma se cierra estando ya en segundo plano, no se reproduce hasta volver.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            video.start()
        } else {
            reanudarVideo = true
        }
    }

    private fun repetir() {
        reanudarVideo = false
        video.stopPlayback()
        toma?.delete()
        toma = null
        findViewById<View>(R.id.capaRevision).visibility = View.GONE
        findViewById<View>(R.id.capaCamara).visibility = View.VISIBLE
        volverAEspera()
        ajustarPantalla()
        encenderCamara()
    }

    private fun guardarToma() {
        val archivo = toma ?: return
        if (estado != Estado.REVISION) return
        estado = Estado.GUARDANDO
        video.pause()
        val botonGuardar = findViewById<TextView>(R.id.guardar)
        val disquete = botonGuardar.foreground
        botonGuardar.foreground = null
        botonGuardar.setText(R.string.guardando)
        disco.execute {
            val bien = try {
                Galeria.guardar(applicationContext, archivo, guion.titulo)
                BaseDatos.de(applicationContext).marcarHecho(guion.id)
                archivo.delete()
                true
            } catch (e: Exception) {
                false
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (bien) {
                    ListaActivity.avisoPendiente = R.string.guardado
                    finish()
                } else {
                    estado = Estado.REVISION
                    botonGuardar.text = ""
                    botonGuardar.foreground = disquete
                    avisar(R.string.error_guardar)
                }
            }
        }
    }

    private fun preguntarDescartar(accion: () -> Unit) {
        if (estado != Estado.REVISION) return
        AlertDialog.Builder(this)
            .setMessage(R.string.descartar_pregunta)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.descartar) { _, _ -> accion() }
            .show()
    }

    private fun atras() {
        when (estado) {
            Estado.ESPERA -> finish()
            Estado.CUENTA -> volverAEspera()
            Estado.GRABANDO -> parar()
            Estado.REVISION -> preguntarDescartar {
                toma?.delete()
                finish()
            }
            Estado.CERRANDO, Estado.GUARDANDO -> Unit
        }
    }

    private fun carpetaTomas() = File(noBackupFilesDir, "tomas").apply { mkdirs() }

    private fun avisar(mensaje: Int) {
        Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()
    }
}
