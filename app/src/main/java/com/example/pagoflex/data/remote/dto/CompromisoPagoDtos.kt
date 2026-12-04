package com.example.pagoflex.data.remote.dto

/** Espejo de CompromisoResponse del backend. */
data class CompromisoDto(
    val idCompromiso: Long,
    val folio: String,
    val idUsuarioFinal: Long,
    val idEmpresa: Long,
    val concepto: String,
    val numeroCuota: Int?,
    val totalCuotas: Int?,
    val monto: Int,
    val fechaVencimiento: String,
    val estado: String?,
    val recargoAplicado: Int?,
    val motivoAnulacion: String?
)

data class CompromisoRegistroRequest(
    val idUsuarioFinal: Long,
    val idEmpresa: Long,
    val concepto: String,
    val numeroCuota: Int?,
    val totalCuotas: Int?,
    val monto: Int,
    val fechaVencimiento: String,
    val idEjecutivoRegistro: Long? = null
)

data class CompromisoActualizacionRequest(
    val concepto: String,
    val numeroCuota: Int?,
    val totalCuotas: Int?,
    val monto: Int,
    val fechaVencimiento: String
)

data class ActualizacionPagoRequest(
    val estado: String,
    val numeroCuota: Int?,
    val fechaVencimiento: String,
    val recargoAplicado: Int
)

data class VencimientoRequest(val estado: String, val recargoAplicado: Int)

data class AnulacionRequest(val idEjecutivo: Long, val motivo: String)

data class AnulacionDto(val idCompromiso: Long, val estadoCompromiso: String?)

/** Espejo de PagoResponse del backend. */
data class PagoDto(
    val id: Long,
    val folioUnico: String?,
    val numeroComprobante: String?,
    val usuarioId: Long,
    val compromisoId: Long,
    val empresaId: Long,
    val montoPagado: Int,
    val cuotaPagada: Int?,
    val metodoPago: String?,
    val fechaPago: String?,
    val fechaVencimientoCuota: String?,
    val canal: String?,
    val fotoUri: String?
)

data class PagoRegistroRequest(
    val usuarioId: Long,
    val compromisoId: Long,
    val empresaId: Long,
    val montoPagado: Int,
    val cuotaPagada: Int?,
    val metodoPago: String,
    val fechaVencimientoCuota: String?,
    val canal: String?
)