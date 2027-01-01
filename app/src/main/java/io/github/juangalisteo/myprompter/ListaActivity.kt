package io.github.juangalisteo.myprompter

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Animatable
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.BaseAdapter
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2

/**
 * Pantalla 1: los guiones, en dos pestañas. Se cambia de una a otra tocándola o
 * deslizando con el dedo.
 */
class ListaActivity : ComponentActivity() {

    private val paginas by lazy { findViewById<ViewPager2>(R.id.paginas) }
    private val hojas = arrayOfNulls<Hoja>(2)
    private var filaAbierta: FilaDeslizable? = null
    private val sincronizar by lazy { Sincronizar.de(this) }
    private val guiones = arrayOf(emptyList<Guion>(), emptyList<Guion>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.lista)

        paginas.adapter = AdaptadorPaginas()
        paginas.offscreenPageLimit = 1
        paginas.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = marcarPestana(position)
        })
        pestana(POR_GRABAR).setOnClickListener { paginas.currentItem = POR_GRABAR }
        pestana(HECHOS).setOnClickListener { paginas.currentItem = HECHOS }

        findViewById<View>(R.id.nuevo).apply {
            clipToOutline = true // Las hojas inclinadas no se salen del botón.
            setOnClickListener { abrir(EditarActivity::class.java, 0) }
        }
        findViewById<View>(R.id.ajustes).setOnClickListener { mostrarAjustes { vestir() } }
        vestir()
        findViewById<View>(R.id.sincronizar).setOnClickListener {
            sincronizar.tocar { pedirCodigo(otraVez = false) }
        }
    }

    override fun onResume() {
        super.onResume()
        refrescar()
        // Si se acaba de eliminar desde dentro del guion, se puede deshacer aquí.
        recienEliminado?.let { avisarEliminado(it) }
        recienEliminado = null
        avisoPendiente?.let { mostrarAviso(it) }
        avisoPendiente = null

        sincronizar.alCambiar = { pintarPc() }
        sincronizar.alLlegarGuiones = { refrescar() }
        pintarPc()
        sincronizar.mirar(true)
    }

    override fun onPause() {
        super.onPause()
        sincronizar.mirar(false)
        sincronizar.alCambiar = null
        sincronizar.alLlegarGuiones = null
    }

    /** El color de los ajustes: la cuadrícula de detrás, que llega hasta las barras, y la portada. */
    private fun vestir() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        // Sin la banda oscura que Android pone detrás de sus botones.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        window.setBackgroundDrawable(Cuadricula(this))
        findViewById<View>(R.id.nuevo).background = Portada.boton(this)
    }

    // --- El PC ---

    /** Verde si está, gris si no; mientras pasan los vídeos, el icono da vueltas en rojo. */
    private fun pintarPc() {
        val estado = sincronizar.estado
        val pasando = estado == Sincronizar.Estado.PASANDO
        val cual = when (estado) {
            Sincronizar.Estado.APAGADO -> R.color.tiempo_libre
            Sincronizar.Estado.CONECTADO -> R.color.tiempo_bien
            Sincronizar.Estado.PASANDO -> R.color.acento
        }
        val color = getColor(cual)
        findViewById<ImageView>(R.id.puntoPc).pintarPunto(cual)
        findViewById<TextView>(R.id.textoPc).apply {
            // El color del punto ya dice si está; en palabras, solo para quien usa el lector.
            setText(if (pasando) R.string.pc_pasando else R.string.pc)
            contentDescription = getString(
                when (estado) {
                    Sincronizar.Estado.APAGADO -> R.string.pc_sin_conectar
                    Sincronizar.Estado.CONECTADO -> R.string.pc_conectado
                    Sincronizar.Estado.PASANDO -> R.string.pc_pasando
                }
            )
        }
        val icono = findViewById<ImageView>(R.id.iconoPc)
        icono.imageTintList = ColorStateList.valueOf(color)
        if (!pasando) {
            icono.clearAnimation()
        } else if (icono.animation == null) {
            icono.startAnimation(
                RotateAnimation(
                    0f, 360f, Animation.RELATIVE_TO_SELF, .5f, Animation.RELATIVE_TO_SELF, .5f
                ).apply {
                    duration = 1000
                    interpolator = LinearInterpolator()
                    repeatCount = Animation.INFINITE
                }
            )
        }
        // Que la pantalla no se apague a medias de un vídeo.
        val encendida = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (pasando) window.addFlags(encendida) else window.clearFlags(encendida)
    }

    /** Solo la primera vez: el código que sale en la ventana del PC. */
    private fun pedirCodigo(otraVez: Boolean) {
        if (isFinishing) return
        val densidad = resources.displayMetrics.density
        val codigo = EditText(this).apply {
            id = R.id.codigo
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(6))
            gravity = Gravity.CENTER
            textSize = 24f
            letterSpacing = .2f
            typeface = resources.getFont(R.font.geist_semi)
            setBackgroundResource(R.drawable.fondo_rueda)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, (52 * densidad).toInt()
            ).apply { bottomMargin = (14 * densidad).toInt() }
        }
        val unir = { sincronizar.unir(codigo.text.toString()) { pedirCodigo(otraVez = true) } }
        val ventana = preguntar(
            if (otraVez) R.string.codigo_mal else R.string.codigo_pc,
            no = R.string.cancelar, si = R.string.aceptar, dentro = codigo, alSi = unir,
        )
        codigo.setOnEditorActionListener { _, _, _ ->
            ventana.dismiss()
            unir()
            true
        }
    }

    private fun refrescar() {
        val (hechos, pendientes) = BaseDatos.de(this).listar().partition { it.hecho }
        guiones[POR_GRABAR] = pendientes
        guiones[HECHOS] = hechos
        filaAbierta = null
        hojas.forEach { it?.pintar() }

        pestana(POR_GRABAR).text = "Por grabar (${pendientes.size})"
        pestana(HECHOS).text = "Hechos (${hechos.size})"
        marcarPestana(paginas.currentItem)

        // En el botón «Vídeo» asoman dos guiones, de los que llenan la hoja; si faltan, el de ejemplo.
        val textos = (pendientes + hechos).map { it.texto }.filter { it.length > 90 } +
            BaseDatos.de(this).textoEjemplo().split("\n\n").filter { it.length > 60 }
        val asoman = textos.distinctBy { it.take(40) }
        findViewById<TextView>(R.id.hoja1).text = principio(asoman[0])
        findViewById<TextView>(R.id.hoja2).text = principio(asoman[1])
    }

    /** Cómo empieza un guion, con alguna palabra en rojo. En la tarjeta se ven unas 60 letras. */
    private fun principio(texto: String) = conRojas(texto.take(220), 2, guion = texto, alcance = 60)

    private fun pestana(cual: Int): TextView =
        findViewById(if (cual == HECHOS) R.id.pestanaHechos else R.id.pestanaPendientes)

    private fun marcarPestana(cual: Int) {
        pestana(POR_GRABAR).isSelected = cual == POR_GRABAR
        pestana(HECHOS).isSelected = cual == HECHOS
    }

    // --- Las dos hojas que se deslizan ---

    private inner class AdaptadorPaginas : RecyclerView.Adapter<Hoja>() {
        override fun getItemCount() = 2

        // Cada pestaña tiene su propia hoja; no se reutilizan entre ellas.
        override fun getItemViewType(position: Int) = position

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Hoja(layoutInflater.inflate(R.layout.pagina, parent, false), viewType)

        override fun onBindViewHolder(holder: Hoja, position: Int) {
            hojas[position] = holder
            holder.pintar()
        }
    }

    private inner class Hoja(vista: View, private val cual: Int) : RecyclerView.ViewHolder(vista) {
        private val adaptador = AdaptadorGuiones(cual)
        private val vacio = vista.findViewById<View>(R.id.vacio)

        init {
            vista.findViewById<GridView>(R.id.lista).adapter = adaptador
            vista.findViewById<TextView>(R.id.vacioTexto).setText(R.string.vacio)
            val logo = vista.findViewById<ImageButton>(R.id.logo)
            if (cual == POR_GRABAR) {
                logo.setOnClickListener {
                    BaseDatos.de(this@ListaActivity).cargarEjemplo()
                    refrescar()
                }
            } else {
                // En «Hechos» el logo es solo un dibujo.
                logo.background = null
                logo.isClickable = false
                logo.isFocusable = false
                logo.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }

        fun pintar() {
            adaptador.notifyDataSetChanged()
            vacio.visibility = if (guiones[cual].isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private inner class AdaptadorGuiones(private val cual: Int) : BaseAdapter() {
        override fun getCount() = guiones[cual].size
        override fun getItem(posicion: Int): Any = guiones[cual][posicion]
        override fun getItemId(posicion: Int) = guiones[cual][posicion].id

        override fun getView(posicion: Int, reciclada: View?, padre: ViewGroup): View {
            val fila = reciclada ?: layoutInflater.inflate(R.layout.fila, padre, false)
            val guion = guiones[cual][posicion]
            fila.findViewById<TextView>(R.id.titulo).text = guion.titulo
            fila.findViewById<TextView>(R.id.principio).text = principio(guion.texto)
            fila.findViewById<TextView>(R.id.dura).text = textoReloj(segundosGuion(guion.texto))

            val deslizable = fila.findViewById<FilaDeslizable>(R.id.deslizable)
            deslizable.cerrar(animado = false)
            deslizable.alEliminar = { eliminar(guion) }
            deslizable.alAbrir = { abierta ->
                // Solo una tarjeta abierta a la vez.
                if (filaAbierta !== abierta) filaAbierta?.cerrar(animado = true)
                filaAbierta = abierta
            }

            val tarjeta = fila.findViewById<View>(R.id.tarjeta)
            tarjeta.setOnClickListener { abrir(EditarActivity::class.java, guion.id) }
            tarjeta.setOnLongClickListener {
                menuGuion(tarjeta, guion)
                true
            }
            // El nombre lleva a editar; el botón redondo, directo a grabar.
            val grabar = fila.findViewById<ImageButton>(R.id.grabar)
            (grabar.drawable as? Animatable)?.start()
            grabar.contentDescription =
                getString(if (cual == HECHOS) R.string.volver_a_grabar else R.string.grabar)
            grabar.setOnClickListener { abrir(GrabarActivity::class.java, guion.id) }
            return fila
        }
    }

    // --- Acciones ---

    private fun menuGuion(tarjeta: View, guion: Guion) {
        val opciones = listOf(
            Opcion(R.string.editar, R.drawable.ic_editar) {
                abrir(EditarActivity::class.java, guion.id)
            },
            Opcion(R.string.copiar_texto, R.drawable.ic_copiar) {
                copiarTexto(guion.texto)
                mostrarAviso(R.string.copiado)
            },
            Opcion(R.string.eliminar, R.drawable.ic_papelera, peligro = true) { eliminar(guion) },
        )
        mostrarMenu(tarjeta, opciones)
    }

    private fun eliminar(guion: Guion) {
        BaseDatos.de(this).borrar(guion.id)
        refrescar()
        avisarEliminado(guion)
    }

    private fun avisarEliminado(guion: Guion) = mostrarAviso(R.string.guion_eliminado) {
        BaseDatos.de(this).restaurar(guion)
        refrescar()
    }

    private fun abrir(pantalla: Class<*>, id: Long) {
        startActivity(Intent(this, pantalla).putExtra("id", id))
    }

    companion object {
        private const val POR_GRABAR = 0
        private const val HECHOS = 1

        /** Guion eliminado desde la pantalla de editar, para poder deshacerlo aquí. */
        var recienEliminado: Guion? = null

        /** Aviso de otra pantalla que se enseña al volver a la lista. */
        var avisoPendiente: Int? = null
    }
}
