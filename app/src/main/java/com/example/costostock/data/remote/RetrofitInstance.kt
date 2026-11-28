package com.example.costostock.data.remote

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Singleton con la configuración de Retrofit (como en la guía).
 * Cada microservicio corre en su propio puerto, así que tiene su propia URL base.
 */
object RetrofitInstance {

    /**
     * Dónde corre el microservicio (tu PC). CAMBIA ESTO según cómo pruebes la app:
     *  - Emulador de Android Studio:  "http://10.0.2.2"      (10.0.2.2 = tu PC vista desde el emulador)
     *  - Celular físico (misma WiFi): "http://192.168.1.50"  (la IP de tu PC: en Windows, ipconfig -> Dirección IPv4)
     */
    private const val SERVIDOR = "http://10.0.2.2"

    /** auth-service: registro, login, perfil y solicitudes (puerto 8081). Debe terminar en "/". */
    const val URL_AUTH = "$SERVIDOR:8081/"

    // Microservicios de tus compañeros (cada uno con su puerto):
    // const val URL_PRODUCTOS = "$SERVIDOR:8083/"

    /** Muestra en Logcat (filtro "okhttp") cada petición: método, URL, código y tiempo. */
    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    /** Cliente sin token: solo para renovar el token (si llevara el interceptor se llamaría a sí mismo). */
    private val clienteSinToken: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Cliente normal: AuthInterceptor agrega "Authorization: Bearer <TOKEN>" y lo renueva cuando vence. */
    private val clienteConToken: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor { tokenApi })
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun crearRetrofit(baseUrl: String, cliente: OkHttpClient = clienteConToken): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)                                    // URL base del microservicio
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())  // Conversor JSON
            .build()

    // ---------------- Un servicio por microservicio (se instancia una sola vez) ----------------

    /** auth-service: registro, login, perfil y solicitudes. */
    val authApi: AuthApiService by lazy {
        crearRetrofit(URL_AUTH).create(AuthApiService::class.java)
    }

    // Para agregar el microservicio de un compañero basta una línea (el token se agrega solo):
    // val productosApi: ProductosApiService by lazy {
    //     crearRetrofit(URL_PRODUCTOS).create(ProductosApiService::class.java)
    // }

    /** Solo para AuthInterceptor: renovar el token en auth-service. */
    internal val tokenApi: TokenApiService by lazy {
        crearRetrofit(URL_AUTH, clienteSinToken).create(TokenApiService::class.java)
    }
}
