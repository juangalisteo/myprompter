package io.github.juangalisteo.myprompter

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Pantalla 2: título y texto. Guarda sola al salir, para no perder nada. */
class EditarActivity : ComponentActivity() {

    private val datos by lazy { BaseDatos.de(this) }
    private val titulo by lazy { findViewById<EditText>(R.id.titulo) }
    private val texto by lazy { findViewById<EditText>(R.id.texto) }

    private val tiempo by lazy { findViewById<EditText>(R.id.tiempo) }
    private val tituloCortado by lazy { findViewById<TextView>(R.id.tituloCortado) }

    private var guion = Guion()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.editar)

        val id = savedInstanceState?.getLong("id") ?: intent.getLongExtra("id", 0)
        guion = datos.buscar(id) ?: Guion()
        if (savedInstanceState == null) {
            titulo.setText(guion.titulo)
            texto.setText(guion.texto)
            tiempo.setText(textoReloj(guion.segundos))
        }
        prepararNombre()
        prepararTiempo()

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
    }

    /** El guion tal como está ahora en pantalla. */
    private fun actual(): Guion {
        val cuerpo = texto.text.toString().trim()
        return guion.copy(
            titulo = titulo.text.toString().trim()
                .ifEmpty { cuerpo.lineSequence().first().take(40) },
            texto = cuerpo,
            segundos = segundos(),
        )
    }

    /** Lo que marca el reloj. Si se deja en blanco o a cero, el que tenía. */
    private fun segundos(): Int =
        leerTiempo(tiempo.text.toString()).takeIf { it > 0 } ?: guion.segundos

    private fun prepararTiempo() {
        tiempo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable) {
                val bien = tiempoEscrito(s.toString())
                if (s.toString() == bien) return
                s.replace(0, s.length, bien)
                tiempo.setSelection(tiempo.length())
            }
        })
        tiempo.setOnFocusChangeListener { _, dentro ->
            if (!dentro) tiempo.setText(textoReloj(segundos()))
        }
        tiempo.setOnEditorActionListener { _, _, _ ->
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(tiempo.windowToken, 0)
            tiempo.clearFocus()
            true
        }
        findViewById<View>(R.id.reloj).setOnClickListener {
            tiempo.requestFocus()
            tiempo.selectAll()
            getSystemService(InputMethodManager::class.java).showSoftInput(tiempo, 0)
        }
    }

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

    /** Lo que dura el texto, y los botones que dependen de él. */
    private fun refrescar() {
        findViewById<TextView>(R.id.ritmo).apply {
            text = textoReloj(segundosGuion(this@EditarActivity.texto.text.toString()))
            visibility = if (this@EditarActivity.texto.text.isEmpty()) View.GONE else View.VISIBLE
        }
        findViewById<View>(R.id.pegar).visibility =
            if (texto.text.isEmpty()) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.grabar)
            .setText(if (guion.hecho) R.string.volver_a_grabar else R.string.grabar)
    }
}
