package com.example.pagoflex.data.remote.dto

import com.example.pagoflex.data.local.entity.ConversacionEntity
import com.example.pagoflex.data.local.entity.MensajeEntity

// ---------- Reportes ----------

data class ReporteDto(
    val id: Long,
    val tipo: String,
    val compromiso: String,
    val descripcion: String,
    val fecha: String,
    val idUsuario: Long,
    val estado: String?
)

data class ReporteRegistroRequest(
    val tipo: String,
    val compromiso: String,
    val descripcion: String,
    val fecha: String,
    val idUsuario: Long
)

data class ReporteMensajeDto(
    val id: Long,
    val idReporte: Long,
    val idRemitente: Long,
    val rolRemitente: String,
    val contenido: String,
    val fechaHora: String
)

data class ReporteMensajeRequest(
    val idRemitente: Long,
    val rolRemitente: String,
    val contenido: String,
    val fechaHora: String
)

/** Cuerpo de PUT .../estado, usado por reportes y conversaciones. */
data class EstadoRequest(val estado: String)

// ---------- Chat con el agente ----------

data class ConversacionDto(
    val id: Long,
    val idUsuario: Long,
    val fechaCreacion: String,
    val estado: String?
)

data class ConversacionRegistroRequest(
    val idUsuario: Long,
    val fechaCreacion: String,
    val estado: String? = null
)

data class MensajeDto(
    val id: Long,
    val idConversacion: Long,
    val idRemitente: Long,
    val rolRemitente: String,
    val contenido: String,
    val fechaHora: String
)

data class MensajeRegistroRequest(
    val idRemitente: Long,
    val rolRemitente: String,
    val contenido: String,
    val fechaHora: String
)

fun ConversacionDto.aEntidad() = ConversacionEntity(
    id = id,
    idUsuario = idUsuario,
    fechaCreacion = fechaCreacion,
    estado = estado ?: "PENDIENTE"
)

fun MensajeDto.aEntidad() = MensajeEntity(
    id = id,
    idConversacion = idConversacion,
    idRemitente = idRemitente,
    rolRemitente = rolRemitente,
    contenido = contenido,
    fechaHora = fechaHora
)