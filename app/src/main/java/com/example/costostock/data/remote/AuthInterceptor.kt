package com.example.costostock.data.remote

import com.example.costostock.data.model.RefreshRequest
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Interceptor de OkHttp: se ejecuta antes de CADA petición al backend.
 *
 *  1. Rutas públicas (login, registro, refresh, logout): pasan sin token.
 *  2. Si el token está por vencer (dura 15 minutos), primero pide uno nuevo con el refreshToken.
 *  3. Agrega   Authorization: Bearer <TOKEN>
 *  4. Si igual responde 401, renueva el token y reintenta UNA vez.
 *
 * Como todos los servicios se crean con el mismo cliente, el token les llega a todos sin
 * escribir nada más. [tokenApi] es una función para crear el servicio recién cuando se necesita.
 */
class AuthInterceptor(private val tokenApi: () -> TokenApiService) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.url.encodedPath in RUTAS_PUBLICAS) {
            return chain.proceed(original)
        }

        val token = tokenVigente()
        val respuesta = chain.proceed(conToken(original, token))
        if (respuesta.code != 401 || token == null) {
            return respuesta
        }

        // 401 con token: puede que lo hayan revocado o que el reloj del teléfono esté desfasado
        val nuevo = renovar(tokenUsado = token) ?: return respuesta
        respuesta.close()
        return chain.proceed(conToken(original, nuevo))
    }

    private fun conToken(request: Request, token: String?): Request =
        if (token == null) {
            request
        } else {
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }

    /** El token actual, renovado antes si está por vencer. */
    private fun tokenVigente(): String? {
        if (!SessionManager.tokenPorVencer()) return SessionManager.token
        return renovar(tokenUsado = SessionManager.token) ?: SessionManager.token
    }

    /**
     * Pide tokens nuevos al backend (POST api/auth/refresh).
     * @Synchronized: si varias peticiones lo necesitan a la vez, solo la primera llama al backend.
     * Es importante porque cada refreshToken sirve UNA sola vez: si se usara dos veces, el backend
     * lo tomaría como un robo y cerraría todas las sesiones.
     *
     * Devuelve null si no hay sesión o el backend la rechazó (vencida, cuenta rechazada):
     * en ese caso borra la sesión local y la petición seguirá sin token -> 401 -> volver al login.
     * Si no hay conexión o el backend está caído lanza IOException: la sesión se conserva.
     */
    @Synchronized
    private fun renovar(tokenUsado: String?): String? {
        val actual = SessionManager.token
        if (actual != null && actual != tokenUsado && !SessionManager.tokenPorVencer()) {
            return actual // otra petición ya lo renovó mientras esta esperaba
        }
        val refresh = SessionManager.refreshToken ?: return null
        try {
            val respuesta = tokenApi().refresh(RefreshRequest(refresh)).execute()
            val nuevos = respuesta.body()
            return when {
                respuesta.isSuccessful && nuevos != null -> {
                    SessionManager.guardar(nuevos.accessToken, nuevos.refreshToken, nuevos.expiresIn, nuevos.user.id)
                    nuevos.accessToken
                }
                respuesta.code() in 400..499 -> {
                    SessionManager.cerrar()
                    null
                }
                else -> throw IOException("No se pudo renovar la sesión (HTTP ${respuesta.code()})")
            }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            // OkHttp solo acepta IOException desde un interceptor (otra excepción cerraría la app)
            throw IOException("Respuesta inválida al renovar la sesión", e)
        }
    }

    private companion object {
        val RUTAS_PUBLICAS = setOf(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/api/auth/logout"
        )
    }
}
