package com.example.costostock.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.costostock.AccountStatus
import com.example.costostock.SellerFicha
import com.example.costostock.User
import com.example.costostock.data.remote.ApiException
import com.example.costostock.data.remote.SessionManager
import com.example.costostock.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel que mantiene el estado de la sesión (como PostViewModel en la guía):
 *  - usuarioActual: quién inició sesión (null = nadie)
 *  - solicitudes:   cuentas de vendedor por revisar (solo admin)
 * Las funciones "suspend" devuelven un Result para que cada pantalla muestre
 * su propio "cargando..." y el mensaje de error.
 *
 * Es AndroidViewModel solo para poder leer el TOKEN guardado en el teléfono.
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AuthRepository

    // Flujo mutable (privado) y su versión pública de solo lectura
    private val _usuarioActual = MutableStateFlow<User?>(null)
    val usuarioActual: StateFlow<User?> = _usuarioActual

    private val _solicitudes = MutableStateFlow<List<User>>(emptyList())
    val solicitudes: StateFlow<List<User>> = _solicitudes

    /** true cuando el backend rechazó el TOKEN (sesión vencida o revocada): hay que volver al login. */
    private val _sesionExpirada = MutableStateFlow(false)
    val sesionExpirada: StateFlow<Boolean> = _sesionExpirada

    init {
        SessionManager.inicializar(application)
        repository = AuthRepository()
    }

    /** Al abrir la app: si quedó un TOKEN guardado, entra directo sin pedir la contraseña. */
    suspend fun restaurarSesion(): Result<User?> =
        repository.restaurarSesion().onSuccess { usuario -> iniciar(usuario) }

    suspend fun login(correo: String, password: String): Result<User> =
        repository.login(correo, password).onSuccess { usuario -> iniciar(usuario) }

    /**
     * Registra la cuenta. Si queda APROBADA (cliente) la sesión ya queda iniciada;
     * si queda PENDIENTE (vendedor) solo se devuelve para mostrar el aviso.
     */
    suspend fun registrar(
        nombre: String,
        correo: String,
        telefono: String,
        password: String,
        rol: String,
        ficha: SellerFicha? = null
    ): Result<User> =
        repository.registrar(nombre, correo, telefono, password, rol, ficha).onSuccess { usuario ->
            if (usuario.status == AccountStatus.APROBADA) iniciar(usuario)
        }

    suspend fun actualizarPerfil(nombre: String, telefono: String): Result<User> =
        repository.actualizarPerfil(nombre, telefono)
            .onSuccess { _usuarioActual.value = it }
            .revisarSesion()

    // ---------------- Solicitudes (solo administrador) ----------------

    fun cargarSolicitudes() {
        viewModelScope.launch {
            repository.solicitudes()
                .onSuccess { _solicitudes.value = it }
                .revisarSesion()
        }
    }

    suspend fun aprobar(solicitud: User): Result<User> =
        repository.aprobar(solicitud.id)
            .onSuccess { reemplazarSolicitud(it) }
            .revisarSesion()

    suspend fun rechazar(solicitud: User): Result<User> =
        repository.rechazar(solicitud.id)
            .onSuccess { reemplazarSolicitud(it) }
            .revisarSesion()

    fun cerrarSesion() {
        val refresh = repository.cerrarSesionLocal()
        _usuarioActual.value = null
        _solicitudes.value = emptyList()
        _sesionExpirada.value = false
        // También se invalida en el servidor (sin esperar: la sesión local ya se borró)
        if (refresh != null) {
            viewModelScope.launch { repository.cerrarSesionEnServidor(refresh) }
        }
    }

    // ---------------------------------- Ayudantes ----------------------------------

    private fun iniciar(usuario: User?) {
        _usuarioActual.value = usuario
        if (usuario?.role == "ADMINISTRADOR") cargarSolicitudes()
    }

    private fun reemplazarSolicitud(actualizada: User) {
        _solicitudes.value = _solicitudes.value.map { if (it.id == actualizada.id) actualizada else it }
    }

    /** Si el backend respondió 401 (TOKEN vencido o revocado), avisa para volver al login. */
    private fun <T> Result<T>.revisarSesion(): Result<T> = onFailure { error ->
        if (error is ApiException && error.codigoHttp == 401 && _usuarioActual.value != null) {
            _sesionExpirada.value = true
        }
    }
}
