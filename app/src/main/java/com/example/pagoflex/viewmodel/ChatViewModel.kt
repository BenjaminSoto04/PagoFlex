package com.example.pagoflex.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.pagoflex.data.local.entity.ConversacionEntity
import com.example.pagoflex.data.local.entity.MensajeEntity
import com.example.pagoflex.data.repository.ChatRepository
import com.example.pagoflex.data.repository.RepositoryProvider
import com.example.pagoflex.data.repository.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val repo: ChatRepository = RepositoryProvider.chat(application)
    private val userRepo: UserRepository = RepositoryProvider.users(application)

    private val mapaVacio = listOf(0L to "").drop(1).toMap()
    private val _nombresUsuarios = MutableStateFlow(mapaVacio)
    val nombresUsuarios = _nombresUsuarios.asStateFlow()

    private val _usuariosAsignados = MutableStateFlow<List<Long>>(emptyList())
    val usuariosAsignados = _usuariosAsignados.asStateFlow()

    private val _conversacionId = MutableStateFlow<Long?>(null)
    val conversacionId: StateFlow<Long?> = _conversacionId.asStateFlow()

    private val _conversacionActual = MutableStateFlow<ConversacionEntity?>(null)
    val conversacionActual: StateFlow<ConversacionEntity?> = _conversacionActual.asStateFlow()

    private val _mensajes = MutableStateFlow<List<MensajeEntity>>(emptyList())
    val mensajes: StateFlow<List<MensajeEntity>> = _mensajes.asStateFlow()

    private val _conversaciones = MutableStateFlow<List<ConversacionEntity>>(emptyList())
    val conversaciones: StateFlow<List<ConversacionEntity>> = _conversaciones.asStateFlow()

    /** Error de la ultima operacion (enviar, crear, finalizar), para mostrarlo en pantalla. */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val fmt = DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm")

    private var usuarioConvJob: Job? = null
    private var conversacionDetalleJob: Job? = null
    private var mensajesJob: Job? = null
    private var bandejaConvsJob: Job? = null
    private var usuariosMapJob: Job? = null

    private fun ahora(): String = LocalDateTime.now().format(fmt)

    fun limpiarError() { _error.value = null }

    fun initUsuario(userId: Long) {
        usuarioConvJob?.cancel()
        usuarioConvJob = viewModelScope.launch {
            repo.observeConversacionByUsuario(userId).collect { conv ->
                _conversacionActual.value = conv
                if (conv != null) {
                    if (_conversacionId.value != conv.id || mensajesJob == null) {
                        _conversacionId.value = conv.id
                        observarMensajes(conv.id)
                    }
                } else {
                    _conversacionId.value = null
                    mensajesJob?.cancel()
                    _mensajes.value = emptyList()
                }
            }
        }
    }

    private fun observarMensajes(convId: Long) {
        mensajesJob?.cancel()
        mensajesJob = viewModelScope.launch {
            repo.getMensajes(convId).collect { lista ->
                _mensajes.value = lista
            }
        }
    }

    fun enviarUsuario(userId: Long, texto: String) {
        if (texto.isBlank()) return
        _error.value = null
        viewModelScope.launch {
            val actual = repo.getConversacionByUsuario(userId)
            if (actual != null && actual.estado.equals("FINALIZADO", ignoreCase = true)) {
                return@launch
            }

            val convId: Long = actual?.id ?: _conversacionId.value ?: run {
                val creada = repo.getOrCreateConversacion(userId, ahora())
                val nuevoId = creada.getOrNull()
                if (nuevoId == null) {
                    _error.value = creada.exceptionOrNull()?.message
                        ?: "No pudimos iniciar la conversación. Inténtalo nuevamente."
                    return@launch
                }
                _conversacionId.value = nuevoId
                observarMensajes(nuevoId)
                nuevoId
            }

            // El servidor agrega solo el aviso del sistema tras el primer mensaje del usuario.
            repo.enviarMensaje(
                convId = convId,
                remitenteId = userId,
                rol = "USUARIO",
                contenido = texto.trim(),
                fecha = ahora()
            ).onFailure {
                _error.value = it.message ?: "No pudimos enviar el mensaje. Inténtalo nuevamente."
            }
        }
    }

    fun initAgente() {
        val agenteId = com.example.pagoflex.data.session.SessionManager.userId(getApplication())
        bandejaConvsJob?.cancel()
        bandejaConvsJob = viewModelScope.launch {
            repo.getAllConversaciones().collect { _conversaciones.value = it }
        }
        usuariosMapJob?.cancel()
        usuariosMapJob = viewModelScope.launch {
            userRepo.getAll().collect { usuarios ->
                _nombresUsuarios.value = usuarios.associate { it.id to it.nombre }
                _usuariosAsignados.value = usuarios
                    .filter { it.rol == "USUARIO" && it.agenteAsignadoId == agenteId }
                    .map { it.id }
            }
        }
    }

    fun abrirConversacion(convId: Long) {
        _conversacionId.value = convId
        conversacionDetalleJob?.cancel()
        conversacionDetalleJob = viewModelScope.launch {
            repo.observeConversacionById(convId).collect { conv ->
                _conversacionActual.value = conv
            }
        }
        observarMensajes(convId)
    }

    fun cerrarConversacion() {
        conversacionDetalleJob?.cancel()
        mensajesJob?.cancel()
        _conversacionId.value = null
        _conversacionActual.value = null
        _mensajes.value = emptyList()
    }

    fun responderAgente(agenteId: Long, texto: String) {
        val id = _conversacionId.value ?: return
        if (texto.isBlank()) return
        _error.value = null
        viewModelScope.launch {
            val conv = repo.getConversacionById(id)
            if (conv == null) {
                _error.value = "No pudimos verificar la conversación. Revisa tu conexión e inténtalo nuevamente."
                return@launch
            }
            if (conv.estado.equals("FINALIZADO", ignoreCase = true)) return@launch

            repo.enviarMensaje(
                convId = id,
                remitenteId = agenteId,
                rol = "AGENTE",
                contenido = texto.trim(),
                fecha = ahora()
            ).onFailure {
                _error.value = it.message ?: "No pudimos enviar el mensaje. Inténtalo nuevamente."
            }
        }
    }

    fun finalizarConversacion(convId: Long? = _conversacionId.value) {
        val id = convId ?: return
        _error.value = null
        viewModelScope.launch {
            repo.cambiarEstadoConversacion(id, "FINALIZADO").onFailure {
                _error.value = it.message ?: "No pudimos finalizar la conversación. Inténtalo nuevamente."
            }
        }
    }

    /**
     * Crea una conversacion nueva. La conversacion anterior se conserva con su
     * estado actual (FINALIZADO) como historial del usuario.
     */
    fun iniciarNuevaConversacion(userId: Long) {
        if (userId <= 0) return
        _error.value = null
        viewModelScope.launch {
            // Evita crear varias conversaciones si el usuario toca el boton
            // mas de una vez antes de que llegue la actualizacion.
            val actual = repo.getConversacionByUsuario(userId)
            if (actual != null && !actual.estado.equals("FINALIZADO", ignoreCase = true)) {
                return@launch
            }
            repo.crearNuevaConversacion(userId, ahora()).onFailure {
                _error.value = it.message ?: "No pudimos iniciar la conversación. Inténtalo nuevamente."
            }
        }
    }
}