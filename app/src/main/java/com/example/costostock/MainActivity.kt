package com.example.costostock

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.costostock.ui.theme.CostoStockTheme
import com.example.costostock.view.CartScreen
import com.example.costostock.view.HomeScreen
import com.example.costostock.view.LoginScreen
import com.example.costostock.view.ProductDetailScreen
import com.example.costostock.view.ProductEditScreen
import com.example.costostock.view.ProductsScreen
import com.example.costostock.view.ProfileScreen
import com.example.costostock.view.RegisterScreen
import com.example.costostock.view.VoucherScreen
import com.example.costostock.view.VouchersListScreen
import com.example.costostock.viewmodel.AuthViewModel
import java.util.UUID

const val HIDE_EXPIRED_OFFERS = false

data class ProductOffer(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val storeName: String,
    val address: String,
    val distanceKm: Double,
    val originalPrice: Int,
    val offerPrice: Int,
    val stock: Int,
    val offerEndsAtMillis: Long,
    val co2SavedKg: Double,
    val imageUri: String = "",
    val pickupHours: String = "Consultar horario con el local"
) {

    val hasOffer: Boolean get() = offerPrice < originalPrice

    fun isOfferActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        hasOffer && nowMillis < offerEndsAtMillis
    fun priceAt(nowMillis: Long = System.currentTimeMillis()): Int =
        if (isOfferActive(nowMillis)) offerPrice else originalPrice

    val currentPrice: Int get() = priceAt()

    fun isVisibleToBuyer(nowMillis: Long = System.currentTimeMillis()): Boolean =
        stock > 0 && (!HIDE_EXPIRED_OFFERS || !hasOffer || nowMillis < offerEndsAtMillis)
}

data class CartItem(
    val product: ProductOffer,
    var quantity: Int
)
data class VoucherItem(
    val title: String,
    val storeName: String,
    val address: String,
    val pickupHours: String,
    val quantity: Int,
    val unitPrice: Int
)

data class PurchaseVoucher(
    val voucherCode: String,
    val transactionNumber: String,
    val accountId: String,
    val items: List<VoucherItem>,
    val purchaseDate: String,
    val totalPaid: Int,
    val buyerName: String,
    val buyerEmail: String,
    val buyerPhone: String,
    val paymentStatus: String = "PAGO SIMULADO"
)

const val MAX_QUESTIONS_PER_PRODUCT = 2

enum class QuestionStatus { PENDIENTE, APROBADA, RECHAZADA }

data class ProductQuestion(
    val id: String,
    val productId: String,
    val askerEmail: String,
    val askerName: String,
    val text: String,
    val createdAtMillis: Long,
    val status: QuestionStatus = QuestionStatus.PENDIENTE,
    val answer: String = "",
    val answeredAtMillis: Long = 0L
) {
    val isAnswered: Boolean get() = answer.isNotBlank()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CostoStockTheme {
                AppNavigation()
            }
        }
    }
}

/**
 * Navegación de la app. La sesión (usuario y TOKEN) la maneja AuthViewModel, que habla
 * con el microservicio auth-service a través de Retrofit (patrón MVVM de la Guía 14).
 * Productos, carrito, vouchers y preguntas siguen guardándose en memoria como antes.
 */
@Composable
fun AppNavigation(
    authViewModel: AuthViewModel = viewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    var currentUserRole by remember { mutableStateOf("CLIENTE") }

    // La sesión viene del ViewModel (antes era una variable local + UserRepository en memoria)
    val currentUser by authViewModel.usuarioActual.collectAsState()
    val solicitudes by authViewModel.solicitudes.collectAsState()
    val sesionExpirada by authViewModel.sesionExpirada.collectAsState()

    val productsList = remember {
        mutableStateListOf(
            ProductOffer(
                id = "CS-001",
                title = "Pack Yogur Batido 12x120g",
                description = "Lote refrigerado en óptimo estado, vencimiento a 5 días.",
                category = "Lácteos",
                storeName = "Supermercado Central Valparaíso",
                address = "Av. Pedro Montt 1820",
                distanceKm = 0.8,
                originalPrice = 4990,
                offerPrice = 1990,
                stock = 8,
                offerEndsAtMillis = System.currentTimeMillis() + 3_600_000L,
                co2SavedKg = 1.45,
                imageUri = "https://images.unsplash.com/photo-1488477181946-6428a0291777?auto=format&fit=crop&w=600&q=80"
            ),
            ProductOffer(
                id = "CS-002",
                title = "Caja Galletas Avena & Miel 400g",
                description = "Excedente de temporada con empaque intacto.",
                category = "Snacks",
                storeName = "EcoMarket Viña del Mar",
                address = "Calle Valparaíso 650",
                distanceKm = 1.6,
                originalPrice = 3290,
                offerPrice = 1290,
                stock = 4,
                offerEndsAtMillis = System.currentTimeMillis() + 1_800_000L,
                co2SavedKg = 0.85,
                imageUri = "https://images.unsplash.com/photo-1558961363-fa8fdf82db35?auto=format&fit=crop&w=600&q=80"
            ),
            ProductOffer(
                id = "CS-003",
                title = "Queso Gauda Laminado 500g",
                description = "Corte laminado al vacío, conservación en frío.",
                category = "Lácteos",
                storeName = "Distribuidora Costa",
                address = "Av. Libertad 340",
                distanceKm = 2.3,
                originalPrice = 5890,
                offerPrice = 2790,
                stock = 12,
                offerEndsAtMillis = System.currentTimeMillis() + 7_200_000L,
                co2SavedKg = 2.30,
                imageUri = "https://media.solotodo.com/media/products/2091794.jpg"
            )
        )
    }

    val cartItems = remember { mutableStateListOf<CartItem>() }
    val vouchers = remember { mutableStateListOf<PurchaseVoucher>() }
    val questions = remember { mutableStateListOf<ProductQuestion>() }

    fun changeStock(productId: String, delta: Int) {
        val index = productsList.indexOfFirst { it.id == productId }
        if (index >= 0) {
            val current = productsList[index]
            productsList[index] = current.copy(stock = (current.stock + delta).coerceAtLeast(0))
        }
    }

    fun stockLeft(productId: String): Int =
        productsList.firstOrNull { it.id == productId }?.stock ?: 0

    fun addToCart(product: ProductOffer) {
        val fresh = productsList.firstOrNull { it.id == product.id } ?: return
        if (fresh.stock <= 0) return

        val existingIndex = cartItems.indexOfFirst { it.product.id == fresh.id }
        if (existingIndex >= 0) {
            val currentItem = cartItems[existingIndex]
            cartItems[existingIndex] = currentItem.copy(quantity = currentItem.quantity + 1)
        } else {
            cartItems.add(CartItem(product = fresh, quantity = 1))
        }
        changeStock(fresh.id, -1)
    }

    fun releaseCart() {
        cartItems.forEach { changeStock(it.product.id, it.quantity) }
        cartItems.clear()
    }

    fun updateQuestion(questionId: String, transform: (ProductQuestion) -> ProductQuestion) {
        val index = questions.indexOfFirst { it.id == questionId }
        if (index >= 0) {
            questions[index] = transform(questions[index])
        }
    }

    fun askQuestion(productId: String, text: String): Boolean {
        val user = currentUser ?: return false
        if (user.role != "CLIENTE") return false
        if (productsList.none { it.id == productId }) return false

        val used = questions.count {
            it.productId == productId &&
                    it.askerEmail.equals(user.correo, ignoreCase = true) &&
                    it.status != QuestionStatus.RECHAZADA
        }
        if (used >= MAX_QUESTIONS_PER_PRODUCT) return false

        questions.add(
            0,
            ProductQuestion(
                id = "Q-${UUID.randomUUID().toString().take(8).uppercase()}",
                productId = productId,
                askerEmail = user.correo,
                askerName = user.nombre.ifBlank { user.correo },
                text = text.trim(),
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    fun reviewQuestion(questionId: String, status: QuestionStatus) {
        if (currentUser?.role != "ADMINISTRADOR") return
        updateQuestion(questionId) { question ->
            if (question.status == QuestionStatus.PENDIENTE) question.copy(status = status) else question
        }
    }

    fun answerQuestion(questionId: String, answer: String) {
        if (currentUser?.role != "VENDEDOR" && currentUser?.role != "ADMINISTRADOR") return
        updateQuestion(questionId) { question ->
            if (question.status == QuestionStatus.APROBADA && !question.isAnswered) {
                question.copy(answer = answer.trim(), answeredAtMillis = System.currentTimeMillis())
            } else {
                question
            }
        }
    }

    fun logout() {
        authViewModel.cerrarSesion() // borra el TOKEN guardado en el teléfono
        releaseCart()
        navController.navigate("login") {
            popUpTo(0)
        }
    }

    fun irAlInicio(rol: String) {
        currentUserRole = rol
        navController.navigate("home/$rol") {
            popUpTo(0)
        }
    }

    // El backend rechazó el TOKEN (vencido o cuenta rechazada): se vuelve al login
    LaunchedEffect(sesionExpirada) {
        if (sesionExpirada) {
            Toast.makeText(context, "Tu sesión expiró. Vuelve a iniciar sesión.", Toast.LENGTH_LONG).show()
            logout()
        }
    }

    fun openProduct(product: ProductOffer) {
        navController.navigate("productDetail/${product.id}") {
            launchSingleTop = true
        }
    }

    /** Guarda un producto editado y actualiza sus datos en el carrito (precio, nombre, etc.). */
    fun updateProduct(updated: ProductOffer) {
        val index = productsList.indexOfFirst { it.id == updated.id }
        if (index >= 0) {
            productsList[index] = updated
        }
        // Bucle por índice: modificar la lista mientras se itera con forEach lanzaría una excepción
        for (i in cartItems.indices) {
            val item = cartItems[i]
            if (item.product.id == updated.id) {
                cartItems[i] = item.copy(product = updated)
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // El detalle y la edición del producto se muestran a pantalla completa (sin la barra inferior)
    val showBottomBar = currentRoute != null &&
            currentRoute != "inicio" &&
            currentRoute != "login" &&
            currentRoute != "register" &&
            !currentRoute.startsWith("productDetail") &&
            !currentRoute.startsWith("editProduct")

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute?.startsWith("home") == true,
                        onClick = {
                            navController.navigate("home/$currentUserRole") {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.LocalOffer, contentDescription = "Inicio") },
                        label = { Text("Inicio") }
                    )
                    NavigationBarItem(
                        selected = currentRoute?.startsWith("products") == true,
                        onClick = {
                            // Ahora navegamos a productos pasando el rol actual
                            navController.navigate("products/$currentUserRole") {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Store, contentDescription = "Productos") },
                        label = { Text("Productos") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "cart",
                        onClick = {
                            navController.navigate("cart") {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (cartItems.isNotEmpty()) {
                                        Badge { Text(cartItems.sumOf { it.quantity }.toString()) }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = "Carrito")
                            }
                        },
                        label = { Text("Carrito") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "inicio",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            // Pantalla de carga: si quedó una sesión guardada, entra directo sin pedir la contraseña
            composable("inicio") {
                LaunchedEffect(Unit) {
                    authViewModel.restaurarSesion()
                        .onSuccess { usuario ->
                            if (usuario != null) {
                                irAlInicio(usuario.role)
                            } else {
                                navController.navigate("login") { popUpTo(0) }
                            }
                        }
                        .onFailure { error ->
                            Toast.makeText(
                                context,
                                error.message ?: "No se pudo restaurar la sesión",
                                Toast.LENGTH_LONG
                            ).show()
                            navController.navigate("login") { popUpTo(0) }
                        }
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            composable("login") {
                LoginScreen(
                    // auth-service: correo + contraseña -> TOKEN
                    onLogin = { correo, password -> authViewModel.login(correo, password) },
                    onLoginSuccess = { user -> irAlInicio(user.role) },
                    onNavigateToRegister = {
                        navController.navigate("register")
                    }
                )
            }

            composable("register") {
                RegisterScreen(
                    // auth-service: crea la cuenta (el vendedor envía también su ficha)
                    onRegister = { nombre, correo, telefono, password, rol, ficha ->
                        authViewModel.registrar(nombre, correo, telefono, password, rol, ficha)
                    },
                    onRegisterSuccess = { user -> irAlInicio(user.role) },
                    onNavigateToLogin = {
                        navController.popBackStack()
                    }
                )
            }

            composable("home/{role}") { backStackEntry ->
                val userRole = backStackEntry.arguments?.getString("role") ?: "CLIENTE"

                LaunchedEffect(userRole) {
                    currentUserRole = userRole
                }

                HomeScreen(
                    products = productsList,
                    role = userRole,
                    user = currentUser,
                    pendingRequests = if (currentUser?.role == "ADMINISTRADOR") {
                        solicitudes.count { it.status == AccountStatus.PENDIENTE }
                    } else {
                        0
                    },
                    pendingQuestions = if (currentUser?.role == "ADMINISTRADOR") {
                        questions.count { it.status == QuestionStatus.PENDIENTE }
                    } else {
                        0
                    },
                    onAddToCart = { product -> addToCart(product) },
                    onOpenProduct = { product -> openProduct(product) },
                    onOpenPendingQuestions = {
                        questions.lastOrNull { it.status == QuestionStatus.PENDIENTE }?.let { pending ->
                            productsList.firstOrNull { it.id == pending.productId }?.let { openProduct(it) }
                        }
                    },
                    onOpenProfile = {
                        navController.navigate("profile") { launchSingleTop = true }
                    },
                    onLogout = { logout() }
                )
            }

            composable("profile") {
                // Al abrir el perfil, el admin recarga las solicitudes desde el backend
                LaunchedEffect(Unit) {
                    if (currentUser?.role == "ADMINISTRADOR") authViewModel.cargarSolicitudes()
                }

                ProfileScreen(
                    user = currentUser,
                    onBack = { navController.popBackStack() },
                    // auth-service: actualiza nombre y teléfono (con el TOKEN)
                    onSave = { nombre, telefono -> authViewModel.actualizarPerfil(nombre, telefono) },
                    onLogout = { logout() },
                    // Solicitudes de cuentas de vendedor, con su ficha (solo se muestran al administrador)
                    approvalRequests = solicitudes,
                    onApproveRequest = { request -> authViewModel.aprobar(request) },
                    onRejectRequest = { request -> authViewModel.rechazar(request) }
                )
            }

            composable("productDetail/{productId}") { backStackEntry ->
                val productId = backStackEntry.arguments?.getString("productId")
                ProductDetailScreen(
                    product = productsList.firstOrNull { it.id == productId },
                    cartCount = cartItems.sumOf { it.quantity },
                    user = currentUser,
                    questions = questions.filter { it.productId == productId },
                    onBack = { navController.popBackStack() },
                    onAddToCart = { product -> addToCart(product) },
                    onOpenCart = {
                        navController.navigate("cart") { launchSingleTop = true }
                    },
                    onAskQuestion = { text -> productId != null && askQuestion(productId, text) },
                    onReviewQuestion = { question, status -> reviewQuestion(question.id, status) },
                    onAnswerQuestion = { question, answer -> answerQuestion(question.id, answer) }
                )
            }

            composable("products/{role}") { backStackEntry ->
                val userRole = backStackEntry.arguments?.getString("role") ?: "CLIENTE"

                ProductsScreen(
                    role = userRole,
                    products = productsList,
                    onAddToCart = { product -> addToCart(product) },
                    onAddProduct = { newProduct -> productsList.add(0, newProduct) },
                    onEditProduct = { product ->
                        navController.navigate("editProduct/${product.id}") {
                            launchSingleTop = true
                        }
                    },
                    onDeleteProduct = { productToDelete ->
                        productsList.remove(productToDelete)
                        cartItems.removeAll { it.product.id == productToDelete.id }
                        questions.removeAll { it.productId == productToDelete.id }
                    },
                    onOpenProduct = { product -> openProduct(product) }
                )
            }

            composable("editProduct/{productId}") { backStackEntry ->
                val productId = backStackEntry.arguments?.getString("productId")
                ProductEditScreen(
                    product = productsList.firstOrNull { it.id == productId },
                    onBack = { navController.popBackStack() },
                    onSave = { updated ->
                        updateProduct(updated)
                        navController.popBackStack()
                    }
                )
            }

            composable("cart") {
                CartScreen(
                    cartItems = cartItems,
                    buyer = currentUser,
                    stockLeft = { productId -> stockLeft(productId) },
                    onIncreaseQuantity = { item -> addToCart(item.product) },
                    onDecreaseQuantity = { item ->
                        val index = cartItems.indexOf(item)
                        if (index >= 0) {
                            if (item.quantity > 1) {
                                cartItems[index] = item.copy(quantity = item.quantity - 1)
                            } else {
                                cartItems.removeAt(index)
                            }
                            changeStock(item.product.id, 1)
                        }
                    },
                    onRemoveItem = { item ->
                        if (cartItems.remove(item)) {
                            changeStock(item.product.id, item.quantity)
                        }
                    },
                    onClearCart = { releaseCart() },
                    onGoToProducts = {
                        navController.navigate("products/$currentUserRole") {
                            launchSingleTop = true
                        }
                    },
                    onVoucherIssued = { voucher ->
                        vouchers.add(0, voucher)
                        cartItems.clear()
                        navController.navigate("voucher/${voucher.voucherCode}") {
                            popUpTo("cart") { inclusive = true }
                        }
                    },
                    onOpenVouchers = { navController.navigate("vouchers") }
                )
            }

            composable("voucher/{code}") { backStackEntry ->
                val code = backStackEntry.arguments?.getString("code")
                VoucherScreen(
                    voucher = vouchers.find { it.voucherCode == code },
                    onClose = { navController.popBackStack() }
                )
            }

            composable("vouchers") {
                val accountId = currentUser?.correo.orEmpty()
                VouchersListScreen(
                    vouchers = vouchers.filter { it.accountId == accountId },
                    onOpen = { voucher ->
                        navController.navigate("voucher/${voucher.voucherCode}")
                    },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
