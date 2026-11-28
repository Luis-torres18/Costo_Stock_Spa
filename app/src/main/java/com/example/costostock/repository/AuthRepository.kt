package com.example.costostock.repository

import com.example.costostock.AccountStatus
import com.example.costostock.SellerFicha
import com.example.costostock.User
import com.example.costostock.data.model.LoginRequest
import com.example.costostock.data.model.RefreshRequest
import com.example.costostock.data.model.RegisterRequest
import com.example.costostock.data.model.StatusRequest
import com.example.costostock.data.model.TokenResponse
import com.example.costostock.data.model.UpdateProfileRequest
import com.example.costostock.data.model.toUser
import com.example.costostock.data.remote.AuthApiService
import com.example.costostock.data.remote.RetrofitInstance
import com.example.costostock.data.remote.SessionManager
import com.example.costostock.data.remote.apiCall
import retrofit2.HttpException

/**
 * Repositorio de autenticación (como PostRepository en la guía): la app llama al
 * microservicio auth-service a través de Retrofit.
 *
 *   App ──Retrofit──► auth-service (tu PC, puerto 8081) ──► base de datos H2 (usuarios y sesiones)
 *
 * Las reglas (quién puede entrar, quién aprueba) viven en el backend; aquí solo se guarda el TOKEN.
 */
class AuthRepository(
    private val api: AuthApiService = RetrofitInstance.authApi
) {

    /** LOGIN: el backend revisa correo y contraseña y solo deja entrar cuentas APROBADAS. */
    suspend fun login(correo: String, password: String): Result<User> = apiCall {
        val tokens = api.login(LoginRequest(normalizar(correo), password))
        guardarSesion(tokens)
        tokens.user.toUser()
    }

    /**
     * REGISTRO. El backend no entrega token al registrar, así que:
     *  - CLIENTE: queda APROBADO y se inicia sesión de inmediato con la misma contraseña.
     *  - VENDEDOR: queda PENDIENTE (envía su ficha) hasta que un administrador lo apruebe.
     */
    suspend fun registrar(
        nombre: String,
        correo: String,
        telefono: String,
        password: String,
        rol: String,
        ficha: SellerFicha? = null
    ): Result<User> = apiCall {
        val creado = api.register(
            RegisterRequest(
                correo = normalizar(correo),
                password = password,
                role = rol,
                nombre = nombre.trim(),
                telefono = telefono.trim(),
                ficha = if (rol == "VENDEDOR") ficha else null
            )
        ).toUser()

        if (creado.status == AccountStatus.APROBADA) {
            val tokens = api.login(LoginRequest(creado.correo, password))
            guardarSesion(tokens)
            tokens.user.toUser()
        } else {
            creado
        }
    }

    /**
     * Al abrir la app: si hay una sesión guardada, pide tokens nuevos con el refreshToken.
     * Devuelve null si no hay sesión (o el backend ya no la acepta) -> se muestra el login.
     */
    suspend fun restaurarSesion(): Result<User?> = apiCall {
        val refresh = SessionManager.refreshToken ?: return@apiCall null
        try {
            val tokens = api.refresh(RefreshRequest(refresh))
            guardarSesion(tokens)
            tokens.user.toUser()
        } catch (e: HttpException) {
            if (e.code() >= 500) throw e // backend con problemas: se conserva la sesión para el próximo intento
            SessionManager.cerrar()      // sesión vencida, revocada o cuenta rechazada
            null
        }
    }

    /** PUT del propio perfil: solo nombre y teléfono. */
    suspend fun actualizarPerfil(nombre: String, telefono: String): Result<User> = apiCall {
        api.updateMe(UpdateProfileRequest(nombre.trim(), telefono.trim())).toUser()
    }

    // ---------------- Solicitudes (solo administrador: lo exige el backend) ----------------

    /** Pendientes y ya revisadas, para mostrar también el historial. */
    suspend fun solicitudes(): Result<List<User>> = apiCall {
        api.requests(todas = true).map { it.toUser() }
    }

    suspend fun aprobar(id: Long): Result<User> = apiCall {
        api.setStatus(id, StatusRequest(AccountStatus.APROBADA.name)).toUser()
    }

    suspend fun rechazar(id: Long): Result<User> = apiCall {
        api.setStatus(id, StatusRequest(AccountStatus.RECHAZADA.name)).toUser()
    }

    /** Olvida la sesión en el teléfono. Devuelve el refreshToken para invalidarlo también en el servidor. */
    fun cerrarSesionLocal(): String? {
        val refresh = SessionManager.refreshToken
        SessionManager.cerrar()
        return refresh
    }

    /** Invalida el refreshToken en el servidor (si falla no importa: la sesión local ya se borró). */
    suspend fun cerrarSesionEnServidor(refreshToken: String) {
        apiCall { api.logout(RefreshRequest(refreshToken)) }
    }

    // ---------------------------------- Ayudantes ----------------------------------

    private fun guardarSesion(tokens: TokenResponse) {
        SessionManager.guardar(tokens.accessToken, tokens.refreshToken, tokens.expiresIn, tokens.user.id)
    }

    private fun normalizar(correo: String) = correo.trim().lowercase()
}
