package com.example.pagoflex.data.remote.dto

import com.example.pagoflex.data.local.entity.PreguntasSeguridad
import com.example.pagoflex.data.local.entity.UserEntity

/** Espejo de UsuarioResponse del backend. */
data class UsuarioDto(
    val id: Long,
    val codigo: String?,
    val nombre: String,
    val rut: String?,
    val email: String,
    val rol: String,
    val telefono: String?,
    val comuna: String?,
    val empresaId: Long?,
    val area: String?,
    val cargo: String?,
    val activo: Boolean,
    val fechaIncorporacion: String?,
    val avisosDias: Int?,
    val avisosActivos: Boolean,
    val empresa: String?,
    val agenteAsignadoId: Long?,
    val fotoUri: String?,
    val preguntaSeguridad: String?
)

/**
 * El backend nunca devuelve passwordHash, salt ni respuestaSeguridad, por lo que
 * quedan vacios en la entidad. La verificacion de claves ocurre en el servidor.
 */
fun UsuarioDto.aEntidad() = UserEntity(
    id = id,
    codigo = codigo,
    nombre = nombre,
    rut = rut,
    email = email,
    passwordHash = "",
    salt = "",
    rol = rol,
    telefono = telefono,
    comuna = comuna,
    empresaId = empresaId,
    area = area,
    cargo = cargo,
    activo = activo,
    fechaIncorporacion = fechaIncorporacion,
    avisosDias = avisosDias,
    avisosActivos = avisosActivos,
    empresa = empresa,
    agenteAsignadoId = agenteAsignadoId,
    fotoUri = fotoUri?.takeIf { it.isNotBlank() },
    preguntaSeguridad = preguntaSeguridad ?: PreguntasSeguridad.PREGUNTA_DEFAULT,
    respuestaSeguridad = ""
)

// Los campos null no se envian (Gson los omite), lo que permite actualizaciones parciales.

data class LoginRequest(val email: String, val password: String)

data class UsuarioRegistroRequest(
    val nombre: String,
    val email: String,
    val password: String,
    val rut: String? = null,
    val telefono: String? = null,
    val comuna: String? = null,
    val empresa: String? = null,
    val preguntaSeguridad: String? = null,
    val respuestaSeguridad: String? = null
)

data class PerfilRequest(
    val nombre: String? = null,
    val email: String? = null,
    val telefono: String? = null,
    val comuna: String? = null,
    val avisosDias: Int? = null,
    val avisosActivos: Boolean? = null,
    val preguntaSeguridad: String? = null,
    val respuestaSeguridad: String? = null,
    val fotoUri: String? = null
)

data class RolRequest(val rol: String, val empresaId: Long? = null, val empresa: String? = null)

data class ActivoRequest(val activo: Boolean)

data class CambioContrasenaRequest(val actual: String, val nueva: String)

data class ResetContrasenaRequest(
    val email: String,
    val respuestaSeguridad: String,
    val nuevaPassword: String
)

data class PreguntaDto(val pregunta: String)

/** Espejo de EmpresasResponse del backend. */
data class EmpresaDto(
    val id: Long,
    val codigo: String,
    val razonSocial: String,
    val nombreFantasia: String,
    val rut: String,
    val rubro: String,
    val email: String,
    val telefono: String,
    val recargo: Int?
)

data class VerificarRespuestaRequest(val email: String, val respuestaSeguridad: String)