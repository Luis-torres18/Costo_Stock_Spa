package com.example.costostock.data.remote

import com.example.costostock.data.model.LoginRequest
import com.example.costostock.data.model.RefreshRequest
import com.example.costostock.data.model.RegisterRequest
import com.example.costostock.data.model.StatusRequest
import com.example.costostock.data.model.TokenResponse
import com.example.costostock.data.model.UpdateProfileRequest
import com.example.costostock.data.model.UserResponse
import retrofit2.Call
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints del microservicio auth-service (igual que ApiService de la guía: Retrofit genera
 * la implementación). Las rutas son relativas a RetrofitInstance.URL_AUTH.
 *
 * El header "Authorization: Bearer <TOKEN>" NO se escribe aquí: lo agrega AuthInterceptor
 * a todas las peticiones que lo necesitan.
 */
interface AuthApiService {

    // ---------------- Públicas (sin token) ----------------

    /** Registro: devuelve el usuario (sin token). CLIENTE queda APROBADO; VENDEDOR queda PENDIENTE. */
    @POST("api/auth/register")
    suspend fun register(@Body datos: RegisterRequest): UserResponse

    /** Login: correo + contraseña -> TOKEN. */
    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginRequest): TokenResponse

    /** Tokens nuevos con el refreshToken (al abrir la app, para no pedir la contraseña). */
    @POST("api/auth/refresh")
    suspend fun refresh(@Body datos: RefreshRequest): TokenResponse

    /** Cierra la sesión en el servidor (invalida el refreshToken). Responde 204 sin cuerpo. */
    @POST("api/auth/logout")
    suspend fun logout(@Body datos: RefreshRequest): Response<Unit>

    // ---------------- Con token ----------------

    @GET("api/auth/me")
    suspend fun me(): UserResponse

    @PUT("api/auth/me")
    suspend fun updateMe(@Body datos: UpdateProfileRequest): UserResponse

    // ---------------- Solo ADMINISTRADOR ----------------

    /** todas = true: incluye las solicitudes ya aprobadas o rechazadas (historial). */
    @GET("api/admin/requests")
    suspend fun requests(@Query("todas") todas: Boolean): List<UserResponse>

    @PATCH("api/admin/users/{id}/status")
    suspend fun setStatus(@Path("id") id: Long, @Body datos: StatusRequest): UserResponse
}

/**
 * Renovación del token "sin suspend" (Call + execute()): la usa AuthInterceptor,
 * que corre dentro de OkHttp y no puede llamar funciones suspend.
 */
interface TokenApiService {

    @POST("api/auth/refresh")
    fun refresh(@Body datos: RefreshRequest): Call<TokenResponse>
}
