package com.example.pagoflex.data.local.entity

/** Modelo de conversacion con el agente. Los datos vienen del servidor. */
data class ConversacionEntity(
    val id: Long = 0,
    val idUsuario: Long,
    val fechaCreacion: String,
    val estado: String = "PENDIENTE"
)