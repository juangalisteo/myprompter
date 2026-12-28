package io.github.juangalisteo.myprompter

/** Un guion está igual que la última vez que se unió con el PC, se ha cambiado, o no se sabe. */
const val LIMPIO = 0
const val CAMBIADO = 1
const val SIN_SABER = 2 // Los que ya estaban antes de que se sincronizara en los dos sentidos.

/** Lo que se espera a borrar en el PC, por si se pulsa «Deshacer». */
const val ESPERA_BORRAR_MS = 9000L

/** Un guion del PC que se ha eliminado aquí. */
data class Eliminado(val archivo: String, val huella: String, val cuando: Long)

/** Lo que hay que hacer para que el móvil y el PC tengan los mismos guiones. */
sealed interface Paso {
    /** Crear en el PC uno que solo está aquí. */
    data class Subir(val guion: Guion) : Paso
    /** Llevar al PC lo que se ha cambiado aquí. */
    data class Cambiar(val guion: Guion, val archivo: String, val titulo: String) : Paso
    /** Eliminar en el PC lo que se ha eliminado aquí. */
    data class BorrarAlli(val eliminado: Eliminado) : Paso
    /** Traer uno que solo está en el PC. */
    data class Bajar(val nuevo: GuionPc) : Paso
    /** Traer lo que se ha cambiado en el PC. */
    data class PonerAlDia(val guion: Guion, val nuevo: GuionPc) : Paso
    /** Es el mismo guion: solo se apunta cuál es su archivo. */
    data class Enlazar(val guion: Guion, val nuevo: GuionPc) : Paso
    /** Eliminar aquí lo que se ha eliminado en el PC. */
    data class BorrarAqui(val guion: Guion) : Paso
    /** No está en el PC: antes de borrar nada, se vuelve a mirar. */
    data class Falta(val archivo: String) : Paso
    /** Se ha cambiado en los dos sitios: lo de aquí se guarda aparte y no se pierde ninguno. */
    data class Separar(val guion: Guion) : Paso
    /** Ya no hace falta recordar que se eliminó. */
    data class Olvidar(val archivo: String) : Paso
}

/**
 * Compara los guiones del móvil con los del PC y dice qué hay que hacer. No toca nada.
 * Con [faltaban] van los archivos que ya no estaban al mirar un momento antes: solo entonces
 * se dan por eliminados, porque al guardar un archivo puede desaparecer un instante.
 */
fun repartir(
    mios: List<Guion>, eliminados: List<Eliminado>, delPc: List<GuionPc>,
    faltaban: Set<String>, ahora: Long,
): List<Paso> {
    val pasos = mutableListOf<Paso>()
    val porArchivo = delPc.associateBy { it.archivo }
    val unidos = mios.mapNotNull { it.archivo }.toSet()
    val vistos = mutableSetOf<String>()

    for (uno in eliminados) {
        val alli = porArchivo[uno.archivo]
        if (alli == null || alli.huella != uno.huella || uno.archivo in unidos) {
            // Ya no está, o se ha cambiado allí después: entonces vuelve a salir aquí.
            pasos += Paso.Olvidar(uno.archivo)
            continue
        }
        vistos += uno.archivo
        if (ahora - uno.cuando !in 0 until ESPERA_BORRAR_MS) pasos += Paso.BorrarAlli(uno)
    }

    for (guion in mios.filter { it.archivo != null }) {
        val alli = porArchivo[guion.archivo]
        // Si solo le han cambiado el nombre al archivo, es el mismo guion.
            ?: delPc.find {
                (it.huella == guion.huella || it.texto.isNotBlank() && it.texto == guion.texto) &&
                    it.archivo !in unidos && it.archivo !in vistos
            }
        if (alli == null) {
            pasos += when {
                guion.archivo!! !in faltaban -> Paso.Falta(guion.archivo)
                guion.tocado == CAMBIADO -> Paso.Subir(guion)
                else -> Paso.BorrarAqui(guion)
            }
            continue
        }
        vistos += alli.archivo
        val iguales = guion.titulo == alli.titulo && guion.texto == alli.texto &&
            guion.segundos == alli.segundos
        val alDia = guion.archivo == alli.archivo && guion.huella == alli.huella &&
            guion.tocado == LIMPIO && guion.creado == alli.creado
        when {
            alDia -> Unit
            iguales -> pasos += Paso.Enlazar(guion, alli)
            alli.huella == guion.huella && guion.tocado != LIMPIO -> {
                // Si allí le han cambiado el nombre y aquí solo el texto, vale el nombre de allí.
                val mismo = guion.titulo == guion.archivo?.dropLast(3)
                pasos += Paso.Cambiar(guion, alli.archivo, if (mismo) alli.titulo else guion.titulo)
            }
            else -> {
                if (guion.tocado == CAMBIADO) pasos += Paso.Separar(guion)
                pasos += Paso.PonerAlDia(guion, alli)
            }
        }
    }

    for (guion in mios.filter { it.archivo == null }) {
        val alli = delPc.find {
            it.archivo !in vistos && it.titulo == nombreValido(guion.titulo) && it.texto == guion.texto
        }
        if (alli != null) {
            vistos += alli.archivo
            pasos += Paso.Enlazar(guion, alli)
        } else if (guion.titulo.isNotBlank() || guion.texto.isNotBlank()) {
            pasos += Paso.Subir(guion)
        }
    }

    delPc.filter { it.archivo !in vistos }.forEach { pasos += Paso.Bajar(it) }
    return pasos
}
