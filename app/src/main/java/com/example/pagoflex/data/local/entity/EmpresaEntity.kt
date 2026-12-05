package com.example.pagoflex.data.local.entity

/** Modelo de empresa. Los datos vienen del servidor. */
data class EmpresaEntity(
    val id: Long,
    val codigo: String,
    val razonSocial: String,
    val nombreFantasia: String,
    val rut: String,
    val rubro: String,
    val email: String,
    val telefono: String,
    val recargo: Int
)