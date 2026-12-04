package com.example.pagoflex.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch

object Sondeo {
    private val cambios = MutableSharedFlow<Unit>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** Pide a todos los observadores activos que consulten de nuevo al servidor ahora mismo. */
    fun notificarCambio() {
        cambios.tryEmit(Unit)
    }

    private fun reloj(intervaloMs: Long): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(intervaloMs)
        }
    }

    /**
     * Consulta al servidor al empezar a observar, cada [intervaloMs] y tras cada
     * notificarCambio(). Un fallo de red conserva el ultimo valor; solo emite si cambia.
     * Solo consume red mientras alguien esta recolectando el Flow.
     */
    fun <T> observar(intervaloMs: Long = 3_000L, obtener: suspend () -> T): Flow<T> =
        merge(reloj(intervaloMs), cambios)
            .transform {
                val resultado = try {
                    Result.success(obtener())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (resultado.isSuccess) emit(resultado.getOrThrow())
            }
            .distinctUntilChanged()
}

private suspend fun intentarSilencioso(bloque: suspend () -> Unit) {
    try {
        bloque()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Se conserva la ultima lista conocida.
    }
}

/**
 * Envuelve una lista compartida: mientras alguien la observe, [refrescar] se ejecuta
 * al empezar (y se espera) y luego cada [intervaloMs]. Las mutaciones de la app siguen
 * actualizando la lista al instante, porque este Flow sigue siendo un suscriptor de ella.
 */
fun <T> StateFlow<T>.conSondeo(intervaloMs: Long, refrescar: suspend () -> Unit): Flow<T> {
    val origen = this
    return channelFlow {
        intentarSilencioso(refrescar)
        launch {
            while (true) {
                delay(intervaloMs)
                intentarSilencioso(refrescar)
            }
        }
        origen.collect { send(it) }
    }
}