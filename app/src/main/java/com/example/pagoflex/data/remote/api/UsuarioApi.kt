package com.example.pagoflex.data.remote.api

import com.example.pagoflex.data.remote.dto.*
import retrofit2.Response
import retrofit2.http.*

interface UsuarioApi {
    @POST("api/usuarios")
    suspend fun registrar(@Body body: UsuarioRegistroRequest): UsuarioDto

    @POST("api/usuarios/login")
    suspend fun login(@Body body: LoginRequest): UsuarioDto

    @POST("api/usuarios/verificar-respuesta")
    suspend fun verificarRespuesta(@Body body: VerificarRespuestaRequest): UsuarioDto

    @GET("api/usuarios")
    suspend fun listar(): List<UsuarioDto>

    @GET("api/usuarios/{id}")
    suspend fun obtener(@Path("id") id: Long): UsuarioDto

    @GET("api/usuarios/correo/{email}")
    suspend fun obtenerPorCorreo(@Path("email") email: String): UsuarioDto

    @PUT("api/usuarios/{id}/perfil")
    suspend fun actualizarPerfil(@Path("id") id: Long, @Body body: PerfilRequest): UsuarioDto

    @PUT("api/usuarios/{id}/rol")
    suspend fun cambiarRol(@Path("id") id: Long, @Body body: RolRequest): UsuarioDto

    @PATCH("api/usuarios/{id}/activo")
    suspend fun cambiarActivo(@Path("id") id: Long, @Body body: ActivoRequest): UsuarioDto

    @PUT("api/usuarios/{id}/contrasena")
    suspend fun cambiarContrasena(@Path("id") id: Long, @Body body: CambioContrasenaRequest): Response<Unit>

    @GET("api/usuarios/pregunta")
    suspend fun pregunta(@Query("email") email: String): PreguntaDto

    @PUT("api/usuarios/reset-contrasena")
    suspend fun resetContrasena(@Body body: ResetContrasenaRequest): Response<Unit>
}