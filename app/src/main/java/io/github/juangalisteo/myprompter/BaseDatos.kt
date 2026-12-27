package io.github.juangalisteo.myprompter

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** Guarda los guiones en una base de datos SQLite dentro del móvil. */
class BaseDatos private constructor(private val context: Context) :
    SQLiteOpenHelper(context, "guiones.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE guiones (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                titulo TEXT NOT NULL,
                texto TEXT NOT NULL,
                segundos INTEGER NOT NULL,
                hecho INTEGER NOT NULL DEFAULT 0
            )"""
        )
        meterGuionPrueba(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, antigua: Int, nueva: Int) {
        if (antigua < 2) meterGuionPrueba(db)
    }

    /** Un guion de un minuto, para probar la app recién instalada. */
    private fun meterGuionPrueba(db: SQLiteDatabase) {
        val texto = context.resources.openRawResource(R.raw.guion_prueba)
            .bufferedReader().use { it.readText().trim() }
        val valores = ContentValues().apply {
            put("titulo", context.getString(R.string.guion_prueba))
            put("texto", texto)
            put("segundos", 60)
            put("hecho", 0)
        }
        db.insertOrThrow("guiones", null, valores)
    }

    fun listar(): List<Guion> = consultar(null, null)

    fun buscar(id: Long): Guion? = consultar("id = ?", arrayOf(id.toString())).firstOrNull()

    /** Crea el guion si es nuevo o lo actualiza. Devuelve su id. */
    fun guardar(guion: Guion): Long {
        val valores = ContentValues().apply {
            put("titulo", guion.titulo)
            put("texto", guion.texto)
            put("segundos", guion.segundos)
            put("hecho", if (guion.hecho) 1 else 0)
        }
        if (guion.id == 0L) return writableDatabase.insertOrThrow("guiones", null, valores)
        writableDatabase.update("guiones", valores, "id = ?", arrayOf(guion.id.toString()))
        return guion.id
    }

    fun borrar(id: Long) {
        writableDatabase.delete("guiones", "id = ?", arrayOf(id.toString()))
    }

    private fun consultar(filtro: String?, datos: Array<String>?): List<Guion> {
        val columnas = arrayOf("id", "titulo", "texto", "segundos", "hecho")
        val lista = mutableListOf<Guion>()
        readableDatabase.query("guiones", columnas, filtro, datos, null, null, "id DESC").use { c ->
            while (c.moveToNext()) {
                lista += Guion(
                    id = c.getLong(0),
                    titulo = c.getString(1),
                    texto = c.getString(2),
                    segundos = c.getInt(3),
                    hecho = c.getInt(4) == 1,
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
