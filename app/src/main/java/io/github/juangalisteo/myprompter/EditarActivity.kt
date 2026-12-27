package io.github.juangalisteo.myprompter

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity

/** Pantalla 2: título, texto y duración. Guarda sola al salir, para no perder nada. */
class EditarActivity : ComponentActivity() {

    private val datos by lazy { BaseDatos.de(this) }
    private val titulo by lazy { findViewById<EditText>(R.id.titulo) }
    private val texto by lazy { findViewById<EditText>(R.id.texto) }

    private var guion = Guion()
    private var segundos = 60
    private var borrado = false

    private val fijas = listOf(60, 120, 300)
    private val opciones = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.editar)

        val id = savedInstanceState?.getLong("id") ?: intent.getLongExtra("id", 0)
        guion = datos.buscar(id) ?: Guion()
        segundos = savedInstanceState?.getInt("segundos") ?: guion.segundos
        if (savedInstanceState == null) {
            titulo.setText(guion.titulo)
            texto.setText(guion.texto)
        }

        crearOpciones()
        texto.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refrescar()
        })

        findViewById<View>(R.id.volver).setOnClickListener { finish() }
        findViewById<View>(R.id.listo).setOnClickListener { finish() }
        findViewById<View>(R.id.borrar).setOnClickListener { preguntarBorrar() }
        findViewById<View>(R.id.grabar).setOnClickListener { grabar() }
        findViewById<View>(R.id.pegar).setOnClickListener { pegar() }
        findViewById<View>(R.id.devolver).setOnClickListener {
            guion = guion.copy(hecho = false)
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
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
        outState.putInt("segundos", segundos)
    }

    private fun guardar() {
        val cuerpo = texto.text.toString().trim()
        val nombre = titulo.text.toString().trim()
        if (borrado || (cuerpo.isEmpty() && nombre.isEmpty())) return
        val nuevo = guion.copy(
            titulo = nombre.ifEmpty { cuerpo.lineSequence().first().take(40) },
            texto = cuerpo,
            segundos = segundos,
        )
        guion = nuevo.copy(id = datos.guardar(nuevo))
    }

    private fun grabar() {
        if (contarPalabras(texto.text.toString()) == 0) {
            Toast.makeText(this, R.string.falta_texto, Toast.LENGTH_SHORT).show()
            return
        }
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
            Toast.makeText(this, R.string.nada_copiado, Toast.LENGTH_SHORT).show()
        } else {
            texto.setText(nuevo)
        }
    }

    private fun preguntarBorrar() {
        AlertDialog.Builder(this)
            .setMessage(R.string.borrar_pregunta)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.borrar) { _, _ ->
                borrado = true
                if (guion.id != 0L) datos.borrar(guion.id)
                finish()
            }
            .show()
    }

    // --- Duración ---

    private fun crearOpciones() {
        val fila = findViewById<LinearLayout>(R.id.duraciones)
        val hueco = (6 * resources.displayMetrics.density).toInt()
        // Las duraciones fijas, después el reloj (otra) y por último «Sin límite», que es más ancha.
        for (i in 0..fijas.size + 1) {
            val ancho = if (i > fijas.size) 1.45f else 1f
            val opcion = TextView(ContextThemeWrapper(this, R.style.Opcion), null, 0, R.style.Opcion)
            val medidas = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, ancho)
            medidas.marginEnd = hueco
            fila.addView(opcion, medidas)
            opciones += opcion
            opcion.setOnClickListener {
                when {
                    i < fijas.size -> elegir(fijas[i])
                    i == fijas.size -> pedirOtra()
                    else -> elegir(SIN_LIMITE)
                }
            }
        }
    }

    private fun elegir(valor: Int) {
        segundos = valor
        refrescar()
    }

    private fun pedirOtra() {
        val actual = if (segundos == SIN_LIMITE) 60 else segundos
        fun rueda(textos: List<String>, valor: Int) = NumberPicker(this).apply {
            minValue = 0
            maxValue = textos.size - 1
            displayedValues = textos.toTypedArray()
            value = valor
        }
        val minutos = rueda(List(31) { "$it min" }, actual / 60)
        // Los segundos van de 5 en 5.
        val resto = rueda(List(12) { "${it * 5} s" }, actual % 60 / 5)
        val fila = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(minutos)
            addView(resto)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.duracion)
            .setView(fila)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.aceptar) { _, _ ->
                elegir((minutos.value * 60 + resto.value * 5).coerceAtLeast(10))
            }
            .show()
    }

    private fun refrescar() {
        opciones.forEachIndexed { i, opcion ->
            if (i < fijas.size) {
                opcion.text = textoDuracion(fijas[i])
                opcion.isSelected = segundos == fijas[i]
            } else if (i > fijas.size) {
                opcion.setText(R.string.sin_limite)
                opcion.isSelected = segundos == SIN_LIMITE
            } else {
                val propia = segundos != SIN_LIMITE && segundos !in fijas
                // Un reloj; al elegir un tiempo propio, muestra ese tiempo.
                opcion.text = if (propia) textoReloj(segundos) else ""
                opcion.foreground = if (propia) null else getDrawable(R.drawable.ic_reloj)
                opcion.foregroundGravity = Gravity.CENTER
                opcion.contentDescription =
                    if (propia) textoDuracion(segundos) else getString(R.string.otra)
                opcion.isSelected = propia
            }
        }
        findViewById<TextView>(R.id.ritmo).text =
            consejoTiempo(contarPalabras(texto.text.toString()), segundos)
        findViewById<View>(R.id.pegar).visibility =
            if (texto.text.isEmpty()) View.VISIBLE else View.GONE
        findViewById<View>(R.id.devolver).visibility =
            if (guion.hecho) View.VISIBLE else View.GONE
    }
}
