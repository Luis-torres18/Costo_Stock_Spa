package com.example.costostock

/**
 * Modelos de usuario que usan las pantallas.
 *
 * Antes las cuentas vivían en una lista en memoria (UserRepository). Ahora las maneja el
 * microservicio auth-service (repositorio costostock-backend): la app las pide por Retrofit
 * (ver repository/AuthRepository.kt y viewmodel/AuthViewModel.kt).
 * La contraseña ya NO se guarda en la app: solo se envía al backend al registrarse o iniciar sesión.
 */
enum class AccountStatus { APROBADA, PENDIENTE, RECHAZADA }

/**
 * Ficha de inscripción del vendedor. Los nombres de los campos son los mismos que espera
 * el backend, así que se envía tal cual al registrarse como VENDEDOR.
 */
data class SellerFicha(
    val businessRut: String,
    val legalName: String,
    val businessActivity: String,
    val activityStartDate: String,
    val region: String,
    val commune: String,
    val street: String,
    val municipalPatentNumber: String,
    val sanitaryResolutionNumber: String
)

data class User(
    /** Identificador de la cuenta en el backend (0 = todavía no se sabe). */
    val id: Long = 0L,
    val correo: String,
    val role: String,
    val nombre: String = "",
    val telefono: String = "",
    val status: AccountStatus = AccountStatus.APROBADA,
    /** Momento en que se pidió la cuenta (0 = no necesitó aprobación). */
    val requestedAtMillis: Long = 0L,
    val ficha: SellerFicha? = null
)

/** Administrador de ejemplo: lo crea el backend al arrancar (perfil dev de auth-service). */
const val DEMO_ADMIN_EMAIL = "admin@costostock.cl"
const val DEMO_ADMIN_PASSWORD = "Admin12345"

/**
 * Roles que necesitan la aprobación de un administrador antes de poder usarse.
 * El backend aplica la misma regla en el servidor.
 */
fun requiresApproval(role: String): Boolean =
    role == "VENDEDOR" || role == "ADMINISTRADOR"
