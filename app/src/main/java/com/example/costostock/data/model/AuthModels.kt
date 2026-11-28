package com.example.costostock.data.model

import com.example.costostock.AccountStatus
import com.example.costostock.SellerFicha
import com.example.costostock.User

// ---------------------------------------------------------------------------
// Modelos del microservicio auth-service (repositorio costostock-backend).
// Cada clase calza campo a campo con el JSON; Gson hace la conversión.
// ---------------------------------------------------------------------------

/**
 * POST api/auth/register. [ficha] solo se envía cuando el rol es VENDEDOR
 * (SellerFicha ya tiene los mismos nombres de campos que espera el backend).
 */
data class RegisterRequest(
    val correo: String,
    val password: String,
    val role: String,
    val nombre: String,
    val telefono: String,
    val ficha: SellerFicha? = null
)

/** POST api/auth/login */
data class LoginRequest(
    val correo: String,
    val password: String
)

/** POST api/auth/refresh y api/auth/logout */
data class RefreshRequest(val refreshToken: String)

/** PUT api/auth/me: solo se puede cambiar nombre y teléfono. */
data class UpdateProfileRequest(
    val nombre: String,
    val telefono: String
)

/** PATCH api/admin/users/{id}/status: "APROBADA" o "RECHAZADA". */
data class StatusRequest(val status: String)

/** Usuario tal como lo devuelve el backend (nunca incluye la contraseña). */
data class UserResponse(
    val id: Long,
    val correo: String,
    val nombre: String?,
    val telefono: String?,
    val role: String,
    val status: String,
    /** Milisegundos de cuando pidió la cuenta (null si no necesitó aprobación). */
    val requestedAt: Long?,
    /** Solo viene en las cuentas de vendedor. */
    val ficha: SellerFicha?
)

/**
 * Respuesta de login y refresh:
 *  - accessToken: el TOKEN (cifrado). Va en "Authorization: Bearer ..." en las peticiones protegidas.
 *  - refreshToken: sirve UNA vez para pedir tokens nuevos (el backend lo cambia en cada uso).
 *  - expiresIn: segundos de vida del accessToken (900 = 15 minutos).
 */
data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String?,
    val expiresIn: Long,
    val user: UserResponse
)

/** Formato de error del backend: {"error": "Usuario o contraseña incorrectos"} */
data class ErrorResponse(
    val error: String?,
    /** Solo viene en los errores genéricos de Spring (ej: ruta inexistente). */
    val path: String?
)

fun UserResponse.toUser(): User = User(
    id = id,
    correo = correo,
    role = role,
    nombre = nombre.orEmpty(),
    telefono = telefono.orEmpty(),
    status = AccountStatus.entries.firstOrNull { it.name == status } ?: AccountStatus.PENDIENTE,
    requestedAtMillis = requestedAt ?: 0L,
    ficha = ficha
)
