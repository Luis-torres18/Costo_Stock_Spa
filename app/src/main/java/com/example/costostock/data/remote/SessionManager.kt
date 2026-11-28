package com.example.costostock.data.remote

import android.content.Context
import android.content.SharedPreferences

/**
 * Guarda el TOKEN de la sesión.
 * Se guarda también en SharedPreferences (almacenamiento privado de la app), así al
 * volver a abrir la app la sesión sigue iniciada sin escribir la contraseña.
 */
object SessionManager {

    private const val ARCHIVO = "sesion_auth_service"
    private const val MARGEN_MS = 60_000L // se renueva 1 minuto antes de que venza

    private var prefs: SharedPreferences? = null

    /** TOKEN actual (accessToken). Va en el header Authorization de cada petición protegida. */
    @Volatile
    var token: String? = null
        private set

    /** Sirve UNA vez: el backend entrega uno nuevo en cada renovación. */
    @Volatile
    var refreshToken: String? = null
        private set

    @Volatile
    var userId: Long? = null
        private set

    @Volatile
    private var venceEn: Long = 0L

    /** Se llama una vez al abrir la app para recuperar la sesión guardada. */
    @Synchronized
    fun inicializar(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
        prefs = p
        token = p.getString("token", null)
        refreshToken = p.getString("refreshToken", null)
        userId = p.getLong("userId", -1L).takeIf { it >= 0 }
        venceEn = p.getLong("venceEn", 0L)
    }

    /** [expiraEnSegundos] viene del backend (expiresIn), normalmente 900 (15 minutos). */
    @Synchronized
    fun guardar(token: String, refreshToken: String, expiraEnSegundos: Long, userId: Long) {
        this.token = token
        this.refreshToken = refreshToken
        this.userId = userId
        this.venceEn = System.currentTimeMillis() + expiraEnSegundos * 1000L - MARGEN_MS

        val editor = prefs?.edit() ?: return
        editor.putString("token", token)
        editor.putString("refreshToken", refreshToken)
        editor.putLong("userId", userId)
        editor.putLong("venceEn", venceEn)
        editor.apply()
    }

    fun haySesionGuardada(): Boolean = refreshToken != null

    /** true si no hay token o está por vencer: hay que renovarlo antes de usarlo. */
    fun tokenPorVencer(): Boolean = token == null || System.currentTimeMillis() >= venceEn

    @Synchronized
    fun cerrar() {
        token = null
        refreshToken = null
        userId = null
        venceEn = 0L
        prefs?.edit()?.clear()?.apply()
    }
}
