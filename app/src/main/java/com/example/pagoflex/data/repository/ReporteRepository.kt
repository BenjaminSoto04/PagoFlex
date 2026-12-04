package com.example.pagoflex.data.repository

import com.example.pagoflex.data.remote.RetrofitClient
import com.example.pagoflex.data.remote.Sondeo
import com.example.pagoflex.data.remote.api.ReporteApi
import com.example.pagoflex.data.remote.dto.EstadoRequest
import com.example.pagoflex.data.remote.dto.ReporteDto
import com.example.pagoflex.data.remote.dto.ReporteMensajeDto
import com.example.pagoflex.data.remote.dto.ReporteMensajeRequest
import com.example.pagoflex.data.remote.dto.ReporteRegistroRequest
import com.example.pagoflex.data.remote.llamarApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

data class Reporte(
    val id: Long = 0,
    val tipo: String,
    val compromiso: String,
    val descripcion: String,
    val fecha: String,
    val idUsuario: Long,
    val estado: String = "PENDIENTE"
)

data class ReporteMensaje(
    val id: Long = 0,
    val idReporte: Long,
    val idRemitente: Long,
    val rolRemitente: String,
    val contenido: String,
    val fechaHora: String
)

interface ReporteRepository {
    /** Devuelve el id del reporte creado. El servidor agrega la descripcion como primer mensaje. */
    suspend fun insert(reporte: Reporte): Result<Long>
    fun getAll(): Flow<List<Reporte>>
    fun getByUsuario(idUsuario: Long): Flow<List<Reporte>>
    fun observeById(id: Long): Flow<Reporte?>
    suspend fun getById(id: Long): Reporte?
    suspend fun actualizarEstado(id: Long, estado: String): Result<Unit>
    fun getMensajes(idReporte: Long): Flow<List<ReporteMensaje>>
    suspend fun enviarMensaje(
        idReporte: Long,
        idRemitente: Long,
        rolRemitente: String,
        contenido: String,
        fechaHora: String
    ): Result<Unit>
}

private const val INTERVALO_REPORTES_MS = 5_000L

private fun ReporteDto.aModelo() = Reporte(
    id = id,
    tipo = tipo,
    compromiso = compromiso,
    descripcion = descripcion,
    fecha = fecha,
    idUsuario = idUsuario,
    estado = estado ?: "PENDIENTE"
)

private fun ReporteMensajeDto.aModelo() = ReporteMensaje(
    id = id,
    idReporte = idReporte,
    idRemitente = idRemitente,
    rolRemitente = rolRemitente,
    contenido = contenido,
    fechaHora = fechaHora
)

class ReporteRepositoryImpl(
    private val api: ReporteApi = RetrofitClient.reportes
) : ReporteRepository {

    override suspend fun insert(reporte: Reporte): Result<Long> = llamarApi {
        val creado = api.crear(
            ReporteRegistroRequest(
                tipo = reporte.tipo,
                compromiso = reporte.compromiso,
                descripcion = reporte.descripcion,
                fecha = reporte.fecha,
                idUsuario = reporte.idUsuario
            )
        )
        Sondeo.notificarCambio()
        creado.id
    }

    override fun getAll(): Flow<List<Reporte>> =
        Sondeo.observar(INTERVALO_REPORTES_MS) { api.listar().map { it.aModelo() } }

    override fun getByUsuario(idUsuario: Long): Flow<List<Reporte>> =
        Sondeo.observar(INTERVALO_REPORTES_MS) { api.porUsuario(idUsuario).map { it.aModelo() } }

    override fun observeById(id: Long): Flow<Reporte?> =
        Sondeo.observar(INTERVALO_REPORTES_MS) { api.obtener(id).aModelo() }

    // Devuelve null si el reporte no existe o no hay conexion.
    override suspend fun getById(id: Long): Reporte? =
        try {
            api.obtener(id).aModelo()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    override suspend fun actualizarEstado(id: Long, estado: String): Result<Unit> =
        llamarApi(mapOf(404 to "Reporte no encontrado")) {
            api.actualizarEstado(id, EstadoRequest(estado))
            Sondeo.notificarCambio()
        }

    override fun getMensajes(idReporte: Long): Flow<List<ReporteMensaje>> =
        Sondeo.observar(INTERVALO_REPORTES_MS) { api.mensajes(idReporte).map { it.aModelo() } }

    override suspend fun enviarMensaje(
        idReporte: Long,
        idRemitente: Long,
        rolRemitente: String,
        contenido: String,
        fechaHora: String
    ): Result<Unit> = llamarApi(mapOf(404 to "Reporte no encontrado")) {
        api.enviarMensaje(
            idReporte,
            ReporteMensajeRequest(idRemitente, rolRemitente, contenido, fechaHora)
        )
        Sondeo.notificarCambio()
    }
}