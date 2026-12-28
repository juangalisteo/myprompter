package io.github.juangalisteo.myprompter

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Guarda los guiones en una base de datos SQLite dentro del móvil. */
class BaseDatos private constructor(private val context: Context) :
    SQLiteOpenHelper(context, "guiones.db", null, 6) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE guiones (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                titulo TEXT NOT NULL,
                texto TEXT NOT NULL,
                segundos INTEGER NOT NULL,
                hecho INTEGER NOT NULL DEFAULT 0,
                archivo TEXT,
                huella TEXT,
                tocado INTEGER NOT NULL DEFAULT 0,
                creado INTEGER NOT NULL DEFAULT 0
            )"""
        )
        crearEliminados(db)
    }

    /** Los guiones del PC que se han eliminado aquí, para eliminarlos también allí. */
    private fun crearEliminados(db: SQLiteDatabase) =
        db.execSQL(
            """CREATE TABLE eliminados (
                archivo TEXT PRIMARY KEY,
                huella TEXT NOT NULL,
                cuando INTEGER NOT NULL DEFAULT 0
            )"""
        )

    override fun onUpgrade(db: SQLiteDatabase, antigua: Int, nueva: Int) {
        // El guion que traía la 1.3.0 pasa a llamarse como el que carga el logo.
        if (antigua == 2) {
            val nombre = ContentValues().apply { put("titulo", nombreEjemplo()) }
            db.update("guiones", nombre, "titulo = ?", arrayOf("Guion de prueba"))
        }
        // La 2.0.0 recibe guiones del PC.
        if (antigua < 4) {
            db.execSQL("ALTER TABLE guiones ADD COLUMN archivo TEXT")
            db.execSQL("ALTER TABLE guiones ADD COLUMN huella TEXT")
            crearEliminados(db)
        } else if (antigua == 4) {
            db.execSQL("ALTER TABLE eliminados ADD COLUMN cuando INTEGER NOT NULL DEFAULT 0")
        }
        // Y ahora también los manda.
        if (antigua < 5) {
            db.execSQL("ALTER TABLE guiones ADD COLUMN tocado INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE guiones ADD COLUMN creado INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE guiones SET creado = id, tocado = $SIN_SABER")
        }
        // El tiempo se pone a mano: todos empiezan en un minuto.
        if (antigua < 6) db.execSQL("UPDATE guiones SET segundos = $MINUTO")
    }

    private fun nombreEjemplo() = context.getString(R.string.guion_ejemplo)

    /** Añade el guion de ejemplo, de un minuto. */
    fun cargarEjemplo() {
        guardar(Guion(titulo = nombreEjemplo(), texto = textoEjemplo()))
    }

    fun textoEjemplo(): String = context.resources.openRawResource(R.raw.guion_ejemplo)
        .bufferedReader().use { it.readText().trim() }

    /** Primero #MyPrompter y después los demás, del más antiguo al más nuevo. */
    fun listar(): List<Guion> = consultar(null, null).sortedBy { it.titulo != nombreEjemplo() }

    fun buscar(id: Long): Guion? = consultar("id = ?", arrayOf(id.toString())).firstOrNull()

    /**
     * Crea el guion si es nuevo o lo actualiza. Devuelve su id. De uno que ya está solo cambia
     * lo que se ve: qué archivo del PC es lo lleva la sincronización.
     */
    fun guardar(guion: Guion): Long {
        val valores = columnas(guion)
        val antes = if (guion.id == 0L) null else buscar(guion.id)
        if (antes == null) {
            // Nuevo, o eliminado mientras se escribía: entonces empieza de cero.
            if (guion.id != 0L) listOf("archivo", "huella", "tocado").forEach { valores.remove(it) }
            return writableDatabase.insertOrThrow("guiones", null, valores)
        }
        valores.remove("archivo")
        valores.remove("huella")
        valores.remove("creado")
        if (antes.titulo != guion.titulo || antes.texto != guion.texto ||
            antes.segundos != guion.segundos
        ) {
            valores.put("tocado", CAMBIADO)
        } else {
            valores.remove("tocado")
        }
        writableDatabase.update("guiones", valores, "id = ?", arrayOf(guion.id.toString()))
        return guion.id
    }

    fun marcarHecho(id: Long) {
        val valores = ContentValues().apply { put("hecho", 1) }
        writableDatabase.update("guiones", valores, "id = ?", arrayOf(id.toString()))
    }

    /** Devuelve a su sitio un guion eliminado. */
    fun restaurar(guion: Guion) {
        // Si ya se había eliminado también en el PC, se vuelve a crear allí.
        val aTiempo = guion.archivo != null && olvidarEliminado(guion.archivo)
        val valores = columnas(if (aTiempo) guion else guion.copy(archivo = null, huella = null))
        if (guion.id != 0L) valores.put("id", guion.id)
        writableDatabase.insertOrThrow("guiones", null, valores)
    }

    private fun columnas(guion: Guion) = ContentValues().apply {
        put("titulo", guion.titulo)
        put("texto", guion.texto)
        put("segundos", guion.segundos)
        put("hecho", if (guion.hecho) 1 else 0)
        put("archivo", guion.archivo)
        put("huella", guion.huella)
        put("tocado", guion.tocado)
        put("creado", if (guion.creado != 0L) guion.creado else System.currentTimeMillis())
    }

    fun borrar(id: Long) {
        val guion = buscar(id)
        if (guion?.archivo != null) recordarEliminado(guion.archivo, guion.huella.orEmpty())
        writableDatabase.delete("guiones", "id = ?", arrayOf(id.toString()))
    }

    // --- Sincronizar con el PC ---

    private fun recordarEliminado(archivo: String, huella: String) {
        val fila = ContentValues().apply {
            put("archivo", archivo)
            put("huella", huella)
            put("cuando", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("eliminados", null, fila, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun olvidarEliminado(archivo: String): Boolean =
        writableDatabase.delete("eliminados", "archivo = ?", arrayOf(archivo)) > 0

    fun eliminados(): List<Eliminado> {
        val lista = mutableListOf<Eliminado>()
        val columnas = arrayOf("archivo", "huella", "cuando")
        readableDatabase.query("eliminados", columnas, null, null, null, null, null).use { c ->
            while (c.moveToNext()) lista += Eliminado(c.getString(0), c.getString(1), c.getLong(2))
        }
        return lista
    }

    /** Empieza de cero con un PC: ningún guion es todavía uno de los suyos. */
    fun desligar() {
        writableDatabase.execSQL("UPDATE guiones SET archivo = NULL, huella = NULL, tocado = 0")
        writableDatabase.delete("eliminados", null, null)
    }

    /** El PC ya tiene este guion. Dice si aquí le ha cambiado el nombre. */
    fun subido(guion: Guion, quedo: GuionPc): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val ahora = buscar(guion.id)
            var cambia = false
            if (ahora == null) {
                // Se ha eliminado aquí mientras subía: se eliminará también allí.
                recordarEliminado(quedo.archivo, quedo.huella)
            } else {
                val igual = sigueIgual(guion)
                cambia = igual && ahora.titulo != quedo.titulo
                val valores = ContentValues().apply {
                    put("archivo", quedo.archivo)
                    put("huella", quedo.huella)
                    put("tocado", if (igual) LIMPIO else CAMBIADO)
                    if (igual) put("titulo", quedo.titulo)
                }
                db.update("guiones", valores, "id = ?", arrayOf(guion.id.toString()))
            }
            db.setTransactionSuccessful()
            return cambia
        } finally {
            db.endTransaction()
        }
    }

    /**
     * Hace aquí lo que toca según [repartir]. Si el guion se ha tocado mientras tanto, no hace
     * nada: se verá en la próxima vuelta. Dice si ha cambiado algo de lo que se ve.
     */
    fun aplicar(paso: Paso): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val cambia = when (paso) {
                is Paso.Bajar -> {
                    val nuevo = paso.nuevo
                    guardar(
                        Guion(
                            titulo = nuevo.titulo, texto = nuevo.texto, hecho = nuevo.hecho,
                            archivo = nuevo.archivo, huella = nuevo.huella, creado = nuevo.creado,
                            segundos = nuevo.segundos,
                        )
                    )
                    true
                }
                is Paso.Enlazar -> {
                    val nuevo = paso.nuevo
                    val otroNombre = paso.guion.titulo != nuevo.titulo && sigueIgual(paso.guion)
                    if (sigueIgual(paso.guion)) apuntar(paso.guion.id, nuevo)
                    // Al juntarlos por primera vez, si en el PC estaba hecho, aquí también.
                    val hecho = paso.guion.archivo == null && nuevo.hecho && !paso.guion.hecho
                    if (hecho) marcarHecho(paso.guion.id)
                    hecho || otroNombre
                }
                is Paso.PonerAlDia -> sigueIgual(paso.guion) && run {
                    val valores = ContentValues().apply {
                        put("titulo", paso.nuevo.titulo)
                        put("texto", paso.nuevo.texto)
                    }
                    db.update("guiones", valores, "id = ?", arrayOf(paso.guion.id.toString()))
                    apuntar(paso.guion.id, paso.nuevo)
                    true
                }
                is Paso.Separar -> sigueIgual(paso.guion) && run {
                    guardar(paso.guion.copy(id = 0, archivo = null, huella = null, tocado = LIMPIO, creado = 0))
                    true
                }
                is Paso.BorrarAqui -> sigueIgual(paso.guion) &&
                    db.delete("guiones", "id = ?", arrayOf(paso.guion.id.toString())) > 0
                else -> false
            }
            db.setTransactionSuccessful()
            return cambia
        } finally {
            db.endTransaction()
        }
    }

    private fun sigueIgual(guion: Guion): Boolean =
        buscar(guion.id)?.let {
            it.titulo == guion.titulo && it.texto == guion.texto && it.segundos == guion.segundos
        } ?: false

    /** Queda igual que en el PC. */
    private fun apuntar(id: Long, nuevo: GuionPc) {
        val valores = ContentValues().apply {
            put("titulo", nuevo.titulo)
            put("segundos", nuevo.segundos)
            put("archivo", nuevo.archivo)
            put("huella", nuevo.huella)
            put("tocado", LIMPIO)
            if (nuevo.creado != 0L) put("creado", nuevo.creado)
        }
        writableDatabase.update("guiones", valores, "id = ?", arrayOf(id.toString()))
    }

    private fun consultar(filtro: String?, datos: Array<String>?): List<Guion> {
        val columnas = arrayOf("id", "titulo", "texto", "hecho", "archivo", "huella", "tocado", "creado", "segundos")
        val lista = mutableListOf<Guion>()
        readableDatabase.query("guiones", columnas, filtro, datos, null, null, "creado, id").use { c ->
            while (c.moveToNext()) {
                lista += Guion(
                    id = c.getLong(0),
                    titulo = c.getString(1),
                    texto = c.getString(2),
                    hecho = c.getInt(3) == 1,
                    archivo = c.getString(4),
                    huella = c.getString(5),
                    tocado = c.getInt(6),
                    creado = c.getLong(7),
                    segundos = c.getInt(8),
                )
            }
        }
        return lista
    }

    companion object {
        @Volatile
        private var unica: BaseDatos? = null

        fun de(context: Context): BaseDatos = unica ?: synchronized(this) {
            unica ?: BaseDatos(context.applicationContext).also { unica = it }
        }
    }
}
