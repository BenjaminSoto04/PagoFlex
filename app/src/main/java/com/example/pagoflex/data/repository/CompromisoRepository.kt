package com.example.pagoflex.data.repository

import com.example.pagoflex.data.remote.Fechas
import com.example.pagoflex.data.remote.RetrofitClient
import com.example.pagoflex.data.remote.api.CompromisoApi
import com.example.pagoflex.data.remote.dto.ActualizacionPagoRequest
import com.example.pagoflex.data.remote.dto.AnulacionRequest
import com.example.pagoflex.data.remote.dto.CompromisoActualizacionRequest
import com.example.pagoflex.data.remote.dto.CompromisoDto
import com.example.pagoflex.data.remote.dto.CompromisoRegistroRequest
import com.example.pagoflex.data.remote.dto.VencimientoRequest
import com.example.pagoflex.data.remote.llamarApi
import com.example.pagoflex.model.Compromiso
import com.example.pagoflex.model.EstadoCompromiso
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap
import com.example.pagoflex.data.remote.conSondeo

interface CompromisoRepository {
    fun getAll(): Flow<List<Compromiso>>
    suspend fun getAllSync(): List<Compromiso>
    fun getByUsuario(userId: Long): Flow<List<Compromiso>>
    suspend fun getById(id: Long): Compromiso?

    @Deprecated("El servidor asigna el ID; este valor ya no se usa.")
    suspend fun nextId(): Long

    suspend fun insert(c: Compromiso): Result<Unit>
    suspend fun update(c: Compromiso): Result<Unit>
    suspend fun updateEstado(id: Long, estado: EstadoCompromiso): Result<Unit>
    suspend fun marcarPagado(id: Long, folioUnico: String?): Result<Unit>
    suspend fun anular(id: Long, motivo: String? = null): Result<Unit>
    suspend fun delete(id: Long): Result<Unit>
}
private const val INTERVALO_COMPROMISOS_MS = 8_000L
private fun estadoDe(texto: String?): EstadoCompromiso =
    runCatching { EstadoCompromiso.valueOf(texto.orEmpty().trim().uppercase().replace(' ', '_')) }
        .getOrDefault(EstadoCompromiso.PENDIENTE)

private fun CompromisoDto.aModelo(nombreEmpresa: String) = Compromiso(
    id = idCompromiso,
    folio = folio,
    idUsuario = idUsuarioFinal,
    idEmpresa = idEmpresa,
    empresa = nombreEmpresa,
    concepto = concepto,
    numeroCuota = numeroCuota,
    totalCuotas = totalCuotas,
    monto = monto,
    fechaVencimiento = Fechas.fechaDesdeIso(fechaVencimiento),
    estado = estadoDe(estado),
    recargoAplicado = recargoAplicado ?: 0,
    motivoAnulacion = motivoAnulacion,
    // El servidor no tiene un folio unico propio del compromiso: se reutiliza el folio.
    folioUnico = folio
)

/** Listas compartidas entre instancias para que los Flow se actualicen tras cada cambio. */
internal object CompromisosCache {
    val todos = MutableStateFlow<List<Compromiso>>(emptyList())
    private val porUsuario = ConcurrentHashMap<Long, MutableStateFlow<List<Compromiso>>>()

    fun deUsuario(id: Long): MutableStateFlow<List<Compromiso>> =
        porUsuario.getOrPut(id) { MutableStateFlow(emptyList()) }

    private suspend fun convertir(dtos: List<CompromisoDto>): List<Compromiso> {
        val nombres = EmpresasCache.nombres()
        return dtos.map { it.aModelo(nombres[it.idEmpresa].orEmpty()) }
    }

    suspend fun cargarTodos() {
        todos.value = convertir(RetrofitClient.compromisos.listar())
    }

    suspend fun cargarUsuario(id: Long) {
        deUsuario(id).value = convertir(RetrofitClient.compromisos.porUsuario(id))
    }

    suspend fun intentar(bloque: suspend () -> Unit) {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Se conserva la ultima lista conocida.
        }
    }

    /** Vuelve a leer solo las listas que alguien esta observando. */
    suspend fun refrescarObservados() {
        if (todos.subscriptionCount.value > 0) intentar { cargarTodos() }
        for ((id, flujo) in porUsuario) {
            if (flujo.subscriptionCount.value > 0) intentar { cargarUsuario(id) }
        }
    }
}

class CompromisoRepositoryImpl(
    /** Id del usuario con sesion; se usa como ejecutivo en las anulaciones. */
    private val usuarioActual: () -> Long = { -1L },
    private val api: CompromisoApi = RetrofitClient.compromisos
) : CompromisoRepository {

    override fun getAll(): Flow<List<Compromiso>> =
        CompromisosCache.todos.conSondeo(INTERVALO_COMPROMISOS_MS) { CompromisosCache.cargarTodos() }

    override suspend fun getAllSync(): List<Compromiso> =
        llamarApi {
            CompromisosCache.cargarTodos()
            CompromisosCache.todos.value
        }.getOrThrow()

    override fun getByUsuario(userId: Long): Flow<List<Compromiso>> =
        CompromisosCache.deUsuario(userId)
            .conSondeo(INTERVALO_COMPROMISOS_MS) { CompromisosCache.cargarUsuario(userId) }

    override suspend fun getById(id: Long): Compromiso? =
        try {
            val nombres = EmpresasCache.nombres()
            api.obtener(id).let { it.aModelo(nombres[it.idEmpresa].orEmpty()) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    @Deprecated("El servidor asigna el ID; este valor ya no se usa.")
    override suspend fun nextId(): Long = 0L

    override suspend fun insert(c: Compromiso): Result<Unit> = llamarApi {
        api.registrar(
            CompromisoRegistroRequest(
                idUsuarioFinal = c.idUsuario,
                idEmpresa = c.idEmpresa,
                concepto = c.concepto,
                numeroCuota = c.numeroCuota,
                totalCuotas = c.totalCuotas,
                monto = c.monto,
                fechaVencimiento = Fechas.fechaAIso(c.fechaVencimiento)
            )
        )
        CompromisosCache.refrescarObservados()
    }

    /**
     * Room guardaba la fila completa; el servidor tiene un endpoint por tipo de
     * cambio. Se compara con el estado actual y se llama solo al que corresponde.
     */
    override suspend fun update(c: Compromiso): Result<Unit> =
        llamarApi(mapOf(404 to "Compromiso no encontrado")) {
            val actual = api.obtener(c.id)
            val fechaIso = Fechas.fechaAIso(c.fechaVencimiento)

            val datosCambiaron = actual.concepto != c.concepto ||
                    actual.numeroCuota != c.numeroCuota ||
                    actual.totalCuotas != c.totalCuotas ||
                    actual.monto != c.monto ||
                    actual.fechaVencimiento.take(10) != fechaIso
            if (datosCambiaron) {
                api.actualizar(
                    c.id,
                    CompromisoActualizacionRequest(c.concepto, c.numeroCuota, c.totalCuotas, c.monto, fechaIso)
                )
            }

            val estadoActual = estadoDe(actual.estado)
            if (c.estado != estadoActual || c.recargoAplicado != (actual.recargoAplicado ?: 0)) {
                aplicarEstado(c, estadoActual)
            }
            CompromisosCache.refrescarObservados()
        }

    private suspend fun aplicarEstado(c: Compromiso, estadoActual: EstadoCompromiso) {
        when (c.estado) {
            EstadoCompromiso.PENDIENTE, EstadoCompromiso.VENCIDO ->
                api.actualizarVencimiento(c.id, VencimientoRequest(c.estado.name, c.recargoAplicado))

            EstadoCompromiso.PAGADO ->
                api.actualizarPago(
                    c.id,
                    ActualizacionPagoRequest(
                        estado = EstadoCompromiso.PAGADO.name,
                        numeroCuota = c.numeroCuota,
                        fechaVencimiento = Fechas.fechaAIso(c.fechaVencimiento),
                        recargoAplicado = c.recargoAplicado
                    )
                )

            EstadoCompromiso.EN_REVISION -> api.marcarRevision(c.id)

            EstadoCompromiso.ANULADO ->
                if (estadoActual != EstadoCompromiso.ANULADO) {
                    api.anular(c.id, AnulacionRequest(usuarioActual(), motivoPara(c.motivoAnulacion)))
                }
        }
    }

    private fun motivoPara(motivo: String?): String =
        motivo?.trim()?.takeIf { it.isNotEmpty() } ?: "Sin motivo especificado"

    override suspend fun updateEstado(id: Long, estado: EstadoCompromiso): Result<Unit> =
        llamarApi(mapOf(404 to "Compromiso no encontrado")) {
            val actual = api.obtener(id)
            val base = actual.aModelo("")
            val recargo = when (estado) {
                EstadoCompromiso.VENCIDO -> EmpresasCache.recargoDe(base.idEmpresa)
                EstadoCompromiso.PENDIENTE -> 0
                else -> base.recargoAplicado
            }
            aplicarEstado(base.copy(estado = estado, recargoAplicado = recargo), estadoDe(actual.estado))
            CompromisosCache.refrescarObservados()
        }

    // El folio unico del compromiso lo asigna el servidor; el parametro se ignora.
    override suspend fun marcarPagado(id: Long, folioUnico: String?): Result<Unit> =
        updateEstado(id, EstadoCompromiso.PAGADO)

    override suspend fun anular(id: Long, motivo: String?): Result<Unit> =
        llamarApi(mapOf(404 to "Compromiso no encontrado")) {
            api.anular(id, AnulacionRequest(usuarioActual(), motivoPara(motivo)))
            CompromisosCache.refrescarObservados()
        }

    override suspend fun delete(id: Long): Result<Unit> =
        Result.failure(
            IllegalStateException("Eliminar compromisos no está disponible. Usa la anulación.")
        )
}