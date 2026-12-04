package com.example.pagoflex.data.remote

import com.google.gson.JsonParser
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** Lanza HttpException si la respuesta no fue 2xx (para endpoints sin cuerpo, como 204). */
fun Response<Unit>.exigirExito() {
    if (!isSuccessful) throw HttpException(this)
}

/**
 * Traduce un error de red o HTTP a la excepcion que ya manejan los ViewModels:
 * 403 -> IllegalStateException (cuenta deshabilitada), el resto -> IllegalArgumentException.
 * [sobrescribir] permite fijar un texto propio para ciertos codigos HTTP.
 */
fun traducirError(e: Throwable, sobrescribir: Map<Int, String> = emptyMap()): Throwable = when (e) {
    is HttpException -> {
        val status = e.code()
        val mensaje = sobrescribir[status]
            ?: if (status in 502..504) "El servicio no está disponible por el momento. Inténtalo más tarde."
            else mensajeDelCuerpo(e)
                ?: "Error del servidor ($status)"
        if (status == 403 || status in 502..504) IllegalStateException(mensaje) else IllegalArgumentException(mensaje)
    }
    is IOException -> IllegalStateException(
        "No se pudo conectar con el servidor. Verifica tu conexión e inténtalo nuevamente."
    )
    else -> e
}

private fun mensajeDelCuerpo(e: HttpException): String? = try {
    val texto = e.response()?.errorBody()?.string().orEmpty()
    val json = JsonParser.parseString(texto).asJsonObject
    val base = json.get("message")?.takeIf { !it.isJsonNull }?.asString
    val detalle = json.getAsJsonArray("details")
        ?.firstOrNull()?.asJsonObject
        ?.get("message")?.takeIf { !it.isJsonNull }?.asString
    listOfNotNull(base, detalle).joinToString(": ").ifBlank { null }
} catch (_: Exception) {
    null
}

/** Ejecuta una llamada a la API y devuelve Result con el error ya traducido. */
suspend fun <T> llamarApi(
    sobrescribir: Map<Int, String> = emptyMap(),
    bloque: suspend () -> T
): Result<T> = try {
    Result.success(bloque())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(traducirError(e, sobrescribir))
}