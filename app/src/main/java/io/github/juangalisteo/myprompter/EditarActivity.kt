package io.github.juangalisteo.myprompter

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Pantalla 2: título y texto. Guarda sola al salir, para no perder nada. */
class EditarActivity : ComponentActivity() {

    private companion object {
        /** De la ventana del tiempo, en dp. */
        const val ANCHO_TIEMPO = 208 + 48
        const val REBOTE_MS = 300L
    }

    private val datos by lazy { BaseDatos.de(this) }
    private val titulo by lazy { findViewById<EditText>(R.id.titulo) }
    private val texto by lazy { findViewById<EditText>(R.id.texto) }

    private val tituloCortado by lazy { findViewById<TextView>(R.id.tituloCortado) }

    private var guion = Guion()

    /** El tiempo que se ha puesto con el reloj, en segundos. */
    private var tiempo = MINUTO

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.editar)

        val id = savedInstanceState?.getLong("id") ?: intent.getLongExtra("id", 0)
        guion = datos.buscar(id) ?: Guion()
        if (savedInstanceState == null) {
            titulo.setText(guion.titulo)
            texto.setText(guion.texto)
        }
        prepararNombre()
        tiempo = savedInstanceState?.getInt("tiempo") ?: guion.segundos
        findViewById<View>(R.id.reloj).setOnClickListener { elegirTiempo() }
        findViewById<View>(R.id.mover).setOnClickListener {
            Mover.activar(this, !Mover.activado(this))
            pintarMover()
        }
        pintarMover()

        prepararMenuTexto()
        texto.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refrescar()
        })

        findViewById<View>(R.id.volver).setOnClickListener { finish() }
        findViewById<View>(R.id.listo).setOnClickListener {
            if (hayTexto(R.string.falta_texto_guardar)) finish()
        }
        findViewById<View>(R.id.borrar).setOnClickListener { vaciar() }
        findViewById<View>(R.id.grabar).setOnClickListener { grabar() }
        findViewById<View>(R.id.pegar).setOnClickListener { pegar() }
    }

    override fun onResume() {
        super.onResume()
        ListaActivity.avisoPendiente?.let { mostrarAviso(it) }
        ListaActivity.avisoPendiente = null
        // Al volver de grabar, el guion puede haber pasado a «Hechos».
        datos.buscar(guion.id)?.let { guion = guion.copy(hecho = it.hecho) }
        refrescar()
    }

    override fun onPause() {
        super.onPause()
        guardar()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("id", guion.id)
        outState.putInt("tiempo", tiempo)
    }

    /** El guion tal como está ahora en pantalla. */
    private fun actual(): Guion {
        val cuerpo = texto.text.toString().trim()
        return guion.copy(
            titulo = titulo.text.toString().trim()
                .ifEmpty { cuerpo.lineSequence().first().take(40) },
            texto = cuerpo,
            segundos = tiempo,
        )
    }

    /** El icono de mover: gris, bloqueado; verde, al grabar se puede arrastrar el teleprompter. */
    private fun pintarMover() {
        val activado = Mover.activado(this)
        findViewById<ImageButton>(R.id.mover).apply {
            imageTintList = ColorStateList.valueOf(
                getColor(if (activado) R.color.tiempo_bien else R.color.tiempo_libre)
            )
            contentDescription =
                getString(if (activado) R.string.mover_activado else R.string.mover_bloqueado)
        }
    }

    /** Dos ruedas, minutos y segundos, puestas en el tiempo que tiene ahora. */
    private fun elegirTiempo() {
        val dentro = layoutInflater.inflate(R.layout.tiempo, null)
        val minutos = dentro.findViewById<Rueda>(R.id.minutos)
        val segundos = dentro.findViewById<Rueda>(R.id.segundos)
        minutos.preparar(60, tiempo / 60, vueltas = false)
        segundos.preparar(60, tiempo % 60, vueltas = true)
        val teclado = getSystemService(InputMethodManager::class.java)
        val minutosEscritos = dentro.findViewById<EditText>(R.id.minutosEscritos)
        val segundosEscritos = dentro.findViewById<EditText>(R.id.segundosEscritos)
        dejarEscribir(minutos, minutosEscritos) { segundos.alTocarElCentro?.invoke() }
        dejarEscribir(segundos, segundosEscritos) { teclado.hideSoftInputFromWindow(it.windowToken, 0) }
        val ventana = AlertDialog.Builder(this).setView(dentro).create()
        dentro.findViewById<View>(R.id.cancelar).setOnClickListener { ventana.dismiss() }
        dentro.findViewById<View>(R.id.aceptar).setOnClickListener {
            // Vale lo que se esté escribiendo, aunque no se haya cerrado el teclado.
            val nuevo = escritoO(minutosEscritos, minutos) * 60 + escritoO(segundosEscritos, segundos)
            if (nuevo > 0) tiempo = nuevo
            ventana.dismiss()
        }
        ventana.show()
        // El fondo de las ventanas deja 24 dp a cada lado.
        ventana.window?.setLayout(
            (ANCHO_TIEMPO * resources.displayMetrics.density).toInt(), WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    /** Al tocar el número del centro de la [rueda], se escribe en [cuadro] con el teclado. */
    private fun dejarEscribir(rueda: Rueda, cuadro: EditText, alAcabar: (View) -> Unit) {
        var abierto = 0L
        rueda.alTocarElCentro = {
            abierto = SystemClock.uptimeMillis()
            cuadro.setText(rueda.valor.toString())
            cuadro.visibility = View.VISIBLE
            rueda.visibility = View.INVISIBLE
            cuadro.requestFocus()
            cuadro.selectAll()
            cuadro.post { getSystemService(InputMethodManager::class.java).showSoftInput(cuadro, 0) }
        }
        val dejar = {
            if (cuadro.visibility == View.VISIBLE) {
                rueda.poner(escritoO(cuadro, rueda))
                rueda.visibility = View.VISIBLE
                cuadro.visibility = View.GONE
            }
        }
        cuadro.setOnFocusChangeListener { _, dentro -> if (!dentro) dejar() }
        // Al soltar la tecla ya se está en el siguiente número: que no lo cierre.
        cuadro.setOnKeyListener { _, tecla, evento ->
            tecla == KeyEvent.KEYCODE_ENTER && evento.action == KeyEvent.ACTION_UP
        }
        cuadro.setOnEditorActionListener { _, _, tecla ->
            // El mismo toque que pasa de los minutos a los segundos no cuenta también para estos.
            val cuando = tecla?.downTime ?: SystemClock.uptimeMillis()
            if (cuando - abierto > REBOTE_MS) {
                alAcabar(cuadro)
                dejar()
            }
            true
        }
    }

    /** Lo escrito en [cuadro], hasta 59; si no se está escribiendo o está en blanco, lo de la [rueda]. */
    private fun escritoO(cuadro: EditText, rueda: Rueda): Int =
        cuadro.text.toString().toIntOrNull()?.takeIf { cuadro.visibility == View.VISIBLE }?.coerceAtMost(59)
            ?: rueda.valor

    /** Un nombre largo se corta con «…» antes del tiempo, menos mientras se escribe. */
    private fun prepararNombre() {
        titulo.setOnFocusChangeListener { _, _ -> cortarNombre() }
        titulo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = cortarNombre()
        })
        cortarNombre()
    }

    private fun cortarNombre() {
        val cortado = !titulo.hasFocus()
        tituloCortado.text = titulo.text.toString()
        tituloCortado.visibility = if (cortado) View.VISIBLE else View.GONE
        titulo.setTextColor(if (cortado) Color.TRANSPARENT else getColor(R.color.texto))
    }

    private fun guardar() {
        val nuevo = actual()
        if (nuevo.texto.isEmpty() && nuevo.titulo.isEmpty()) {
            // Se ha dejado en blanco: al salir se quita de la lista, y allí se puede deshacer.
            if (isFinishing && guion.id != 0L) {
                ListaActivity.recienEliminado = datos.buscar(guion.id)
                datos.borrar(guion.id)
            }
            return
        }
        // Sin cambios no se guarda: puede haber llegado del PC uno más nuevo.
        if (guion.id != 0L && nuevo == guion) return
        guion = nuevo.copy(id = datos.guardar(nuevo))
    }

    /** Si no hay texto, lo avisa y devuelve falso. */
    private fun hayTexto(aviso: Int): Boolean {
        val hay = contarPalabras(texto.text.toString()) > 0
        if (!hay) mostrarAviso(aviso)
        return hay
    }

    private fun grabar() {
        if (!hayTexto(R.string.falta_texto)) return
        guardar()
        startActivity(Intent(this, GrabarActivity::class.java).putExtra("id", guion.id))
    }

    /** Mete en el recuadro el texto que haya copiado en el móvil. */
    private fun pegar() {
        val copiado = getSystemService(ClipboardManager::class.java).primaryClip
        val nuevo = if (copiado != null && copiado.itemCount > 0) {
            copiado.getItemAt(0).coerceToText(this).toString().trim()
        } else {
            ""
        }
        if (nuevo.isEmpty()) {
            mostrarAviso(R.string.nada_copiado)
        } else {
            texto.setText(nuevo)
        }
    }

    /** Deja el nombre y el texto en blanco, sin salir de la pantalla. */
    private fun vaciar() {
        val nombre = titulo.text.toString()
        val cuerpo = texto.text.toString()
        if (nombre.isEmpty() && cuerpo.isEmpty()) return
        titulo.setText("")
        texto.setText("")
        mostrarAviso(R.string.guion_vacio) {
            titulo.setText(nombre)
            texto.setText(cuerpo)
        }
    }

    /** Al mantener pulsado el texto: copiarlo entero, seleccionar un trozo o eliminarlo. */
    @SuppressLint("ClickableViewAccessibility")
    private fun prepararMenuTexto() {
        var toque = 0 to 0
        var seleccionar = false
        texto.setOnTouchListener { _, evento ->
            toque = evento.rawX.toInt() to evento.rawY.toInt()
            false
        }
        texto.setOnLongClickListener {
            if (seleccionar || texto.text.isEmpty() || texto.hasSelection()) {
                // Aquí manda Android: seleccionar palabras o pegar.
                seleccionar = false
                return@setOnLongClickListener false
            }
            mostrarMenu(
                texto,
                listOf(
                    Opcion(R.string.copiar, R.drawable.ic_copiar) {
                        copiarTexto(texto.text.toString())
                        mostrarAviso(R.string.copiado)
                    },
                    Opcion(R.string.seleccionar, R.drawable.ic_seleccionar) {
                        seleccionar = true
                        texto.requestFocus()
                        // Espera a que se cierre el menú.
                        texto.postDelayed({ texto.performLongClick() }, 150)
                    },
                    Opcion(R.string.eliminar, R.drawable.ic_papelera, peligro = true) {
                        val anterior = texto.text.toString()
                        texto.setText("")
                        mostrarAviso(R.string.texto_eliminado) { texto.setText(anterior) }
                    },
                ),
                toque,
            )
            true
        }
    }

    /** Los botones que dependen del texto. */
    private fun refrescar() {
        findViewById<View>(R.id.pegar).visibility =
            if (texto.text.isEmpty()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.grabar)
            .setText(if (guion.hecho) R.string.volver_a_grabar else R.string.grabar)
    }
}
