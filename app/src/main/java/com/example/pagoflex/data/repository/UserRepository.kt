package com.example.pagoflex.data.repository

import com.example.pagoflex.data.local.entity.PreguntasSeguridad
import com.example.pagoflex.data.local.entity.UserEntity
import com.example.pagoflex.data.remote.RetrofitClient
import com.example.pagoflex.data.remote.api.EmpresaApi
import com.example.pagoflex.data.remote.api.UsuarioApi
import com.example.pagoflex.data.remote.dto.ActivoRequest
import com.example.pagoflex.data.remote.dto.CambioContrasenaRequest
import com.example.pagoflex.data.remote.dto.LoginRequest
import com.example.pagoflex.data.remote.dto.PerfilRequest
import com.example.pagoflex.data.remote.dto.ResetContrasenaRequest
import com.example.pagoflex.data.remote.dto.RolRequest
import com.example.pagoflex.data.remote.dto.UsuarioRegistroRequest
import com.example.pagoflex.data.remote.dto.aEntidad
import com.example.pagoflex.data.remote.exigirExito
import com.example.pagoflex.data.remote.traducirError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.pagoflex.data.remote.dto.VerificarRespuestaRequest
import com.example.pagoflex.data.remote.conSondeo

interface UserRepository {
    companion object {
        const val MENSAJE_CUENTA_DESHABILITADA =
            "Esta cuenta ha sido deshabilitada. Contacta a un agente o administrador."
    }

    suspend fun register(
        nombre: String,
        email: String,
        password: String,
        rol: String,
        telefono: String? = null,
        empresa: String? = null,
        preguntaSeguridad: String = PreguntasSeguridad.PREGUNTA_DEFAULT,
        respuestaSeguridad: String = PreguntasSeguridad.RESPUESTA_DEFAULT
    ): Result<Long>
    suspend fun login(email: String, password: String): Result<UserEntity>
    suspend fun getById(id: Long): UserEntity?
    suspend fun getByEmail(email: String): UserEntity?
    fun getAll(): Flow<List<UserEntity>>
    suspend fun updateProfile(user: UserEntity): Result<Unit>
    suspend fun updateRol(id: Long, rol: String): Result<Unit>
    suspend fun updateRolConEmpresa(id: Long, empresaId: Long): Result<Unit>
    suspend fun updateFoto(id: Long, fotoUri: String?): Result<Unit>
    suspend fun updateActivo(id: Long, activo: Boolean): Result<Unit>
    suspend fun changePassword(id: Long, oldPassword: String, newPassword: String): Result<Unit>

    /** Devuelve la pregunta de seguridad del correo indicado. */
    suspend fun obtenerPregunta(email: String): Result<String>

    /** Verifica en el servidor la respuesta de seguridad (correo o codigo de usuario). */
    suspend fun verificarRespuestaSeguridad(identificador: String, respuesta: String): Result<UserEntity>

    /** Restablece la clave validando la respuesta de seguridad en el servidor. */
    suspend fun resetPassword(email: String, respuestaSeguridad: String, newPassword: String): Result<Unit>

    @Deprecated("El servidor exige la respuesta de seguridad; usa la sobrecarga con respuesta.")
    suspend fun resetPassword(email: String, newPassword: String): Result<Unit>
}

/** Lista compartida entre instancias para que getAll() se actualice tras cada cambio. */
private object UsuariosCache {
    val lista = MutableStateFlow<List<UserEntity>>(emptyList())
}

class UserRepositoryImpl(
    private val api: UsuarioApi = RetrofitClient.usuarios,
    private val empresaApi: EmpresaApi = RetrofitClient.empresas
) : UserRepository {

    private suspend fun <T> llamar(
        sobrescribir: Map<Int, String> = emptyMap(),
        bloque: suspend () -> T
    ): Result<T> = try {
        Result.success(bloque())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(traducirError(e, sobrescribir))
    }

    private suspend fun refrescarLista() {
        try {
            UsuariosCache.lista.value = api.listar().map { it.aEntidad() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Se conserva la ultima lista conocida.
        }
    }

    private suspend fun refrescarSiHayObservadores() {
        if (UsuariosCache.lista.subscriptionCount.value > 0) refrescarLista()
    }

    override suspend fun register(
        nombre: String,
        email: String,
        password: String,
        rol: String,
        telefono: String?,
        empresa: String?,
        preguntaSeguridad: String,
        respuestaSeguridad: String
    ): Result<Long> = llamar(mapOf(409 to "El correo ya está registrado")) {
        // El registro publico siempre crea usuarios; el servidor fuerza el rol USUARIO.
        val creado = api.registrar(
            UsuarioRegistroRequest(
                nombre = nombre.trim(),
                email = email.trim().lowercase(),
                password = password,
                telefono = telefono,
                comuna = "Santiago",
                empresa = empresa,
                preguntaSeguridad = preguntaSeguridad.trim(),
                respuestaSeguridad = respuestaSeguridad
            )
        )
        refrescarSiHayObservadores()
        creado.id
    }

    override suspend fun login(email: String, password: String): Result<UserEntity> =
        llamar(mapOf(404 to "Usuario no encontrado")) {
            api.login(LoginRequest(email.trim(), password)).aEntidad()
        }

    // Devuelven null si el usuario no existe o no hay conexion.
    override suspend fun getById(id: Long): UserEntity? =
        try {
            api.obtener(id).aEntidad()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    override suspend fun getByEmail(email: String): UserEntity? =
        try {
            api.obtenerPorCorreo(email.trim().lowercase()).aEntidad()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    override fun getAll(): Flow<List<UserEntity>> =
        UsuariosCache.lista.conSondeo(15_000L) { refrescarLista() }

    override suspend fun updateProfile(user: UserEntity): Result<Unit> = llamar {
        api.actualizarPerfil(
            user.id,
            PerfilRequest(
                nombre = user.nombre,
                email = user.email,
                telefono = user.telefono,
                comuna = user.comuna,
                avisosDias = user.avisosDias,
                avisosActivos = user.avisosActivos,
                preguntaSeguridad = user.preguntaSeguridad.takeIf { it.isNotBlank() },
                respuestaSeguridad = user.respuestaSeguridad.takeIf { it.isNotBlank() },
                fotoUri = user.fotoUri
            )
        )
        refrescarSiHayObservadores()
    }

    override suspend fun updateRol(id: Long, rol: String): Result<Unit> = llamar {
        val nuevoRol = rol.trim().uppercase()
        require(nuevoRol in setOf("USUARIO", "EJECUTIVO", "AGENTE")) { "Rol invalido" }

        val body = if (nuevoRol == "EJECUTIVO") {
            // Igual que Room: conserva la empresa actual o usa la primera disponible.
            val actual = api.obtener(id)
            val empresa = actual.empresaId?.let { runCatching { empresaApi.obtener(it) }.getOrNull() }
                ?: empresaApi.listar().minByOrNull { it.id }
                ?: throw IllegalArgumentException("No hay empresas disponibles")
            RolRequest(nuevoRol, empresa.id, empresa.nombreFantasia)
        } else {
            RolRequest(nuevoRol)
        }
        api.cambiarRol(id, body)
        refrescarSiHayObservadores()
    }

    override suspend fun updateRolConEmpresa(id: Long, empresaId: Long): Result<Unit> =
        llamar(mapOf(404 to "Empresa no encontrada")) {
            val empresa = empresaApi.obtener(empresaId)
            api.cambiarRol(id, RolRequest("EJECUTIVO", empresa.id, empresa.nombreFantasia))
            refrescarSiHayObservadores()
        }

    override suspend fun updateFoto(id: Long, fotoUri: String?): Result<Unit> = llamar {
        // El servidor ignora null, asi que "" se usa para quitar la foto.
        api.actualizarPerfil(id, PerfilRequest(fotoUri = fotoUri ?: ""))
        refrescarSiHayObservadores()
    }

    override suspend fun updateActivo(id: Long, activo: Boolean): Result<Unit> =
        llamar(mapOf(404 to "Usuario no encontrado")) {
            api.cambiarActivo(id, ActivoRequest(activo))
            refrescarSiHayObservadores()
        }

    override suspend fun changePassword(id: Long, oldPassword: String, newPassword: String): Result<Unit> =
        llamar(mapOf(404 to "Usuario no encontrado")) {
            api.cambiarContrasena(id, CambioContrasenaRequest(oldPassword, newPassword)).exigirExito()
        }

    override suspend fun obtenerPregunta(email: String): Result<String> =
        llamar(mapOf(404 to "Correo no registrado")) {
            api.pregunta(email.trim().lowercase()).pregunta
        }

    override suspend fun verificarRespuestaSeguridad(
        identificador: String,
        respuesta: String
    ): Result<UserEntity> = llamar(mapOf(404 to "Correo no registrado")) {
        api.verificarRespuesta(VerificarRespuestaRequest(identificador.trim(), respuesta)).aEntidad()
    }


    override suspend fun resetPassword(
        email: String,
        respuestaSeguridad: String,
        newPassword: String
    ): Result<Unit> = llamar(mapOf(404 to "Correo no registrado")) {
        api.resetContrasena(
            ResetContrasenaRequest(email.trim().lowercase(), respuestaSeguridad, newPassword)
        ).exigirExito()
    }

    @Deprecated("El servidor exige la respuesta de seguridad; usa la sobrecarga con respuesta.")
    override suspend fun resetPassword(email: String, newPassword: String): Result<Unit> =
        Result.failure(
            IllegalStateException("Debes responder tu pregunta de seguridad para restablecer la contraseña")
        )
}