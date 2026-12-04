package com.example.pagoflex.data.repository

import com.example.pagoflex.data.local.entity.ConversacionEntity
import com.example.pagoflex.data.local.entity.MensajeEntity
import com.example.pagoflex.data.remote.RetrofitClient
import com.example.pagoflex.data.remote.Sondeo
import com.example.pagoflex.data.remote.api.ConversacionApi
import com.example.pagoflex.data.remote.dto.ConversacionRegistroRequest
import com.example.pagoflex.data.remote.dto.EstadoRequest
import com.example.pagoflex.data.remote.dto.MensajeRegistroRequest
import com.example.pagoflex.data.remote.dto.aEntidad
import com.example.pagoflex.data.remote.llamarApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun getConversacionesByUsuario(userId: Long): Flow<List<ConversacionEntity>>
    fun getAllConversaciones(): Flow<List<ConversacionEntity>>
    suspend fun getConversacionByUsuario(userId: Long): ConversacionEntity?
    fun observeConversacionByUsuario(userId: Long): Flow<ConversacionEntity?>
    fun observeConversacionById(convId: Long): Flow<ConversacionEntity?>
    suspend fun getConversacionById(convId: Long): ConversacionEntity?
    suspend fun getOrCreateConversacion(userId: Long, fecha: String): Result<Long>
    suspend fun crearNuevaConversacion(userId: Long, fecha: String): Result<Long>
    fun getMensajes(convId: Long): Flow<List<MensajeEntity>>
    suspend fun enviarMensaje(
        convId: Long,
        remitenteId: Long,
        rol: String,
        contenido: String,
        fecha: String
    ): Result<Unit>
    suspend fun cambiarEstadoConversacion(convId: Long, estado: String): Result<Unit>
    suspend fun countSistema(convId: Long): Int
}

private const val INTERVALO_CHAT_MS = 3_000L

class ChatRepositoryImpl(
    private val api: ConversacionApi = RetrofitClient.conversaciones
) : ChatRepository {

    /** Igual que Room: la conversacion mas reciente del usuario es la de id mayor. */
    private suspend fun ultimaDe(userId: Long): ConversacionEntity? =
        api.porUsuario(userId).maxByOrNull { it.id }?.aEntidad()

    override fun getConversacionesByUsuario(userId: Long): Flow<List<ConversacionEntity>> =
        Sondeo.observar(INTERVALO_CHAT_MS) {
            api.porUsuario(userId).map { it.aEntidad() }.sortedByDescending { it.id }
        }

    override fun getAllConversaciones(): Flow<List<ConversacionEntity>> =
        Sondeo.observar(INTERVALO_CHAT_MS) {
            api.listar().map { it.aEntidad() }.sortedByDescending { it.id }
        }

    override suspend fun getConversacionByUsuario(userId: Long): ConversacionEntity? =
        try {
            ultimaDe(userId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    override fun observeConversacionByUsuario(userId: Long): Flow<ConversacionEntity?> =
        Sondeo.observar(INTERVALO_CHAT_MS) { ultimaDe(userId) }

    override fun observeConversacionById(convId: Long): Flow<ConversacionEntity?> =
        Sondeo.observar(INTERVALO_CHAT_MS) { api.obtener(convId).aEntidad() }

    override suspend fun getConversacionById(convId: Long): ConversacionEntity? =
        try {
            api.obtener(convId).aEntidad()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    override suspend fun getOrCreateConversacion(userId: Long, fecha: String): Result<Long> = llamarApi {
        ultimaDe(userId)?.id ?: crear(userId, fecha)
    }

    /**
     * Crea una conversacion nueva sin tocar la anterior. La conversacion
     * previa conserva su estado (normalmente FINALIZADO) como historial.
     */
    override suspend fun crearNuevaConversacion(userId: Long, fecha: String): Result<Long> =
        llamarApi { crear(userId, fecha) }

    private suspend fun crear(userId: Long, fecha: String): Long {
        val creada = api.crear(ConversacionRegistroRequest(userId, fecha, "PENDIENTE"))
        Sondeo.notificarCambio()
        return creada.id
    }

    override fun getMensajes(convId: Long): Flow<List<MensajeEntity>> =
        Sondeo.observar(INTERVALO_CHAT_MS) { api.mensajes(convId).map { it.aEntidad() } }

    override suspend fun enviarMensaje(
        convId: Long,
        remitenteId: Long,
        rol: String,
        contenido: String,
        fecha: String
    ): Result<Unit> = llamarApi(mapOf(404 to "Conversación no encontrada")) {
        api.enviarMensaje(convId, MensajeRegistroRequest(remitenteId, rol, contenido, fecha))
        Sondeo.notificarCambio()
    }

    override suspend fun cambiarEstadoConversacion(convId: Long, estado: String): Result<Unit> =
        llamarApi(mapOf(404 to "Conversación no encontrada")) {
            api.actualizarEstado(convId, EstadoRequest(estado))
            Sondeo.notificarCambio()
        }

    override suspend fun countSistema(convId: Long): Int =
        try {
            api.mensajes(convId).count { it.rolRemitente.equals("SISTEMA", ignoreCase = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
}