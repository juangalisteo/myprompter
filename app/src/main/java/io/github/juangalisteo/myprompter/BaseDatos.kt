package io.github.juangalisteo.myprompter

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Guarda los guiones en una base de datos SQLite dentro del móvil. */
class BaseDatos private constructor(private val context: Context) :
    SQLiteOpenHelper(context, "guiones.db", null, 4) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE guiones (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                titulo TEXT NOT NULL,
                texto TEXT NOT NULL,
                segundos INTEGER NOT NULL,
                hecho INTEGER NOT NULL DEFAULT 0,
                archivo TEXT,
                huella TEXT
            )"""
        )
        crearEliminados(db)
    }

    /** Los guiones del PC que se han eliminado aquí, para que no vuelvan a salir solos. */
    private fun crearEliminados(db: SQLiteDatabase) =
        db.execSQL("CREATE TABLE eliminados (archivo TEXT PRIMARY KEY, huella TEXT NOT NULL)")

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
        }
    }

    private fun nombreEjemplo() = context.getString(R.string.guion_ejemplo)

    /** Añade el guion de ejemplo, de un minuto. */
    fun cargarEjemplo() {
        guardar(Guion(titulo = nombreEjemplo(), texto = textoEjemplo(), segundos = 60))
    }

    fun textoEjemplo(): String = context.resources.openRawResource(R.raw.guion_ejemplo)
        .bufferedReader().use { it.readText().trim() }

    /** Primero #MyPrompter y después los demás, del más antiguo al más nuevo. */
    fun listar(): List<Guion> = consultar(null, null).sortedBy { it.titulo != nombreEjemplo() }

    fun buscar(id: Long): Guion? = consultar("id = ?", arrayOf(id.toString())).firstOrNull()

    /** Crea el guion si es nuevo o lo actualiza. Devuelve su id. */
    fun guardar(guion: Guion): Long {
        val valores = columnas(guion)
        if (guion.id == 0L) return writableDatabase.insertOrThrow("guiones", null, valores)
        writableDatabase.update("guiones", valores, "id = ?", arrayOf(guion.id.toString()))
        return guion.id
    }

    /** Devuelve a su sitio un guion eliminado. */
    fun restaurar(guion: Guion) {
        val valores = columnas(guion)
        if (guion.id != 0L) valores.put("id", guion.id)
        writableDatabase.insertOrThrow("guiones", null, valores)
        guion.archivo?.let { writableDatabase.delete("eliminados", "archivo = ?", arrayOf(it)) }
    }

    private fun columnas(guion: Guion) = ContentValues().apply {
        put("titulo", guion.titulo)
        put("texto", guion.texto)
        put("segundos", guion.segundos)
        put("hecho", if (guion.hecho) 1 else 0)
        put("archivo", guion.archivo)
        put("huella", guion.huella)
    }

    fun borrar(id: Long) {
        val guion = buscar(id)
        if (guion?.archivo != null) {
            val fila = ContentValues().apply {
                put("archivo", guion.archivo)
                put("huella", guion.huella.orEmpty())
            }
            writableDatabase.insertWithOnConflict(
                "eliminados", null, fila, SQLiteDatabase.CONFLICT_REPLACE
            )
        }
        writableDatabase.delete("guiones", "id = ?", arrayOf(id.toString()))
    }

    /**
     * Pone al día los guiones que vienen del PC: añade los nuevos y cambia los que se han
     * tocado allí. Nunca borra ninguno, y los hechos siguen hechos. Dice si ha cambiado algo.
     */
    fun recibir(lista: List<GuionPc>): Boolean {
        val db = writableDatabase
        var cambios = false
        db.beginTransaction()
        try {
            val mios = consultar("archivo IS NOT NULL", null)
            val enPc = lista.map { it.archivo }.toSet()
            // Del más antiguo al más nuevo, para que el último quede arriba.
            for (nuevo in lista.asReversed()) {
                // Si solo ha cambiado el nombre del archivo, es el mismo guion.
                val mio = mios.find { it.archivo == nuevo.archivo }
                    ?: mios.find { it.huella == nuevo.huella && it.archivo !in enPc }
                if (mio == null) {
                    if (eliminado(db, nuevo)) continue
                    guardar(
                        Guion(
                            titulo = nuevo.titulo, texto = nuevo.texto,
                            segundos = tiempoParaTexto(nuevo.texto),
                            archivo = nuevo.archivo, huella = nuevo.huella,
                        )
                    )
                } else if (mio.huella != nuevo.huella) {
                    guardar(
                        mio.copy(titulo = nuevo.titulo, texto = nuevo.texto, huella = nuevo.huella)
                    )
                } else if (mio.archivo != nuevo.archivo) {
                    guardar(mio.copy(archivo = nuevo.archivo))
                    continue
                } else {
                    continue
                }
                cambios = true
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return cambios
    }

    /** Eliminado aquí y sin tocar en el PC desde entonces. */
    private fun eliminado(db: SQLiteDatabase, guion: GuionPc): Boolean =
        db.query(
            "eliminados", arrayOf("archivo"), "archivo = ? AND huella = ?",
            arrayOf(guion.archivo, guion.huella), null, null, null
        ).use { it.count > 0 }

    private fun consultar(filtro: String?, datos: Array<String>?): List<Guion> {
        val columnas = arrayOf("id", "titulo", "texto", "segundos", "hecho", "archivo", "huella")
        val lista = mutableListOf<Guion>()
        readableDatabase.query("guiones", columnas, filtro, datos, null, null, "id").use { c ->
            while (c.moveToNext()) {
                lista += Guion(
                    id = c.getLong(0),
                    titulo = c.getString(1),
                    texto = c.getString(2),
                    segundos = c.getInt(3),
                    hecho = c.getInt(4) == 1,
                    archivo = c.getString(5),
                    huella = c.getString(6),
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
