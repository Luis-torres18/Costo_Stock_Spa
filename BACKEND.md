# Conexión de la app con el microservicio auth-service

Las cuentas **ya no se guardan en memoria** (el antiguo `UserRepository`). Las maneja el microservicio **auth-service**, repositorio [`costostock-backend`](https://github.com/TioBicho/costostock-backend), que corre en tu PC desde IntelliJ.
La app lo llama con **Retrofit** para:
- registrarse, incluida la ficha del vendedor;
- iniciar sesión con TOKEN;
- editar el perfil;
- que el administrador apruebe o rechace vendedores.

Productos, carrito, vouchers y preguntas siguen en memoria por ahora.

```text
App (emulador o celular) ──Retrofit──► http://IP-DEL-PC:8081 ──► auth-service (IntelliJ) ──► base de datos H2
```

## Archivos que intervienen

| Archivo | Para qué sirve |
|---|---|
| `data/remote/RetrofitInstance.kt` | **Dirección del PC** (`SERVIDOR`) y un servicio por microservicio (`authApi`, …). |
| `data/remote/AuthApiService.kt` | Los endpoints de auth-service: registro, login, refresh, logout, perfil y solicitudes. |
| `data/remote/AuthInterceptor.kt` | Agrega `Authorization: Bearer <TOKEN>` a cada petición y renueva el token cuando vence. |
| `data/remote/SessionManager.kt` | Guarda los tokens en el teléfono (SharedPreferences). |
| `data/remote/ApiCall.kt` | Convierte cualquier error en un mensaje para mostrar (usa el `error` que manda el backend). |
| `data/model/AuthModels.kt` | Las clases que calzan con el JSON del backend. |
| `repository/AuthRepository.kt` | Login, registro, restaurar la sesión al abrir la app, perfil y solicitudes. |
| `viewmodel/AuthViewModel.kt` | El estado de la sesión que usan las pantallas. |
| `User.kt` | `User`, `AccountStatus` y `SellerFicha`, que usan las pantallas. |

## 1. Apunta la app a tu PC

En `data/remote/RetrofitInstance.kt`, cambia `SERVIDOR`:

```kotlin
private const val SERVIDOR = "http://10.0.2.2"          // emulador de Android Studio
// private const val SERVIDOR = "http://192.168.1.50"   // celular físico: la IP de tu PC
```

- **Emulador**: no cambies nada.
- **Celular físico**: el PC y el celular deben estar en la misma WiFi.
  1. En el PC, ejecuta `ipconfig` y copia la "Dirección IPv4".
  2. Antes de abrir la app, comprueba la conexión: en el navegador del celular abre `http://ESA-IP:8081/api/auth/me`. Debe mostrar `{"error":"Falta el token"}`.

  Si no carga:
  - Permite Java en el Firewall de Windows para redes privadas, y revisa que la WiFi del PC esté marcada como "Privada".
  - En una WiFi de universidad o de invitados, usa el hotspot del celular.

Como se usa `http` (sin `https`), el `AndroidManifest.xml` incluye `android:usesCleartextTraffic="true"`.

## 2. Qué pasa con el token

1. **Login.** El backend responde con `accessToken`, que dura 15 minutos, y `refreshToken`. `SessionManager` los guarda.
2. **Cada petición protegida.** `AuthInterceptor` agrega el token. El login, el registro, el refresh y el logout van sin token.
3. **Antes de que venza.** El interceptor pide tokens nuevos a `api/auth/refresh` sin molestar al usuario. Cada `refreshToken` sirve una sola vez: si se usara dos veces, el backend cierra todas las sesiones por seguridad. El interceptor se encarga de no repetirlo.
4. **Al abrir la app.** Si hay una sesión guardada, se entra directo sin escribir la contraseña.
5. **Al cerrar sesión.** Se borra el token del teléfono y se invalida también en el servidor.
6. **Sesión vencida o cuenta rechazada.** La app vuelve al login con el aviso "Tu sesión expiró".

## 3. Cuentas

- **Cliente**: se registra y entra de inmediato.
- **Vendedor**: se registra con la ficha del negocio y queda **pendiente**. Entra cuando el administrador lo aprueba en **Perfil → Solicitudes**, donde también ve la ficha.
- **Administrador**: no se registra desde la app. El backend crea `admin@costostock.cl` / `Admin12345` al arrancar.

## 4. Agregar el microservicio de un compañero

El token **se envía solo**, así que no hay que tocar el interceptor:

1. **Modelo.** Crea la data class del JSON en `data/model/`.
2. **Endpoints.** Crea `data/remote/ProductosApiService.kt`. Las rutas van sin `/` inicial: `@GET("api/productos")`.
3. **URL y servicio.** En `RetrofitInstance.kt`, agrega:
   ```kotlin
   const val URL_PRODUCTOS = "$SERVIDOR:8083/"

   val productosApi: ProductosApiService by lazy {
       crearRetrofit(URL_PRODUCTOS).create(ProductosApiService::class.java)
   }
   ```
4. **Repositorio y ViewModel.** El repositorio usa `apiCall { ... }`, igual que `AuthRepository`, y el ViewModel sigue el modelo de `AuthViewModel`.
