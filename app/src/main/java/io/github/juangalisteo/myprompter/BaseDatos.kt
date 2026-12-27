package io.github.juangalisteo.myprompter

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Guarda los guiones en una base de datos SQLite dentro del móvil. */
class BaseDatos private constructor(private val context: Context) :
    SQLiteOpenHelper(context, "guiones.db", null, 5) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE guiones (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                titulo TEXT NOT NULL,
                texto TEXT NOT NULL,
                segundos INTEGER NOT NULL,
                hecho INTEGER NOT NULL DEFAULT 0,
                palabras_minuto INTEGER NOT NULL DEFAULT 150,
                tamano_letra INTEGER NOT NULL DEFAULT 30,
                lineas_visibles INTEGER NOT NULL DEFAULT 3
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, antigua: Int, nueva: Int) {
        // El guion que traía la 1.3.0 pasa a llamarse como el que carga el logo.
        if (antigua == 2) {
            val nombre = ContentValues().apply { put("titulo", nombreEjemplo()) }
            db.update("guiones", nombre, "titulo = ?", arrayOf("Guion de prueba"))
        }
        if (antigua < 4) {
            db.execSQL(
                "ALTER TABLE guiones ADD COLUMN palabras_minuto INTEGER NOT NULL DEFAULT 150"
            )
        }
        if (antigua < 5) {
            db.execSQL("ALTER TABLE guiones ADD COLUMN tamano_letra INTEGER NOT NULL DEFAULT 30")
            db.execSQL("ALTER TABLE guiones ADD COLUMN lineas_visibles INTEGER NOT NULL DEFAULT 3")
        }
    }

    private fun nombreEjemplo() = context.getString(R.string.guion_ejemplo)

    /** Añade el guion de ejemplo, de un minuto. */
    fun cargarEjemplo() {
        val texto = context.resources.openRawResource(R.raw.guion_ejemplo)
            .bufferedReader().use { it.readText().trim() }
        guardar(Guion(titulo = nombreEjemplo(), texto = texto, segundos = 60))
    }

    fun listar(): List<Guion> = consultar(null, null)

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
    }

    private fun columnas(guion: Guion) = ContentValues().apply {
        put("titulo", guion.titulo)
        put("texto", guion.texto)
        put("segundos", guion.segundos)
        put("hecho", if (guion.hecho) 1 else 0)
        put("palabras_minuto", guion.palabrasPorMinuto)
        put("tamano_letra", guion.tamanoLetra)
        put("lineas_visibles", guion.lineasVisibles)
    }

    fun borrar(id: Long) {
        writableDatabase.delete("guiones", "id = ?", arrayOf(id.toString()))
    }

    private fun consultar(filtro: String?, datos: Array<String>?): List<Guion> {
        val columnas = arrayOf(
            "id", "titulo", "texto", "segundos", "hecho",
            "palabras_minuto", "tamano_letra", "lineas_visibles",
        )
        val lista = mutableListOf<Guion>()
        readableDatabase.query("guiones", columnas, filtro, datos, null, null, "id DESC").use { c ->
            while (c.moveToNext()) {
                lista += Guion(
                    id = c.getLong(0),
                    titulo = c.getString(1),
                    texto = c.getString(2),
                    segundos = c.getInt(3),
                    hecho = c.getInt(4) == 1,
                    palabrasPorMinuto = c.getInt(5),
                    tamanoLetra = c.getInt(6),
                    lineasVisibles = c.getInt(7),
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
