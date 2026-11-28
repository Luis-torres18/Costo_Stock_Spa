package com.example.costostock.data.remote

import com.example.costostock.data.model.ErrorResponse
import com.google.gson.Gson
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Error listo para mostrar al usuario.
 * [codigoHttp]: 400, 401, 403, 409... (0 = sin conexión con el servidor).
 */
class ApiException(
    message: String,
    val codigoHttp: Int
) : Exception(message)

/**
 * Ejecuta una llamada al backend y la envuelve en un Result:
 *  - éxito      -> Result.success(datos)
 *  - error HTTP -> Result.failure(ApiException con el mensaje que mandó el backend)
 *  - sin red    -> Result.failure(ApiException "No se pudo conectar...")
 * Así las pantallas nunca se caen por un error de red: solo muestran el mensaje.
 */
suspend fun <T> apiCall(llamada: suspend () -> T): Result<T> =
    try {
        Result.success(llamada())
    } catch (e: CancellationException) {
        throw e // la corrutina se canceló (p. ej. se cerró la pantalla): no es un error
    } catch (e: ApiException) {
        Result.failure(e)
    } catch (e: HttpException) {
        Result.failure(e.aApiException())
    } catch (e: IOException) {
        Result.failure(
            ApiException(
                "No se pudo conectar con el servidor. Revisa que el microservicio esté encendido " +
                        "y que la dirección en RetrofitInstance sea la de tu PC.",
                0
            )
        )
    } catch (e: Exception) {
        Result.failure(ApiException("Respuesta inesperada del servidor.", -1))
    }

/**
 * Lee el JSON de error del backend: {"error": "El correo ya está registrado"}.
 * Ojo: el cuerpo del error solo se puede leer una vez, por eso se convierte aquí y no en otro lado.
 */
fun HttpException.aApiException(): ApiException {
    val cuerpo = try {
        response()?.errorBody()?.string()
    } catch (_: Exception) {
        null
    }
    val error = cuerpo?.let {
        try {
            Gson().fromJson(it, ErrorResponse::class.java)
        } catch (_: Exception) {
            null
        }
    }
    // Los errores genéricos de Spring (traen "path") dicen cosas como "Not Found": mejor un mensaje propio
    val mensaje = error?.error?.takeIf { it.isNotBlank() && error.path == null } ?: mensajePorDefecto(code())
    return ApiException(mensaje, code())
}

/** Si el backend no mandó un mensaje propio. */
internal fun mensajePorDefecto(codigoHttp: Int): String = when (codigoHttp) {
    400 -> "Los datos enviados no son válidos."
    401 -> "Tu sesión expiró. Vuelve a iniciar sesión."
    403 -> "No tienes permisos para esta acción."
    404 -> "No se encontró lo que buscabas en el servidor."
    in 500..599 -> "El servidor tuvo un problema. Intenta de nuevo en unos segundos."
    else -> "Error del servidor ($codigoHttp)."
}
