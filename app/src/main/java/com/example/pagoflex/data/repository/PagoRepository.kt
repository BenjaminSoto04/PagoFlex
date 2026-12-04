package com.example.pagoflex.data.repository

import com.example.pagoflex.data.remote.Fechas
import com.example.pagoflex.data.remote.RetrofitClient
import com.example.pagoflex.data.remote.api.CompromisoApi
import com.example.pagoflex.data.remote.api.PagoApi
import com.example.pagoflex.data.remote.dto.PagoDto
import com.example.pagoflex.data.remote.dto.PagoRegistroRequest
import com.example.pagoflex.data.remote.llamarApi
import com.example.pagoflex.model.Pago
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.pagoflex.data.remote.conSondeo
interface PagoRepository {
    fun getAll(): Flow<List<Pago>>
    suspend fun getAllSync(): List<Pago>
    suspend fun getByCompromiso(idCompromiso: Long): Pago?
    suspend fun insert(p: Pago): Result<Unit>
    suspend fun update(p: Pago): Result<Unit>
}
private const val INTERVALO_PAGOS_MS = 8_000L

private fun PagoDto.aModelo() = Pago(
    id = id,
    numeroComprobante = numeroComprobante.orEmpty(),
    idCompromiso = compromisoId,
    fechaHora = Fechas.fechaHoraDesdeIso(fechaPago),
    montoPagado = montoPagado,
    canal = canal.orEmpty(),
    medioPago = metodoPago.orEmpty(),
    folioUnico = folioUnico,
    cuotaPagada = cuotaPagada,
    fechaVencimientoCuota = fechaVencimientoCuota?.let { Fechas.fechaDesdeIso(it) }
)

internal object PagosCache {
    val todos = MutableStateFlow<List<Pago>>(emptyList())

    suspend fun cargar() {
        todos.value = RetrofitClient.pagos.listar().map { it.aModelo() }
    }

    suspend fun intentar() {
        try {
            cargar()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Se conserva la ultima lista conocida.
        }
    }

    suspend fun refrescarSiObservado() {
        if (todos.subscriptionCount.value > 0) intentar()
    }
}

class PagoRepositoryImpl(
    private val api: PagoApi = RetrofitClient.pagos,
    private val compromisoApi: CompromisoApi = RetrofitClient.compromisos
) : PagoRepository {

    override fun getAll(): Flow<List<Pago>> =
        PagosCache.todos.conSondeo(INTERVALO_PAGOS_MS) { PagosCache.cargar() }

    override suspend fun getAllSync(): List<Pago> =
        llamarApi {
            PagosCache.cargar()
            PagosCache.todos.value
        }.getOrThrow()

    override suspend fun getByCompromiso(idCompromiso: Long): Pago? =
        try {
            api.porCompromiso(idCompromiso).map { it.aModelo() }.maxByOrNull { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    /**
     * Registra el pago en el servidor. Usuario y empresa se toman del compromiso;
     * el servidor asigna ID, folio y comprobante, marca la cuota como PAGADO y
     * crea la cuota siguiente cuando corresponde.
     */
    override suspend fun insert(p: Pago): Result<Unit> =
        llamarApi(mapOf(404 to "Compromiso no encontrado")) {
            val compromiso = compromisoApi.obtener(p.idCompromiso)
            api.registrar(
                PagoRegistroRequest(
                    usuarioId = compromiso.idUsuarioFinal,
                    compromisoId = compromiso.idCompromiso,
                    empresaId = compromiso.idEmpresa,
                    montoPagado = p.montoPagado,
                    cuotaPagada = p.cuotaPagada,
                    metodoPago = p.medioPago,
                    fechaVencimientoCuota = p.fechaVencimientoCuota?.let { Fechas.fechaAIso(it) },
                    canal = p.canal
                )
            )
            PagosCache.refrescarSiObservado()
            CompromisosCache.refrescarObservados()
        }

    // Los pagos no se editan en el servidor; el folio unico ya lo asigna al crearse.
    override suspend fun update(p: Pago): Result<Unit> = Result.success(Unit)
}