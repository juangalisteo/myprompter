package io.github.juangalisteo.myprompter

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Pantalla 1: los guiones, separados en «Por grabar» y «Hechos». */
class ListaActivity : ComponentActivity() {

    private var verHechos = false
    private var visibles: List<Guion> = emptyList()

    private val adaptador = object : BaseAdapter() {
        override fun getCount() = visibles.size
        override fun getItem(posicion: Int): Any = visibles[posicion]
        override fun getItemId(posicion: Int) = visibles[posicion].id

        override fun getView(posicion: Int, reciclada: View?, padre: ViewGroup): View {
            val fila = reciclada ?: layoutInflater.inflate(R.layout.fila, padre, false)
            val guion = visibles[posicion]
            fila.findViewById<TextView>(R.id.titulo).text = guion.titulo
            fila.findViewById<TextView>(R.id.detalle).text =
                "${textoDuracion(guion.segundos)} · ${contarPalabras(guion.texto)} palabras"
            val tarjeta = fila.findViewById<View>(R.id.tarjeta)
            tarjeta.setOnClickListener { abrir(EditarActivity::class.java, guion.id) }
            tarjeta.setOnLongClickListener {
                menuGuion(tarjeta, guion)
                true
            }
            fila.findViewById<View>(R.id.grabar).setOnClickListener {
                abrir(GrabarActivity::class.java, guion.id)
            }
            return fila
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.lista)
        verHechos = savedInstanceState?.getBoolean("hechos") ?: false

        findViewById<ListView>(R.id.lista).adapter = adaptador
        findViewById<View>(R.id.logo).setOnClickListener {
            BaseDatos.de(this).cargarEjemplo()
            refrescar()
        }
        findViewById<View>(R.id.nuevo).setOnClickListener { abrir(EditarActivity::class.java, 0) }
        findViewById<View>(R.id.pestanaPendientes).setOnClickListener { cambiar(false) }
        findViewById<View>(R.id.pestanaHechos).setOnClickListener { cambiar(true) }
    }

    override fun onResume() {
        super.onResume()
        refrescar()
        // Si se acaba de eliminar desde dentro del guion, se puede deshacer aquí.
        recienEliminado?.let { avisarEliminado(it) }
        recienEliminado = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("hechos", verHechos)
    }

    private fun cambiar(hechos: Boolean) {
        verHechos = hechos
        refrescar()
    }

    private fun refrescar() {
        val (hechos, pendientes) = BaseDatos.de(this).listar().partition { it.hecho }
        visibles = if (verHechos) hechos else pendientes
        adaptador.notifyDataSetChanged()

        findViewById<TextView>(R.id.pestanaPendientes).apply {
            text = "Por grabar (${pendientes.size})"
            isSelected = !verHechos
        }
        findViewById<TextView>(R.id.pestanaHechos).apply {
            text = "Hechos (${hechos.size})"
            isSelected = verHechos
        }
        findViewById<View>(R.id.vacio).visibility =
            if (visibles.isEmpty()) View.VISIBLE else View.GONE
        findViewById<View>(R.id.logo).visibility = if (verHechos) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.vacioTexto)
            .setText(if (verHechos) R.string.vacio_hechos else R.string.vacio_pendientes)
    }

    private fun menuGuion(tarjeta: View, guion: Guion) = mostrarMenu(
        tarjeta,
        listOf(
            Opcion(R.string.editar, R.drawable.ic_editar) {
                abrir(EditarActivity::class.java, guion.id)
            },
            Opcion(R.string.copiar_texto, R.drawable.ic_copiar) {
                copiarTexto(guion.texto)
                mostrarAviso(R.string.copiado)
            },
            Opcion(R.string.eliminar, R.drawable.ic_papelera, peligro = true) {
                BaseDatos.de(this).borrar(guion.id)
                refrescar()
                avisarEliminado(guion)
            },
        ),
    )

    private fun avisarEliminado(guion: Guion) = mostrarAviso(R.string.guion_eliminado) {
        BaseDatos.de(this).restaurar(guion)
        refrescar()
    }

    private fun abrir(pantalla: Class<*>, id: Long) {
        startActivity(Intent(this, pantalla).putExtra("id", id))
    }

    companion object {
        /** Guion eliminado desde la pantalla de editar, para poder deshacerlo aquí. */
        var recienEliminado: Guion? = null
    }
}
