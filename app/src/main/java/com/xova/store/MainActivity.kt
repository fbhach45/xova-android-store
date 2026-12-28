package com.xova.store

import android.os.Bundle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.ui.layout.ContentScale

private val XovaBlack = Color(0xFF090D0B)
private val XovaPanel = Color(0xFF151D18)
private val XovaGreen = Color(0xFF39D98A)
private val XovaText = Color(0xFFF2F7F3)
private val XovaMuted = Color(0xFF9AA79F)

data class Product(val name: String, val category: String, val price: Int, val emoji: String, val id: String? = null, val imageUrl: String? = null, val description: String = "", val stock: Int = 99, val discountPercent: Int = 0, val collectionTags: List<String> = emptyList(), val imageUrls: List<String> = emptyList()) { val offerPrice: Int get() = if (discountPercent > 0) (price * (100 - discountPercent) + 50) / 100 else price }

private fun wishlistKey(context: android.content.Context): String {
    val userId = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE).getString("user_id", null)
    return "wishlist_" + (userId?.takeIf { it.isNotBlank() } ?: "guest")
}

private fun readWishlist(context: android.content.Context): List<Product> {
    val prefs = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
    val raw = prefs.getString(wishlistKey(context), null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            Product(
                item.optString("name"), item.optString("category"), item.optInt("price"),
                item.optString("emoji", "💎"),
                item.optString("id").takeIf { it.isNotBlank() && it != "null" },
                item.optString("imageUrl").takeIf { it.isNotBlank() && it != "null" },
                item.optString("description"), item.optInt("stock", 99),
                item.optInt("discountPercent"),
                imageUrls = item.optJSONArray("imageUrls")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() } } ?: emptyList()
            )
        }
    }.getOrDefault(emptyList())
}

private fun writeWishlist(context: android.content.Context, products: List<Product>) {
    val array = JSONArray()
    products.forEach { p ->
        array.put(JSONObject().put("name", p.name).put("category", p.category)
            .put("price", p.price).put("emoji", p.emoji).put("id", p.id)
            .put("imageUrl", p.imageUrl).put("description", p.description)
            .put("stock", p.stock).put("discountPercent", p.discountPercent).put("imageUrls", JSONArray(p.imageUrls)))
    }
    context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
        .edit().putString(wishlistKey(context), array.toString()).apply()
}

private val demoProducts = listOf(
    Product("Golden Heart Necklace", "Necklace", 450, "💛"),
    Product("Elegant Pearl Earrings", "Earrings", 320, "🤍"),
    Product("Classic Gold Bracelet", "Bracelet", 390, "✨"),
    Product("Green Stone Ring", "Ring", 280, "💚"),
    Product("Butterfly Pendant", "Necklace", 520, "🦋"),
    Product("Premium Hoop Earrings", "Earrings", 350, "🌟"),
    Product("Charm Bracelet", "Bracelet", 420, "💫"),
    Product("Minimal Gold Ring", "Ring", 250, "💍"),
    Product("Crystal Drop Necklace", "Necklace", 590, "💎"),
    Product("Floral Stud Earrings", "Earrings", 300, "🌸")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { XovaApp() }
    }
}

@Composable
fun XovaApp() {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("All") }
    var cart by remember { mutableStateOf(listOf<Product>()) }
    var wishlist by remember { mutableStateOf(readWishlist(context)) }
    fun toggleWishlist(product: Product) {
        val exists = wishlist.any { existing ->
            if (product.id.isNullOrBlank()) existing == product else existing.id == product.id
        }
        val updated = if (exists) wishlist.filterNot { existing ->
            if (product.id.isNullOrBlank()) existing == product else existing.id == product.id
        } else wishlist + product
        wishlist = updated
        writeWishlist(context, updated)
    }
    var route by remember { mutableStateOf("session_check") }
    var selectedTab by remember { mutableStateOf("Home") }
    var customerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var deliveryZone by remember { mutableStateOf("Inside Dhaka") }
    val deliveryCharge = if (deliveryZone == "Inside Dhaka") 60 else 120
    var message by remember { mutableStateOf("") }
    var storeProducts by remember { mutableStateOf<List<Product>>(emptyList()) }
    var isStoreRefreshing by remember { mutableStateOf(false) }
    var appLogoUrl by remember { mutableStateOf<String?>(null) }
    var homeBannerImageUrl by remember { mutableStateOf<String?>(null) }
    var homeBannerImageUrls by remember { mutableStateOf<List<String>>(emptyList()) }
    var homeBannerTitle by remember { mutableStateOf("Elegance in Every Detail.") }
    var homeBannerSubtitle by remember { mutableStateOf("Discover your signature style with our premium collection.") }
    var homeBannerBadge by remember { mutableStateOf("UP TO 50% OFF") }
    var checkoutBusy by remember { mutableStateOf(false) }
    var checkoutStatus by remember { mutableStateOf("") }
    var adminTapCount by remember { mutableIntStateOf(0) }
    var orderHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var orderHistoryMessage by remember { mutableStateOf("") }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var checkoutAfterLogin by remember { mutableStateOf(false) }
    var productReturnRoute by remember { mutableStateOf("store") }
    var productCategories by remember { mutableStateOf(listOf("Necklace", "Bracelet", "Earrings", "Ring")) }
    var categoryImageUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var selectedCollection by remember { mutableStateOf("Flash Sale") }

    val categories = listOf("All") + productCategories
    val catalogue = storeProducts.ifEmpty { demoProducts }
    val visibleProducts = if (selectedCategory == "All") catalogue
        else catalogue.filter { it.category == selectedCategory }
    fun refreshStoreData(onComplete: (() -> Unit)? = null) {
        isStoreRefreshing = true
        var pendingLoads = 2
        fun finishOneLoad() {
            pendingLoads -= 1
            if (pendingLoads == 0) {
                isStoreRefreshing = false
                onComplete?.invoke()
            }
        }
        XovaApi.loadAppSettings(context) { settings ->
            appLogoUrl = settings.logoUrl
            homeBannerImageUrl = settings.bannerImageUrl
            homeBannerImageUrls = settings.bannerImageUrls
            homeBannerTitle = settings.bannerTitle
            homeBannerSubtitle = settings.bannerSubtitle
            homeBannerBadge = settings.bannerBadge
            productCategories = settings.categories
            categoryImageUrls = settings.categoryImages
            finishOneLoad()
        }
        XovaApi.loadProducts(context) { loaded, _ ->
            if (loaded != null) {
                storeProducts = loaded.map { Product(it.name, it.category, it.price, "💎", it.id, it.imageUrl, it.description, it.stock, it.discountPercent, it.collectionTags, it.imageUrls) }
            }
            finishOneLoad()
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(route, selectedTab, lifecycleOwner) {
        if (route == "store" && selectedTab in setOf("Home", "Categories")) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                refreshStoreData()
                while (true) {
                    kotlinx.coroutines.delay(60_000)
                    refreshStoreData()
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        refreshStoreData()
        XovaAuth.restoreSession(context) { restored ->
            if (restored) {
                val session = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
                customerName = session.getString("customer_name", "").orEmpty()
                phone = session.getString("customer_phone", "").orEmpty()
                wishlist = readWishlist(context)
                route = "store"
                selectedTab = "Home"
            } else {
                route = "welcome"
            }
        }
    }

    BackHandler(enabled = route != "welcome") {
        when (route) {
            "auth_signup" -> route = "welcome"
            "auth_login" -> {
                if (checkoutAfterLogin) {
                    checkoutAfterLogin = false
                    route = "store"
                    selectedTab = "Cart"
                } else route = "welcome"
            }
            "admin_login" -> route = "auth_login"
            "admin" -> {
                refreshStoreData()
                route = "store"
                selectedTab = "Home"
            }
            "product_detail" -> {
                route = productReturnRoute
                selectedTab = "Home"
            }
            "offers" -> { route = "store"; selectedTab = "Home" }
            "collection" -> { route = "store"; selectedTab = "Home" }
            "checkout" -> {
                route = "store"
                selectedTab = "Cart"
            }
            "confirmation" -> {
                message = ""
                route = "store"
                selectedTab = "Home"
            }
            "store" -> {
                if (selectedTab != "Home") selectedTab = "Home"
                else route = "welcome"
            }
            else -> route = "welcome"
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = XovaBlack,
            surface = XovaPanel,
            primary = XovaGreen,
            onPrimary = XovaBlack,
            onBackground = XovaText,
            onSurface = XovaText
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = XovaBlack) {
            Box(Modifier.fillMaxSize()) {
                when (route) {
                "session_check" -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = XovaGreen)
                }
                "welcome" -> WelcomeScreen(
                    logoUrl = appLogoUrl,
                    heroImageUrl = homeBannerImageUrls.firstOrNull() ?: homeBannerImageUrl,
                    onSignUp = { route = "auth_signup" },
                    onLogin = { route = "auth_login" }
                )
                "auth_signup", "auth_login" -> LoginScreen(
                    context = context,
                    initialSignUp = route == "auth_signup",
                    logoUrl = appLogoUrl,
                    heroImageUrl = homeBannerImageUrls.firstOrNull() ?: homeBannerImageUrl,
                    onBack = { route = "welcome" },
                    onAdminLogin = { route = "admin_login" },
                    onAuthSuccess = {
                        val session = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
                        customerName = session.getString("customer_name", "").orEmpty()
                        phone = session.getString("customer_phone", "").orEmpty()
                        wishlist = readWishlist(context)
                        route = if (checkoutAfterLogin) "checkout" else "store"
                        checkoutAfterLogin = false
                        selectedTab = "Home"
                    }
                )
                "admin_login" -> AdminLoginScreen(
                    context = context,
                    onBack = { route = "auth_login" },
                    onAdminSuccess = { route = "admin" }
                )
                "admin" -> AdminScreen(
                    context = context,
                    onBack = { refreshStoreData(); route = "store"; selectedTab = "Home" },
                    onLogout = {
                        context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE).edit().clear().apply()
                        customerName = ""
                        phone = ""
                        route = "welcome"
                    }
                )
                "collection" -> CollectionProductsScreen(title = selectedCollection, products = storeProducts.filter { selectedCollection in it.collectionTags }, onBack = { route = "store"; selectedTab = "Home" }, onDetails = { product -> productReturnRoute = "collection"; selectedProduct = product; route = "product_detail" })
                "offers" -> OfferProductsScreen(
                    products = storeProducts.filter { it.discountPercent > 0 },
                    onBack = { route = "store"; selectedTab = "Home" },
                    onDetails = { product -> productReturnRoute = "offers"; selectedProduct = product; route = "product_detail" }
                )
                "product_detail" -> selectedProduct?.let { product ->
                    ProductDetailScreen(
                        product = product,
                        onBack = { route = productReturnRoute; selectedTab = "Home" },
                        onAddToCart = { quantity -> cart = cart + List(quantity.coerceIn(1, product.stock)) { product }; route = "store"; selectedTab = "Cart" },
                        onBuyNow = { quantity ->
                            cart = List(quantity.coerceIn(1, product.stock)) { product }
                            val token = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
                                .getString("access_token", null)
                            if (token.isNullOrBlank()) {
                                checkoutAfterLogin = true
                                route = "auth_login"
                            } else {
                                route = "checkout"
                            }
                        }
                    )
                } ?: run { route = "store" }
                "checkout" -> CheckoutScreen(
                    name = customerName, onName = { customerName = it },
                    phone = phone, onPhone = { phone = it },
                    address = address, onAddress = { address = it },
                    total = cart.sumOf { it.offerPrice },
                    deliveryZone = deliveryZone, onDeliveryZone = { deliveryZone = it },
                    deliveryCharge = deliveryCharge,
                    submitting = checkoutBusy,
                    status = checkoutStatus,
                    onBack = { route = "store"; selectedTab = "Cart" },
                    onPlaceOrder = {
                        val ids = cart.groupingBy { it.id }.eachCount()
                            .filterKeys { !it.isNullOrBlank() }
                            .mapKeys { it.key!! }
                        if (customerName.isBlank() || phone.isBlank() || address.isBlank()) {
                            checkoutStatus = "নাম, মোবাইল নম্বর ও সম্পূর্ণ ঠিকানা দিন।"
                        } else if (ids.isEmpty()) {
                            checkoutStatus = "এই Cart-এর পণ্যগুলো এখনো Supabase-এ যোগ করা হয়নি। Admin থেকে পণ্য যোগ করে আবার চেষ্টা করুন।"
                        } else if (checkoutBusy) {
                            // Prevent duplicate submissions while the order request is running.
                        } else {
                            checkoutBusy = true
                            checkoutStatus = "অর্ডার জমা হচ্ছে... একটু অপেক্ষা করুন।"
                            XovaApi.placeCodOrder(context, customerName, phone, address, ids, deliveryCharge) { ok, result ->
                                checkoutBusy = false
                                checkoutStatus = result
                                message = result
                                if (ok) {
                                    cart = emptyList()
                                    route = "confirmation"
                                }
                            }
                        }
                    }
                )
                "confirmation" -> ConfirmationScreen(message) {
                    message = ""
                    route = "store"
                    selectedTab = "Home"
                }
                else -> Scaffold(
                    containerColor = XovaBlack,
                    bottomBar = {
                        NavigationBar(containerColor = XovaPanel) {
                            val tabs = listOf(
                                Triple("Home", Icons.Default.Home, "Home"),
                                Triple("Categories", Icons.Default.GridView, "Categories"),
                                Triple("Cart", Icons.Default.ShoppingCart, "Cart"),
                                Triple("Wishlist", Icons.Default.FavoriteBorder, "Wishlist"),
                                Triple("Account", Icons.Default.Person, "Account")
                            )
                            tabs.forEach { (label, icon, tab) ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        if (tab == "Cart" && cart.isNotEmpty()) {
                                            BadgedBox(badge = { Badge { Text(cart.size.toString()) } }) {
                                                Icon(icon, contentDescription = label)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = label)
                                        }
                                    },
                                    label = { Text(label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = XovaGreen,
                                        selectedTextColor = XovaGreen,
                                        indicatorColor = Color(0xFF23352A),
                                        unselectedIconColor = XovaMuted,
                                        unselectedTextColor = XovaMuted
                                    )
                                )
                            }
                        }
                    },
                    floatingActionButton = {
                        if (selectedTab != "Help") {
                            FloatingActionButton(
                                onClick = { selectedTab = "Help" },
                                containerColor = XovaGreen,
                                contentColor = XovaBlack
                            ) {
                                Text("Help", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(Modifier.fillMaxSize().padding(innerPadding)) {
                        when (selectedTab) {
                            "Home" -> ShopScreen(
                                categories = categories,
                                categoryImageUrls = categoryImageUrls,
                                logoUrl = appLogoUrl,
                                bannerImageUrls = homeBannerImageUrls,
                                bannerTitle = homeBannerTitle,
                                bannerSubtitle = homeBannerSubtitle,
                                bannerBadge = homeBannerBadge,
                                selectedCategory = selectedCategory,
                                onCategory = { selectedCategory = it },
                                products = catalogue,
                                cartCount = cart.size,
                                onAdd = { cart = cart + it },
                                onWishlist = { product -> toggleWishlist(product) },
                                onCart = { selectedTab = "Cart" },
                                onLogin = { selectedTab = "Account" },
                                onAdmin = { },
                                onOffers = { route = "offers" },
                                onCollection = { tag -> selectedCollection = tag; route = "collection" },
                                showCollections = true,
                                onDetails = { product -> productReturnRoute = "store"; selectedProduct = product; route = "product_detail" }
                            )
                            "Categories" -> ShopScreen(
                                categories = categories,
                                categoryImageUrls = categoryImageUrls,
                                logoUrl = appLogoUrl,
                                bannerImageUrls = homeBannerImageUrls,
                                bannerTitle = homeBannerTitle,
                                bannerSubtitle = homeBannerSubtitle,
                                bannerBadge = homeBannerBadge,
                                selectedCategory = selectedCategory,
                                onCategory = { selectedCategory = it },
                                products = catalogue,
                                cartCount = cart.size,
                                onAdd = { cart = cart + it },
                                onWishlist = { product -> toggleWishlist(product) },
                                onCart = { selectedTab = "Cart" },
                                onLogin = { selectedTab = "Account" },
                                onAdmin = { },
                                onOffers = { route = "offers" },
                                onCollection = { tag -> selectedCollection = tag; route = "collection" },
                                showCollections = false,
                                onDetails = { product -> productReturnRoute = "store"; selectedProduct = product; route = "product_detail" }
                            )
                            "Cart" -> CartScreen(
                                cart = cart,
                                onBack = { selectedTab = "Home" },
                                onRemove = { product -> cart = cart - product },
                                onCheckout = {
                                    val token = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
                                        .getString("access_token", null)
                                    if (token.isNullOrBlank()) {
                                        checkoutAfterLogin = true
                                        route = "auth_login"
                                    } else {
                                        route = "checkout"
                                    }
                                }
                            )
                            "Wishlist" -> WishlistScreen(
                                products = wishlist,
                                onBack = { selectedTab = "Home" },
                                onRemove = { product -> wishlist = wishlist - product; writeWishlist(context, wishlist) },
                                onAddToCart = { product -> cart = cart + product }
                            )
                            "Help" -> HelpCenterScreen(
                                onBack = { selectedTab = "Home" },
                                onWebsite = {
                                    runCatching {
                                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://xovacollection.com")))
                                    }
                                }
                            )
                            else -> AccountScreen(
                                customerName = customerName,
                                phone = phone,
                                orders = orderHistory,
                                ordersMessage = orderHistoryMessage,
                                onOrders = {
                                    orderHistoryMessage = "Loading your orders..."
                                    XovaApi.loadMyOrders(context) { rows, error ->
                                        orderHistory = rows.orEmpty()
                                        orderHistoryMessage = error ?: if (rows.isNullOrEmpty()) "You have not placed any orders yet." else ""
                                    }
                                },
                                onSaveName = { newName, done ->
                                    XovaApi.updateMyProfile(context, newName) { ok, result ->
                                        if (ok) {
                                            customerName = newName.trim()
                                            context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
                                                .edit().putString("customer_name", newName.trim()).apply()
                                        }
                                        done(ok, result)
                                    }
                                },
                                onLogout = {
                                    context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE).edit().clear().apply()
                                    customerName = ""
                                    phone = ""
                                    route = "welcome"
                                    selectedTab = "Home"
                                }
                            )
                        }
                    }
                }
                }
                AutoUpdateChecker()
            }
        }
    }
}

@Composable
fun WelcomeScreen(logoUrl: String?, heroImageUrl: String?, onSignUp: () -> Unit, onLogin: () -> Unit) {
    val hero = heroImageUrl?.takeIf { it.isNotBlank() } ?: "https://images.unsplash.com/photo-1535632066927-ab7c9ab60908?w=1600"
    BoxWithConstraints(Modifier.fillMaxSize().background(XovaBlack)) {
        val wide = maxWidth >= 700.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1.08f).fillMaxHeight()) {
                    AsyncImage(model = hero, contentDescription = "XOVA jewellery model", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color.Transparent, Color(0xCC090D0B)))))
                    Column(Modifier.align(Alignment.TopStart).padding(28.dp)) {
                        Text("XOVA", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                        Text("FINE JEWELLERY", color = XovaGreen, fontSize = 11.sp, letterSpacing = 4.sp)
                    }
                    Text("ELEGANCE THAT\nSPEAKS FOR YOU.", Modifier.align(Alignment.BottomStart).padding(30.dp), color = Color.White, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Black)
                }
                Column(Modifier.weight(0.92f).fillMaxHeight().background(XovaBlack).padding(36.dp), verticalArrangement = Arrangement.Center) {
                    Text("XOVA", color = XovaGreen, fontSize = 15.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                    Text("JEWELLERY", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Spacer(Modifier.height(22.dp))
                    Text("THE ART OF TIMELESS ELEGANCE", color = Color.White, fontSize = 27.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text("Discover jewellery that makes every moment unforgettable.", color = XovaMuted, fontSize = 15.sp)
                    Spacer(Modifier.height(34.dp))
                    Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = XovaPanel, contentColor = XovaGreen), shape = RoundedCornerShape(12.dp)) { Text("LOGIN", fontWeight = FontWeight.Black) }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onSignUp, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = XovaGreen, contentColor = XovaBlack), shape = RoundedCornerShape(12.dp)) { Text("CREATE ACCOUNT", fontWeight = FontWeight.Black) }
                    Spacer(Modifier.height(28.dp))
                    Text("PREMIUM COLLECTION  •  XOVA", color = XovaGreen, fontSize = 10.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.height(24.dp))
                    Text("Developed by ASIF ARIYAN", color = XovaMuted, fontSize = 11.sp)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1.05f)) {
                    AsyncImage(model = hero, contentDescription = "XOVA jewellery model", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x44000000), Color.Transparent, Color(0xCC090D0B)))))
                    Column(Modifier.align(Alignment.TopStart).padding(20.dp)) {
                        Text("XOVA", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                        Text("FINE JEWELLERY", color = XovaGreen, fontSize = 10.sp, letterSpacing = 3.sp)
                    }
                    Text("ELEGANCE THAT SPEAKS FOR YOU.", Modifier.align(Alignment.BottomStart).padding(20.dp), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                }
                Column(Modifier.fillMaxWidth().weight(0.95f).background(XovaBlack).padding(22.dp), verticalArrangement = Arrangement.Center) {
                    Text("THE ART OF TIMELESS ELEGANCE", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Discover jewellery that makes every moment unforgettable.", color = XovaMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = XovaPanel, contentColor = XovaGreen)) { Text("LOGIN") }
                    Spacer(Modifier.height(9.dp))
                    Button(onClick = onSignUp, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = XovaGreen, contentColor = XovaBlack)) { Text("CREATE ACCOUNT") }
                    Spacer(Modifier.height(10.dp))
                    Text("Developed by ASIF ARIYAN", color = XovaMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }
    }
}

@Composable
fun LoginScreen(
    context: android.content.Context, initialSignUp: Boolean, logoUrl: String?, heroImageUrl: String?,
    onBack: () -> Unit, onAdminLogin: () -> Unit, onAuthSuccess: () -> Unit
) {
    var isSignUp by remember { mutableStateOf(initialSignUp) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val hero = heroImageUrl?.takeIf { it.isNotBlank() } ?: "https://images.unsplash.com/photo-1535632066927-ab7c9ab60908?w=1600"
    BoxWithConstraints(Modifier.fillMaxSize().background(XovaBlack)) {
        val wide = maxWidth >= 700.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(0.9f).fillMaxHeight()) {
                    AsyncImage(model = hero, contentDescription = "XOVA jewellery model", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color.Transparent, Color(0xCC090D0B)))))
                    Column(Modifier.align(Alignment.TopStart).padding(28.dp)) {
                        Text("XOVA", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                        Text("FINE JEWELLERY", color = XovaGreen, fontSize = 11.sp, letterSpacing = 4.sp)
                    }
                    Text("TIMELESS BEAUTY.\nYOUR STYLE.", Modifier.align(Alignment.BottomStart).padding(28.dp), color = Color.White, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Black)
                }
                Column(Modifier.weight(1.1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 34.dp, vertical = 22.dp), verticalArrangement = Arrangement.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = XovaGreen) }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { isSignUp = false; status = "" }) { Text("LOGIN", color = if (!isSignUp) XovaGreen else Color.White) }
                        TextButton(onClick = { isSignUp = true; status = "" }) { Text("CREATE ACCOUNT", color = if (isSignUp) XovaGreen else Color.White) }
                    }
                    if (!logoUrl.isNullOrBlank()) AsyncImage(model = logoUrl, contentDescription = "XOVA Logo", modifier = Modifier.size(48.dp), contentScale = ContentScale.Fit)
                    Text(if (isSignUp) "CREATE YOUR ACCOUNT" else "WELCOME BACK", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("Sign in to discover your signature jewellery.", color = XovaMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(18.dp))
                    XovaAuthFields(context, isSignUp, fullName, { fullName = it }, phone, { phone = it }, password, { password = it }, confirmPassword, { confirmPassword = it }, status, { status = it }, busy, { busy = it }, onAdminLogin, onAuthSuccess)
                    Spacer(Modifier.height(18.dp))
                    Text("Developed by ASIF ARIYAN", color = XovaMuted, fontSize = 11.sp)
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(225.dp)) {
                    AsyncImage(model = hero, contentDescription = "XOVA jewellery model", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x33000000), Color.Transparent, Color(0xCC090D0B)))))
                    Column(Modifier.align(Alignment.TopStart).padding(18.dp)) {
                        Text("XOVA", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                        Text("FINE JEWELLERY", color = XovaGreen, fontSize = 9.sp, letterSpacing = 3.sp)
                    }
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopEnd)) { Icon(Icons.Default.Close, contentDescription = "Back", tint = Color.White) }
                    Text("YOUR STYLE. YOUR STATEMENT.", Modifier.align(Alignment.BottomStart).padding(18.dp), color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isSignUp) "CREATE ACCOUNT" else "LOGIN", color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                        TextButton(onClick = { isSignUp = false; status = "" }) { Text("LOGIN", color = if (!isSignUp) XovaGreen else Color.White) }
                        TextButton(onClick = { isSignUp = true; status = "" }) { Text("SIGN UP", color = if (isSignUp) XovaGreen else Color.White) }
                    }
                    XovaAuthFields(context, isSignUp, fullName, { fullName = it }, phone, { phone = it }, password, { password = it }, confirmPassword, { confirmPassword = it }, status, { status = it }, busy, { busy = it }, onAdminLogin, onAuthSuccess)
                    Text("Developed by ASIF ARIYAN", color = XovaMuted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }
    }
}

@Composable
private fun XovaAuthFields(
    context: android.content.Context, isSignUp: Boolean,
    fullName: String, onFullName: (String) -> Unit,
    phone: String, onPhone: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    confirmPassword: String, onConfirmPassword: (String) -> Unit,
    status: String, onStatus: (String) -> Unit,
    busy: Boolean, onBusy: (Boolean) -> Unit,
    onAdminLogin: () -> Unit, onAuthSuccess: () -> Unit
) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF111A14))) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Text(if (isSignUp) "CREATE YOUR XOVA ACCOUNT" else "WELCOME BACK TO XOVA", color = XovaGreen, fontSize = 18.sp, fontWeight = FontWeight.Black)
            if (isSignUp) OutlinedTextField(fullName, onFullName, label = { Text("Customer Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(phone, onPhone, label = { Text("Mobile Number (01XXXXXXXXX)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
            OutlinedTextField(password, onPassword, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), singleLine = true)
            if (isSignUp) OutlinedTextField(confirmPassword, onConfirmPassword, label = { Text("Confirm Password") }, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), singleLine = true)
            Button(onClick = {
                if (phone.isBlank() || password.length < 6 || (isSignUp && (fullName.isBlank() || password != confirmPassword))) {
                    onStatus(when { isSignUp && fullName.isBlank() -> "Please enter your name."; phone.isBlank() -> "Please enter your mobile number."; password.length < 6 -> "Password must be at least 6 characters."; else -> "Passwords do not match." })
                } else {
                    onBusy(true); onStatus("Connecting securely to XOVA...")
                    if (isSignUp) XovaAuth.signUp(context, fullName.trim(), phone, password) { ok, result ->
                        onBusy(false)
                        onStatus(result)
                        if (ok) {
                            val savedSession = context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE)
                            val accessToken = savedSession.getString("access_token", null)
                            if (!accessToken.isNullOrBlank()) {
                                // Supabase returned an authenticated session: enter the app immediately.
                                onAuthSuccess()
                            } else {
                                // Do not pretend the customer is signed in when email confirmation is required.
                                onStatus("Account created, but automatic login needs Supabase email confirmation to be disabled. Please contact XOVA support.")
                            }
                        }
                    } else XovaAuth.signIn(context, phone, password) { ok, result ->
                        onBusy(false); onStatus(result); if (ok) onAuthSuccess()
                    }
                }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = XovaGreen, contentColor = XovaBlack), shape = RoundedCornerShape(12.dp)) {
                Text(when { busy -> "PLEASE WAIT..."; isSignUp -> "CREATE XOVA ACCOUNT"; else -> "LOGIN TO XOVA" }, fontWeight = FontWeight.Black)
            }
            if (status.isNotBlank()) Text(status, color = if (status.contains("successful", true)) XovaGreen else XovaMuted, fontSize = 12.sp)
            OutlinedButton(onClick = onAdminLogin, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = XovaGreen)) { Text("ADMIN LOGIN", fontWeight = FontWeight.Bold) }
            Text("Mobile number and password login. No SMS or OTP needed.", color = XovaMuted, fontSize = 11.sp)
        }
    }
}
@Composable
fun WishlistScreen(
    products: List<Product>,
    onBack: () -> Unit,
    onRemove: (Product) -> Unit,
    onAddToCart: (Product) -> Unit
) {
    Column(Modifier.fillMaxSize().background(XovaBlack).padding(horizontal = 18.dp)) {
        TopBar("My Wishlist", onBack)
        if (products.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = XovaGreen, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Your wishlist is empty.", color = XovaMuted)
                    Text("Tap the heart on a product to save it here.", color = XovaMuted, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(products, key = { it.id ?: "${it.name}-${it.category}-${it.price}" }) { product ->
                    Card(colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!product.imageUrl.isNullOrBlank()) {
                                AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.size(58.dp), contentScale = ContentScale.Crop)
                            } else {
                                Text(product.emoji, fontSize = 28.sp)
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(product.name, color = XovaText, fontWeight = FontWeight.Bold)
                                Text("৳${product.offerPrice}", color = XovaGreen)
                            }
                            TextButton(onClick = { onAddToCart(product) }, enabled = !product.id.isNullOrBlank()) { Text("Add to Cart") }
                            IconButton(onClick = { onRemove(product) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFFF7777))
                            }
                        }
                    }
                }
            }
        }
        Text("Developed by ASIF ARIYAN", color = XovaMuted, modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp), fontSize = 11.sp)
    }
}

@Composable
fun AccountScreen(
    customerName: String,
    phone: String,
    orders: List<String>,
    ordersMessage: String,
    onOrders: () -> Unit,
    onSaveName: (String, (Boolean, String) -> Unit) -> Unit,
    onLogout: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var editedName by remember(customerName) { mutableStateOf(customerName) }
    var savingProfile by remember { mutableStateOf(false) }
    var profileMessage by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("My Account", color = XovaText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(if (customerName.isBlank()) "Welcome to XOVA" else customerName, color = XovaGreen, fontSize = 20.sp)
        if (phone.isNotBlank()) Text(phone, color = XovaMuted)
        OutlinedButton(
            onClick = {
                editedName = customerName
                profileMessage = ""
                showEditDialog = true
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Edit Profile") }
        if (profileMessage.isNotBlank()) Text(profileMessage, color = XovaGreen)
        OutlinedButton(onClick = onOrders, modifier = Modifier.fillMaxWidth()) { Text("Refresh My Orders") }
        if (ordersMessage.isNotBlank()) Text(ordersMessage, color = XovaMuted)
        orders.forEach { order ->
            Card(colors = CardDefaults.cardColors(containerColor = XovaPanel), modifier = Modifier.fillMaxWidth()) {
                Text(order, color = XovaText, modifier = Modifier.padding(14.dp))
            }
        }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Logout") }
        Spacer(Modifier.weight(1f))
        Text("Developed by ASIF ARIYAN", color = XovaMuted, modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { if (!savingProfile) showEditDialog = false },
            title = { Text("Edit Profile", color = XovaText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        label = { Text("Customer Name") },
                        singleLine = true,
                        enabled = !savingProfile
                    )
                    Text("Mobile number cannot be changed here because it is used for login.", color = XovaMuted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !savingProfile && editedName.isNotBlank(),
                    onClick = {
                        savingProfile = true
                        onSaveName(editedName.trim()) { ok, result ->
                            savingProfile = false
                            profileMessage = result
                            if (ok) showEditDialog = false
                        }
                    }
                ) { Text(if (savingProfile) "Saving..." else "Save Changes", color = XovaGreen) }
            },
            dismissButton = {
                TextButton(
                    enabled = !savingProfile,
                    onClick = { showEditDialog = false }
                ) { Text("Cancel", color = XovaMuted) }
            },
            containerColor = XovaPanel
        )
    }
}

@Composable
fun ShopScreen(
    categories: List<String>,
    categoryImageUrls: Map<String, String>,
    logoUrl: String?,
    bannerImageUrls: List<String>,
    bannerTitle: String,
    bannerSubtitle: String,
    bannerBadge: String,
    selectedCategory: String, onCategory: (String) -> Unit,
    products: List<Product>, cartCount: Int, onAdd: (Product) -> Unit,
    onWishlist: (Product) -> Unit,
    onCart: () -> Unit, onLogin: () -> Unit, onAdmin: () -> Unit, onOffers: () -> Unit,
    onCollection: (String) -> Unit, showCollections: Boolean = true,
    onDetails: (Product) -> Unit
) {
    var searchText by remember { mutableStateOf("") }
    var suggestionSelected by remember { mutableStateOf(false) }
    val productListState = rememberLazyListState()
    var pendingProductScroll by remember { mutableStateOf<String?>(null) }
    var categoryScrollRequested by remember { mutableStateOf(false) }
    val bannerSlides = bannerImageUrls.filter { it.isNotBlank() }.ifEmpty { listOf("https://images.unsplash.com/photo-1617038220319-276d3cfab638?w=1200") }
    var activeBannerIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(bannerSlides) {
        activeBannerIndex = 0
        while (bannerSlides.size > 1) {
            kotlinx.coroutines.delay(4500)
            activeBannerIndex = (activeBannerIndex + 1) % bannerSlides.size
        }
    }
    val filteredProducts = remember(products, searchText, selectedCategory) {
        val query = searchText.trim().lowercase().replace(Regex("\\s+"), " ")
        val searchWords = query.split(" ").filter { it.isNotBlank() }
        products.filter { product ->
            val searchableText = listOf(
                product.name,
                product.id.orEmpty(),
                product.category,
                product.description,
                product.price.toString(),
                if (product.discountPercent > 0) "${product.discountPercent}% off offer discount" else ""
            ).joinToString(" ").lowercase().replace(Regex("\\s+"), " ")
            searchWords.all { word -> searchableText.contains(word) } &&
                (selectedCategory == "All" || product.category.equals(selectedCategory, ignoreCase = true))
        }
    }
    val searchSuggestions = remember(products, searchText) {
        val query = searchText.trim().lowercase()
        if (query.isBlank()) emptyList()
        else products.filter { product ->
            product.name.contains(query, ignoreCase = true) ||
                (product.id?.contains(query, ignoreCase = true) == true) ||
                product.category.contains(query, ignoreCase = true) ||
                product.description.contains(query, ignoreCase = true)
        }.distinctBy { it.name }.sortedBy {
            if (it.id?.startsWith(query, ignoreCase = true) == true || it.name.startsWith(query, ignoreCase = true)) 0 else 1
        }.take(5)
    }
    LaunchedEffect(pendingProductScroll, filteredProducts, selectedCategory) {
        val target = pendingProductScroll
        if (!target.isNullOrBlank() && selectedCategory == "All") {
            repeat(5) {
                kotlinx.coroutines.delay(100)
                val index = filteredProducts.indexOfFirst { it.id == target || it.name == target }
                if (index >= 0) {
                    productListState.animateScrollToItem(index + 1)
                    pendingProductScroll = null
                    return@LaunchedEffect
                }
            }
            pendingProductScroll = null
        }
    }
    LaunchedEffect(categoryScrollRequested, selectedCategory) {
        if (categoryScrollRequested) {
            kotlinx.coroutines.delay(80)
            productListState.animateScrollToItem(1)
            categoryScrollRequested = false
        }
    }
    LazyColumn(
        state = productListState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (!logoUrl.isNullOrBlank()) {
                    AsyncImage(model = logoUrl, contentDescription = "XOVA Logo", modifier = Modifier.size(48.dp), contentScale = ContentScale.Fit)
                    Spacer(Modifier.width(10.dp))
                }
                Column {
                    Text("XOVA", color = XovaGreen, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("PREMIUM JEWELLERY", color = XovaMuted, fontSize = 10.sp, letterSpacing = 2.sp)
                }
            }
            IconButton(onClick = onCart) {
                BadgedBox(badge = { if (cartCount > 0) Badge { Text(cartCount.toString()) } }) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = "Cart", tint = XovaGreen)
                }
            }
        }
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it; suggestionSelected = false },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search jewellery, necklace, ring...") },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = XovaGreen,
                unfocusedBorderColor = Color(0xFF34463A),
                focusedTextColor = XovaText,
                unfocusedTextColor = XovaText,
                cursorColor = XovaGreen
            ),
            trailingIcon = {
                if (searchText.isNotEmpty()) {
                    IconButton(onClick = { searchText = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = XovaGreen)
                    }
                }
            }
        )
        if (!suggestionSelected && searchSuggestions.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                colors = CardDefaults.cardColors(containerColor = XovaPanel),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    searchSuggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    val target = suggestion.id?.takeIf { it.isNotBlank() } ?: suggestion.name
                                    searchText = target
                                    suggestionSelected = true
                                    onCategory("All")
                                    pendingProductScroll = suggestion.id ?: suggestion.name
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = XovaMuted, modifier = Modifier.size(16.dp))
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(suggestion.name, color = XovaText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("${suggestion.category} · ৳${suggestion.offerPrice}", color = XovaMuted, fontSize = 11.sp)
                            }
                            Text("↗", color = XovaGreen, fontSize = 18.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onOffers() },
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF173322))
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Crossfade(
                    targetState = bannerSlides[activeBannerIndex.coerceIn(bannerSlides.indices)],
                    animationSpec = tween(durationMillis = 850),
                    label = "XOVA banner slider"
                ) { imageUrl ->
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "XOVA Home Banner",
                        modifier = Modifier.fillMaxWidth().height(132.dp),
                        contentScale = ContentScale.Crop
                    )
                }
                if (bannerSlides.size > 1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        bannerSlides.indices.forEach { index ->
                            Surface(
                                modifier = Modifier.padding(horizontal = 3.dp).size(if (index == activeBannerIndex) 18.dp else 7.dp, 7.dp),
                                color = if (index == activeBannerIndex) XovaGreen else XovaMuted.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(50)
                            ) {}
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("XOVA EXCLUSIVE", color = XovaGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(7.dp))
                Text(bannerTitle, color = XovaText, fontSize = 27.sp, lineHeight = 31.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(6.dp))
                Text(bannerSubtitle, color = Color(0xFFC5D8CB), fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = XovaGreen, shape = RoundedCornerShape(50)) {
                        Text(bannerBadge, color = XovaBlack, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.weight(1f))
                    Text("NEW COLLECTION  →", color = XovaGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF10251A),
            shape = RoundedCornerShape(10.dp)
        ) {
            Text(
                text = "WELCOME TO XOVA COLLECTION  ✦  EVERY FRIDAY OFFER 50% OFF  ✦  WELCOME TO XOVA COLLECTION  ✦  EVERY FRIDAY OFFER 50% OFF  ✦",
                modifier = Modifier.fillMaxWidth().basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = 48.dp
                ).padding(vertical = 11.dp, horizontal = 10.dp),
                color = XovaGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Shop by Category", color = XovaText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("EXPLORE", color = XovaGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(9.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            categories.filter { it != "All" }.forEach { category ->
                Card(
                    modifier = Modifier.width(112.dp).clickable { searchText = ""; suggestionSelected = false; onCategory(category); categoryScrollRequested = true },
                    colors = CardDefaults.cardColors(containerColor = if (selectedCategory == category) Color(0xFF183324) else XovaPanel),
                    border = if (selectedCategory == category) androidx.compose.foundation.BorderStroke(1.dp, XovaGreen) else null,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val photo = categoryImageUrls.entries.firstOrNull { it.key.equals(category, ignoreCase = true) }?.value
                        if (!photo.isNullOrBlank()) AsyncImage(model = photo, contentDescription = category, modifier = Modifier.fillMaxWidth().height(76.dp), contentScale = ContentScale.Crop)
                        else Box(Modifier.fillMaxWidth().height(76.dp).background(Color(0xFF22362A)), contentAlignment = Alignment.Center) { Text("✧", color = XovaGreen, fontSize = 28.sp) }
                        Text(category, color = if (selectedCategory == category) XovaGreen else XovaText, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (showCollections) {
            val collectionLabels = listOf("Flash Sale" to "Flash Sale", "Premium Collection" to "Premium Collection", "Hot Sale" to "Hot Sale", "New Arrivals" to "New Arrivals", "Best Sellers" to "Best Sellers", "Combo Offer" to "Exclusive Combo")
            collectionLabels.forEach { (label, tag) ->
                val taggedProducts = products.filter { tag in it.collectionTags }
                if (taggedProducts.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth().clickable { onCollection(tag) }, verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = XovaGreen, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f)); Text("VIEW ALL  →", color = XovaMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        taggedProducts.take(10).forEach { product ->
                            Card(modifier = Modifier.width(142.dp).clickable { onDetails(product) }, colors = CardDefaults.cardColors(containerColor = XovaPanel), shape = RoundedCornerShape(14.dp)) {
                                Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (!product.imageUrl.isNullOrBlank()) AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxWidth().height(105.dp), contentScale = ContentScale.Crop)
                                    else Box(Modifier.fillMaxWidth().height(105.dp).background(Color(0xFF22362A), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) { Text(product.emoji, fontSize = 35.sp) }
                                    Text(product.name, color = XovaText, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                    Text("৳${product.offerPrice}", color = XovaGreen, fontSize = 14.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Trending Products", color = XovaText, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${filteredProducts.size} ITEMS", color = XovaMuted, fontSize = 10.sp)
        }
        }
        if (filteredProducts.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 34.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("⌕", color = XovaGreen, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (searchText.isNotBlank()) "No products found for \"${searchText.trim()}\"" else "No products in this category yet",
                        color = XovaText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Try another product name or category.", color = XovaMuted, fontSize = 12.sp)
                    if (searchText.isNotBlank() || selectedCategory != "All") {
                        TextButton(onClick = { searchText = ""; onCategory("All") }) {
                            Text("Clear Search & Category", color = XovaGreen)
                        }
                    }
                }
            }
        }
        items(
            items = filteredProducts,
            key = { product -> product.id ?: product.name }
        ) { product ->
            Card(
                colors = CardDefaults.cardColors(containerColor = XovaPanel),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(82.dp).background(Color(0xFF22362A), RoundedCornerShape(16.dp)).clickable { onDetails(product) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (!product.imageUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = product.imageUrl,
                                contentDescription = product.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(product.emoji, fontSize = 39.sp)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).clickable { onDetails(product) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(product.category.uppercase(), color = XovaGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(product.name, color = XovaText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (product.discountPercent > 0) {
                            Text("৳${product.price}", color = XovaMuted, fontSize = 11.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                            Text("৳${product.offerPrice}  ·  ${product.discountPercent}% OFF", color = XovaGreen, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        } else Text("৳${product.price}", color = XovaGreen, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Text(if (product.stock > 0) "Stock: ${product.stock} · COD available" else "Out of stock", color = if (product.stock > 0) XovaMuted else Color(0xFFFF7777), fontSize = 10.sp)
                        TextButton(onClick = { onDetails(product) }) { Text("View details", color = XovaGreen, fontSize = 11.sp) }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { onWishlist(product) }) {
                            Icon(Icons.Default.FavoriteBorder, contentDescription = "Add to wishlist", tint = XovaGreen)
                        }
                        FilledTonalIconButton(
                            enabled = product.stock > 0 && !product.id.isNullOrBlank(),
                            onClick = { onAdd(product) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = XovaGreen,
                                contentColor = XovaBlack
                            )
                        ) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = "Add to cart")
                        }
                    }
                }
            }
        }
        item {
            Text(
                "Developed by ASIF ARIYAN",
                color = XovaMuted,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 11.sp
            )
        }
    }
}


@Composable
fun HelpCenterScreen(onBack: () -> Unit, onWebsite: () -> Unit) {
    var expandedQuestion by remember { mutableIntStateOf(0) }
    val faqs = listOf(
        "কীভাবে অর্ডার করব?" to "পছন্দের পণ্য খুলে Add to Cart অথবা Buy Now চাপুন। এরপর নাম, মোবাইল নম্বর ও ঠিকানা দিয়ে Cash on Delivery অর্ডার নিশ্চিত করুন।",
        "আমার অর্ডার কোথায় দেখব?" to "Account থেকে My Orders / Order History খুলে আপনার অর্ডারের অবস্থা দেখতে পারবেন।",
        "ডেলিভারি চার্জ কত?" to "ঢাকার ভিতরে ৬০ টাকা এবং ঢাকার বাইরে ১২০ টাকা ডেলিভারি চার্জ প্রযোজ্য।",
        "পণ্য সম্পর্কে জানতে চাইলে কী করব?" to "পণ্যের Details খুলে তথ্য দেখুন। আরও সহায়তার জন্য XOVA ওয়েবসাইটের Support অংশে যোগাযোগ করুন।",
        "অ্যাপ আপডেট কীভাবে পাব?" to "নতুন ভার্সন প্রকাশ হলে অ্যাপের ভেতরে Update নোটিশ দেখাবে। Update চাপলে APK ডাউনলোড হবে; Android-এর Install অনুমতি ও নিশ্চিতকরণ দিতে হবে।"
    )
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TopBar("HELP CENTER", onBack)
        Spacer(Modifier.height(8.dp))
        Text("কীভাবে আপনাকে সাহায্য করতে পারি?", color = XovaText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text("XOVA Customer Support", color = XovaMuted, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        Text("সাধারণ প্রশ্ন ও উত্তর", color = XovaGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(faqs.size) { index ->
                val (question, answer) = faqs[index]
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        expandedQuestion = if (expandedQuestion == index) -1 else index
                    },
                    colors = CardDefaults.cardColors(containerColor = XovaPanel),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(question, color = XovaText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(if (expandedQuestion == index) "−" else "+", color = XovaGreen, fontSize = 20.sp)
                        }
                        if (expandedQuestion == index) {
                            Spacer(Modifier.height(8.dp))
                            Text(answer, color = XovaMuted, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        Button(onClick = onWebsite, modifier = Modifier.fillMaxWidth()) {
            Text("VISIT XOVA WEBSITE FOR SUPPORT")
        }
        Text("Developed by ASIF ARIYAN", color = XovaMuted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp))
    }
}

@Composable
fun OfferProductsScreen(products: List<Product>, onBack: () -> Unit, onDetails: (Product) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        TopBar("UP TO 50% OFF", onBack)
        Text("EXCLUSIVE XOVA OFFERS", color = XovaGreen, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Text("Discounted products selected by XOVA", color = XovaMuted, fontSize = 12.sp)
        if (products.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("এখন কোনো Offer Product নেই। নতুন অফার শিগগিরই আসবে।", color = XovaMuted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(products, key = { it.id ?: it.name }) { product ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onDetails(product) },
                        colors = CardDefaults.cardColors(containerColor = XovaPanel),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!product.imageUrl.isNullOrBlank()) AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.size(88.dp), contentScale = ContentScale.Crop)
                            else Box(Modifier.size(88.dp).background(Color(0xFF22362A), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text(product.emoji, fontSize = 34.sp) }
                            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${product.discountPercent}% OFF", color = XovaGreen, fontWeight = FontWeight.Black)
                                Text(product.name, color = XovaText, fontWeight = FontWeight.Bold)
                                Text("৳${product.price}", color = XovaMuted, fontSize = 12.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                                Text("৳${product.offerPrice}", color = XovaGreen, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                Text("Tap to view details", color = XovaMuted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        Text("Developed by ASIF ARIYAN", color = XovaMuted, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 11.sp)
    }
}

@Composable
fun ProductDetailScreen(
    product: Product,
    onBack: () -> Unit,
    onAddToCart: (Int) -> Unit,
    onBuyNow: (Int) -> Unit
) {
    var quantity by remember(product.id) { mutableIntStateOf(1) }
    var selectedImage by remember(product.id) { mutableIntStateOf(0) }
    val gallery = (product.imageUrls.ifEmpty { listOfNotNull(product.imageUrl) }).distinct().take(3)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TopBar("Product Details", onBack)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = XovaPanel)
        ) {
            if (gallery.isNotEmpty()) {
                AsyncImage(model = gallery.getOrNull(selectedImage) ?: gallery.first(), contentDescription = product.name, modifier = Modifier.fillMaxWidth().height(280.dp), contentScale = ContentScale.Crop)
                if (gallery.size > 1) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        gallery.forEachIndexed { index, url ->
                            Card(modifier = Modifier.size(66.dp).clickable { selectedImage = index }, border = if (selectedImage == index) androidx.compose.foundation.BorderStroke(2.dp, XovaGreen) else null, colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                                AsyncImage(model = url, contentDescription = "Product image " + (index + 1), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                        }
                    }
                }
            } else {
                Box(
                    Modifier.fillMaxWidth().height(220.dp).background(Color(0xFF22362A)),
                    contentAlignment = Alignment.Center
                ) { Text(product.emoji, fontSize = 76.sp) }
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(product.category.uppercase(), color = XovaGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text(product.name, color = XovaText, fontSize = 24.sp, fontWeight = FontWeight.Black)
                if (product.discountPercent > 0) {
                    Text("৳${product.price}", color = XovaMuted, fontSize = 16.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                    Text("৳${product.offerPrice}  ·  ${product.discountPercent}% OFF", color = XovaGreen, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                } else Text("৳${product.price}", color = XovaGreen, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(if (product.id.isNullOrBlank()) "Demo preview — Admin থেকে real product যোগ করতে হবে" else if (product.stock > 0) "In stock: ${product.stock}" else "Out of stock", color = if (product.id.isNullOrBlank()) XovaMuted else if (product.stock > 0) XovaMuted else Color(0xFFFF7777))
                Text(product.description.ifBlank { "Premium XOVA jewellery. Cash on Delivery available across Bangladesh." }, color = XovaText)
                if (product.id.isNullOrBlank()) Text("এটি শুধু Demo Preview। অর্ডার করতে Admin Dashboard → Products থেকে আসল পণ্য যোগ করুন।", color = Color(0xFFFFC56B), fontSize = 12.sp)
                if (!product.id.isNullOrBlank()) {
                    Text("QUANTITY", color = XovaGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedButton(onClick = { quantity = (quantity - 1).coerceAtLeast(1) }, enabled = quantity > 1) { Text("−") }
                        Text(quantity.toString(), color = XovaText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { quantity = (quantity + 1).coerceAtMost(product.stock) }, enabled = quantity < product.stock) { Text("+") }
                        Text("Max " + product.stock, color = XovaMuted, fontSize = 11.sp)
                    }
                    Text("Subtotal: ৳" + (product.offerPrice * quantity), color = XovaGreen, fontWeight = FontWeight.Bold)
                }
            }
        }
        Button(onClick = { onAddToCart(quantity) }, enabled = product.stock > 0 && !product.id.isNullOrBlank(), modifier = Modifier.fillMaxWidth()) {
            Text("ADD TO CART")
        }
        OutlinedButton(onClick = { onBuyNow(quantity) }, enabled = product.stock > 0 && !product.id.isNullOrBlank(), modifier = Modifier.fillMaxWidth()) {
            Text("BUY NOW", color = XovaGreen)
        }
        Text("Cash on Delivery · Inside Dhaka ৳60 · Outside Dhaka ৳120", color = XovaMuted, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text("Developed by ASIF ARIYAN", color = XovaMuted, modifier = Modifier.align(Alignment.CenterHorizontally), fontSize = 11.sp)
    }
}

@Composable
fun CartScreen(cart: List<Product>, onBack: () -> Unit, onRemove: (Product) -> Unit, onCheckout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        TopBar("Your Cart", onBack)
        if (cart.isEmpty()) {
            Text("Your cart is empty.", color = XovaMuted, modifier = Modifier.padding(top = 30.dp))
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(cart) { p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!p.imageUrl.isNullOrBlank()) {
                            AsyncImage(model = p.imageUrl, contentDescription = p.name, modifier = Modifier.size(58.dp), contentScale = ContentScale.Crop)
                        } else {
                            Text(p.emoji, fontSize = 28.sp)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(p.name, color = XovaText, fontWeight = FontWeight.Bold)
                            if (p.discountPercent > 0) {
                                Text("৳${p.price}", color = XovaMuted, fontSize = 11.sp, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                                Text("৳${p.offerPrice} · ${p.discountPercent}% OFF", color = XovaGreen)
                            } else Text("৳${p.price}", color = XovaGreen)
                        }
                        IconButton(onClick = { onRemove(p) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFFF7777))
                        }
                    }
                }
            }
            Text("Total: ৳${cart.sumOf { it.offerPrice }}", color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth()) { Text("Checkout • Cash on Delivery") }
        }
    }
}

@Composable
fun CheckoutScreen(
    name: String, onName: (String) -> Unit, phone: String, onPhone: (String) -> Unit,
    address: String, onAddress: (String) -> Unit, total: Int,
    deliveryZone: String, onDeliveryZone: (String) -> Unit, deliveryCharge: Int,
    submitting: Boolean, status: String,
    onBack: () -> Unit,
    onPlaceOrder: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopBar("Checkout", onBack)
        Text("Customer information", color = XovaGreen, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, onName, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            phone, onPhone, label = { Text("Mobile number") }, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
        OutlinedTextField(address, onAddress, label = { Text("Full delivery address") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Text("Delivery area", color = XovaGreen, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = deliveryZone == "Inside Dhaka", onClick = { onDeliveryZone("Inside Dhaka") })
            Column(Modifier.weight(1f)) {
                Text("Inside Dhaka", color = XovaText)
                Text("Delivery charge ৳60", color = XovaMuted, fontSize = 12.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = deliveryZone == "Outside Dhaka", onClick = { onDeliveryZone("Outside Dhaka") })
            Column(Modifier.weight(1f)) {
                Text("Outside Dhaka", color = XovaText)
                Text("Delivery charge ৳120", color = XovaMuted, fontSize = 12.sp)
            }
        }
        HorizontalDivider(color = XovaMuted.copy(alpha = 0.35f))
        Text("Payment: Cash on Delivery", color = XovaText)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Products total", color = XovaMuted)
            Text("৳$total", color = XovaText)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Delivery charge", color = XovaMuted)
            Text("৳$deliveryCharge", color = XovaText)
        }
        Text("Grand total: ৳${total + deliveryCharge}", color = XovaGreen, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Button(
            onClick = onPlaceOrder,
            enabled = name.isNotBlank() && phone.isNotBlank() && address.isNotBlank() && !submitting,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (submitting) "Please wait..." else "Place COD Order") }
        if (status.isNotBlank()) {
            Text(status, color = if (submitting || status.contains("success", true) || status.contains("সফল", true)) XovaGreen else Color(0xFFFFB4AB), fontSize = 13.sp)
        }
        Text("Cash on Delivery. অর্ডার জমা হলে Confirmation দেখানো হবে।", color = XovaMuted, fontSize = 12.sp)
    }
}

@Composable
fun LoginScreen(
    context: android.content.Context,
    initialSignUp: Boolean,
    logoUrl: String?,
    onBack: () -> Unit,
    onAdminLogin: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    var isSignUp by remember { mutableStateOf(initialSignUp) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TopBar("XOVA Account", onBack)
        val entrance = rememberInfiniteTransition(label = "authGlow")
        val glowAlpha by entrance.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1500), repeatMode = RepeatMode.Reverse),
            label = "authGlowAlpha"
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF173322))
        ) {
            Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!logoUrl.isNullOrBlank()) {
                    AsyncImage(model = logoUrl, contentDescription = "XOVA Logo", modifier = Modifier.size(58.dp), contentScale = ContentScale.Fit)
                }
                AsyncImage(
                    model = "https://images.unsplash.com/photo-1617038220319-276d3cfab638?w=900",
                    contentDescription = "XOVA jewellery shopping",
                    modifier = Modifier.fillMaxWidth().height(118.dp).alpha(glowAlpha),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.height(10.dp))
                Text("WELCOME TO XOVA JEWELLERY", color = XovaGreen, fontSize = 21.sp, fontWeight = FontWeight.Black)
                Text("Discover your signature style.", color = XovaMuted, fontSize = 12.sp)
            }
        }
        Text("Create your account or login to continue.", color = XovaMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !isSignUp,
                onClick = { isSignUp = false; status = "" },
                label = { Text("Login") }
            )
            FilterChip(
                selected = isSignUp,
                onClick = { isSignUp = true; status = "" },
                label = { Text("Sign Up") }
            )
        }
        if (isSignUp) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Customer Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Mobile Number (01XXXXXXXXX)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )
        if (isSignUp) {
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("Confirm Password") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true
            )
        }
        Button(
            onClick = {
                if (phone.isBlank() || password.length < 6 ||
                    (isSignUp && (fullName.isBlank() || password != confirmPassword))
                ) {
                    status = when {
                        isSignUp && fullName.isBlank() -> "Please enter your name."
                        phone.isBlank() -> "Please enter your mobile number."
                        password.length < 6 -> "Password must be at least 6 characters."
                        else -> "Passwords do not match."
                    }
                } else {
                    busy = true
                    status = "Connecting securely to XOVA..."
                    if (isSignUp) {
                        XovaAuth.signUp(context, fullName.trim(), phone, password) { ok, result ->
                            busy = false
                            status = result
                            if (ok) isSignUp = false
                        }
                    } else {
                        XovaAuth.signIn(context, phone, password) { ok, result ->
                            busy = false
                            status = result
                            if (ok) onAuthSuccess()
                        }
                    }
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    busy -> "Please wait..."
                    isSignUp -> "Create XOVA Account"
                    else -> "Login"
                }
            )
        }
        if (status.isNotBlank()) {
            Text(status, color = if (status.contains("successful", true) || status.contains("submitted", true)) XovaGreen else XovaMuted)
        }
        OutlinedButton(onClick = onAdminLogin, modifier = Modifier.fillMaxWidth()) {
            Text("ADMIN LOGIN", color = XovaGreen, fontWeight = FontWeight.Bold)
        }
        Text(
            "Sign up and login with your mobile number and password. No SMS or OTP is needed.",
            color = XovaMuted,
            fontSize = 12.sp
        )
    }
}


@Composable
fun AdminLoginScreen(
    context: android.content.Context,
    onBack: () -> Unit,
    onAdminSuccess: () -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TopBar("XOVA Admin Login", onBack)
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = XovaPanel), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ADMIN ACCESS", color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text("শুধু অনুমোদিত Admin অ্যাকাউন্ট প্রবেশ করতে পারবে।", color = XovaMuted)
                OutlinedTextField(phone, { phone = it }, label = { Text("Admin mobile number") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                Button(onClick = {
                    if (phone.isBlank() || password.isBlank()) {
                        status = "মোবাইল নম্বর ও পাসওয়ার্ড দাও।"
                    } else {
                        busy = true
                        status = "Admin access যাচাই হচ্ছে..."
                        XovaAuth.signIn(context, phone, password) { ok, result ->
                            if (!ok) {
                                busy = false
                                status = result
                            } else {
                                XovaApi.isAdmin(context) { allowed, error ->
                                    busy = false
                                    if (allowed) {
                                        status = "Admin login successful."
                                        onAdminSuccess()
                                    } else {
                                        context.getSharedPreferences("xova_session", android.content.Context.MODE_PRIVATE).edit().clear().apply()
                                        status = error ?: "এই অ্যাকাউন্টে Admin permission নেই।"
                                    }
                                }
                            }
                        }
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Please wait..." else "LOGIN AS ADMIN")
                }
                if (status.isNotBlank()) Text(status, color = XovaGreen)
            }
        }
    }
}

@Composable
fun AdminScreen(context: android.content.Context, onBack: () -> Unit, onLogout: () -> Unit) {
    var section by remember { mutableStateOf("Overview") }
    var products by remember { mutableStateOf<List<XovaRemoteProduct>>(emptyList()) }
    var orders by remember { mutableStateOf<List<XovaAdminOrder>>(emptyList()) }
    var customers by remember { mutableStateOf<List<XovaAdminCustomer>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Necklace") }
    var categoryDraft by remember { mutableStateOf("") }
    var categories by remember { mutableStateOf(listOf("Necklace", "Bracelet", "Earrings", "Ring")) }
    var discountPercent by remember { mutableStateOf("0") }
    var offerEdits by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var price by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("0") }
    var imageUrl by remember { mutableStateOf("") }
    var imageUrls by remember { mutableStateOf(listOf<String>()) }
    var description by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var selectedCollectionTags by remember { mutableStateOf(setOf<String>()) }
    val collectionOptions = listOf("Flash Sale", "Premium Collection", "Hot Sale", "New Arrivals", "Best Sellers", "Exclusive Combo")
    var bannerTitle by remember { mutableStateOf("Elegance in Every Detail.") }
    var bannerSubtitle by remember { mutableStateOf("Discover your signature style with our premium collection.") }
    var bannerBadge by remember { mutableStateOf("UP TO 50% OFF") }
    var bannerImage1 by remember { mutableStateOf("") }
    var bannerImage2 by remember { mutableStateOf("") }
    var bannerImage3 by remember { mutableStateOf("") }
    var logoImage by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Loading admin data...") }
    var busy by remember { mutableStateOf(false) }
    val productImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val selected = uris.take(3)
        if (selected.isNotEmpty()) {
            busy = true
            status = "Uploading " + selected.size + " product photo(s)..."
            val uploaded = mutableListOf<String>()
            fun uploadNext(index: Int) {
                if (index >= selected.size) {
                    imageUrls = uploaded.toList()
                    imageUrl = uploaded.firstOrNull().orEmpty()
                    busy = false
                    status = if (uploaded.isNotEmpty()) uploaded.size.toString() + " product photo(s) uploaded." else "No product photo uploaded."
                    return
                }
                XovaApi.uploadAdminImage(context, selected[index], "products") { ok, result ->
                    if (ok) uploaded.add(result) else status = result
                    uploadNext(index + 1)
                }
            }
            uploadNext(0)
        }
    }
    val logoImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true
            status = "Logo uploading..."
            XovaApi.uploadAdminImage(context, uri, "branding") { ok, result ->
                busy = false
                if (ok) { logoImage = result; status = "Logo uploaded." } else status = result
            }
        }
    }
    val banner1Picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true; status = "Banner 1 uploading..."
            XovaApi.uploadAdminImage(context, uri, "banners") { ok, result ->
                busy = false; if (ok) { bannerImage1 = result; status = "Banner 1 uploaded." } else status = result
            }
        }
    }
    val banner2Picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true; status = "Banner 2 uploading..."
            XovaApi.uploadAdminImage(context, uri, "banners") { ok, result ->
                busy = false; if (ok) { bannerImage2 = result; status = "Banner 2 uploaded." } else status = result
            }
        }
    }
    val banner3Picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            busy = true; status = "Banner 3 uploading..."
            XovaApi.uploadAdminImage(context, uri, "banners") { ok, result ->
                busy = false; if (ok) { bannerImage3 = result; status = "Banner 3 uploaded." } else status = result
            }
        }
    }

    fun reload() {
        XovaApi.loadAdminProducts(context) { rows, error ->
            products = rows.orEmpty()
            if (error != null) status = error else status = "Products loaded."
        }
        XovaApi.loadAdminOrders(context) { rows, error ->
            orders = rows.orEmpty()
            if (error != null) status = error
        }
        XovaApi.loadAdminCustomers(context) { rows, error ->
            customers = rows.orEmpty()
            if (error != null) status = error
        }
        XovaApi.loadAppSettings(context) { settings ->
            bannerTitle = settings.bannerTitle
            bannerSubtitle = settings.bannerSubtitle
            bannerBadge = settings.bannerBadge
            categories = settings.categories
            bannerImage1 = settings.bannerImageUrls.getOrNull(0).orEmpty()
            bannerImage2 = settings.bannerImageUrls.getOrNull(1).orEmpty()
            bannerImage3 = settings.bannerImageUrls.getOrNull(2).orEmpty()
            logoImage = settings.logoUrl.orEmpty()
        }
    }
    LaunchedEffect(Unit) { reload() }

    fun openDatabasePage(page: String) {
        val url = "https://supabase.com/dashboard/project/lgncfjgqvztwzuytwsic/$page"
        runCatching {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }.onFailure { status = "লিংক খোলা যায়নি: ${it.message.orEmpty()}" }
    }

    Column(Modifier.fillMaxSize().padding(16.dp).then(if (section == "Products" || section == "Offers" || section == "Branding" || section == "Database") Modifier.verticalScroll(rememberScrollState()) else Modifier), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TopBar("Admin Dashboard", onBack)
        Text("XOVA ADMIN CONTROL", color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Overview", "Products", "Offers", "Orders", "Customers", "Branding", "Database").forEach { tab ->
                    FilterChip(selected = section == tab, onClick = { section = tab }, label = { Text(tab) })
                }
            }
            TextButton(onClick = { reload() }) { Text("Refresh", color = XovaGreen) }
            TextButton(onClick = onLogout) { Text("Logout", color = Color(0xFFFF7777)) }
        }
        OutlinedButton(
            onClick = { section = "Branding" },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("LOGO & HOME BANNER SETTINGS", color = XovaGreen, fontWeight = FontWeight.Bold)
        }
        Text("Products: ${products.size}   Orders: ${orders.size}   Customers: ${customers.size}", color = XovaMuted, fontSize = 12.sp)
        when (section) {
            "Overview" -> {
                val zone = java.time.ZoneId.of("Asia/Dhaka")
                val today = java.time.LocalDate.now(zone)
                val todayOrders = orders.filter { runCatching { java.time.Instant.parse(it.createdAt).atZone(zone).toLocalDate() == today }.getOrDefault(false) }
                val monthOrders = orders.filter { runCatching {
                    val d = java.time.Instant.parse(it.createdAt).atZone(zone).toLocalDate()
                    d.monthValue == today.monthValue && d.year == today.year
                }.getOrDefault(false) }
                val revenueOrders = orders.filter { it.status != "Cancelled" && it.status != "Returned" }
                val revenue = revenueOrders.sumOf { it.total }
                val todaySales = todayOrders.filter { it.status != "Cancelled" && it.status != "Returned" }.sumOf { it.total }
                val monthSales = monthOrders.filter { it.status != "Cancelled" && it.status != "Returned" }.sumOf { it.total }
                val deliveredOrders = orders.count { it.status == "Delivered" }
                val deliveredRevenue = orders.filter { it.status == "Delivered" }.sumOf { it.total }
                val pending = orders.count { it.status == "Pending" }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = XovaPanel), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("TOTAL SALES VALUE", color = XovaMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text("৳${revenue}", color = XovaGreen, fontSize = 30.sp, fontWeight = FontWeight.Black)
                                Text("Cancelled ও Returned order বাদে", color = XovaMuted, fontSize = 11.sp)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                                Column(Modifier.padding(13.dp)) {
                                    Text("TODAY ORDERS", color = XovaMuted, fontSize = 10.sp)
                                    Text(todayOrders.size.toString(), color = XovaGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                    Text("৳$todaySales", color = XovaText)
                                }
                            }
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                                Column(Modifier.padding(13.dp)) {
                                    Text("THIS MONTH", color = XovaMuted, fontSize = 10.sp)
                                    Text(monthOrders.size.toString(), color = XovaGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                                    Text("৳$monthSales", color = XovaText)
                                }
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                                Column(Modifier.padding(13.dp)) {
                                    Text("DELIVERED SALES", color = XovaMuted, fontSize = 10.sp)
                                    Text("৳${deliveredRevenue}", color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                                Column(Modifier.padding(13.dp)) {
                                    Text("PENDING ORDERS", color = XovaMuted, fontSize = 10.sp)
                                    Text(pending.toString(), color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = XovaPanel), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("STORE SUMMARY", color = XovaGreen, fontWeight = FontWeight.Bold)
                                Text("Products: ${products.size}", color = XovaText)
                                Text("Registered customers: ${customers.size}", color = XovaText)
                                Text("Total orders: ${orders.size}", color = XovaText)
                                Text("Delivered orders: $deliveredOrders", color = XovaText)
                                Text("Stock remaining: ${products.sumOf { it.stock }} items", color = XovaText)
                            }
                        }
                    }
                    item { Text("নতুন হিসাব দেখতে Refresh চাপো।", color = XovaMuted, fontSize = 12.sp) }
                }
            }
            "Products" -> {
                OutlinedTextField(name, { name = it }, label = { Text("Product name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Product Category", color = XovaGreen, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { cat -> FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(categoryDraft, { categoryDraft = it }, label = { Text("New category name") }, modifier = Modifier.weight(1f), singleLine = true)
                    Button(onClick = {
                        val clean = categoryDraft.trim()
                        if (clean.isBlank()) status = "নতুন Category-এর নাম লিখুন।"
                        else if (categories.any { it.equals(clean, true) }) { category = categories.first { it.equals(clean, true) }; categoryDraft = "" }
                        else {
                            busy = true
                            XovaApi.saveAdminCategory(context, clean) { ok, result ->
                                busy = false; status = result
                                if (ok) { categories = categories + clean; category = clean; categoryDraft = "" }
                            }
                        }
                    }, enabled = !busy) { Text("+ Add") }
                }
                Text("Homepage Collections (একাধিক নির্বাচন করা যাবে)", color = XovaGreen, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { collectionOptions.chunked(2).forEach { pair -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pair.forEach { tag -> FilterChip(selected = tag in selectedCollectionTags, onClick = { selectedCollectionTags = if (tag in selectedCollectionTags) selectedCollectionTags - tag else selectedCollectionTags + tag }, label = { Text(tag, fontSize = 11.sp) }) } } } }
                OutlinedTextField(discountPercent, { discountPercent = it }, label = { Text("Discount percent (0–50)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(price, { price = it }, label = { Text("Price ৳") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(stock, { stock = it }, label = { Text("Stock") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                OutlinedTextField(imageUrl, { imageUrl = it; imageUrls = listOf(it).filter { url -> url.isNotBlank() } }, label = { Text("Main product photo URL (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedButton(onClick = { productImagePicker.launch(arrayOf("image/*")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "UPLOADING PHOTOS..." else "SELECT UP TO 3 PRODUCT PHOTOS")
                }
                Text("একসাথে সর্বোচ্চ ৩টি ছবি নির্বাচন করতে পারবে। প্রথম ছবিটি Main Photo হবে।", color = XovaMuted, fontSize = 11.sp)
                val previewImages = (imageUrls.ifEmpty { listOfNotNull(imageUrl.takeIf { it.isNotBlank() }) }).take(3)
                if (previewImages.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewImages.forEachIndexed { index, url ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AsyncImage(model = url, contentDescription = "Product photo " + (index + 1), modifier = Modifier.size(92.dp), contentScale = ContentScale.Crop)
                            Text("Photo " + (index + 1), color = XovaMuted, fontSize = 10.sp)
                        }
                    }
                }
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Button(onClick = {
                    val p = price.toIntOrNull()
                    val s = stock.toIntOrNull()
                    val discount = discountPercent.toIntOrNull()
                    if (name.isBlank() || category.isBlank() || p == null || p < 0 || s == null || s < 0 || discount == null || discount !in 0..50) {
                        status = "Product name, category, price, stock ও 0–50% discount সঠিকভাবে দিন।"
                    } else {
                        busy = true
                        XovaApi.saveAdminProduct(context, editingId, name, category, p, s, imageUrl, description, discount, selectedCollectionTags.toList(), imageUrls) { ok, result ->
                            busy = false; status = result
                            if (ok) {
                                name = ""; price = ""; stock = "0"; imageUrl = ""; imageUrls = emptyList(); description = ""; discountPercent = "0"; selectedCollectionTags = emptySet(); editingId = null
                                reload()
                            }
                        }
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Saving..." else if (editingId == null) "ADD PRODUCT" else "UPDATE PRODUCT")
                }
                if (editingId != null) TextButton(onClick = { editingId = null; name = ""; price = ""; stock = "0"; imageUrl = ""; imageUrls = emptyList(); description = ""; discountPercent = "0"; selectedCollectionTags = emptySet() }) { Text("Cancel edit") }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    products.forEach { p ->
                        Card(colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(model = p.imageUrl, contentDescription = p.name, modifier = Modifier.size(54.dp), contentScale = ContentScale.Crop)
                                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                    Text(p.name, color = XovaText, fontWeight = FontWeight.Bold)
                                    Text("${p.category} · ৳${p.price} · Stock ${p.stock} · ${p.discountPercent}% OFF", color = XovaMuted, fontSize = 12.sp)
                                }
                                TextButton(onClick = {
                                    editingId = p.id; name = p.name; category = p.category; discountPercent = p.discountPercent.toString(); selectedCollectionTags = p.collectionTags.toSet()
                                    price = p.price.toString(); stock = p.stock.toString()
                                    imageUrl = p.imageUrl.orEmpty(); imageUrls = p.imageUrls.ifEmpty { listOfNotNull(p.imageUrl) }; description = p.description
                                }) { Text("Edit") }
                                TextButton(onClick = {
                                    XovaApi.deleteAdminProduct(context, p.id) { ok, result -> status = result; if (ok) reload() }
                                }) { Text("Delete", color = Color(0xFFFF7777)) }
                            }
                        }
                    }
                }
            }
            "Offers" -> {
                val discountedProducts = products.filter { it.discountPercent > 0 }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("HOME PAGE — UP TO 50% OFF", color = XovaGreen, fontWeight = FontWeight.Black, fontSize = 18.sp)
                    Text("এখানে প্রতিটি পণ্যের Discount পরিবর্তন বা 0 দিলে Offer থেকে সরাতে পারবে। নতুন Offer Product যোগ করতে Products tab-এ গিয়ে Discount দিয়ে Product upload করো।", color = XovaMuted, fontSize = 12.sp)
                    if (discountedProducts.isEmpty()) Text("এখনো কোনো Offer Product নেই। Products tab থেকে Discount দিয়ে পণ্য যোগ করো।", color = XovaMuted)
                    discountedProducts.forEach { product ->
                        var editValue by remember(product.id, product.discountPercent) { mutableStateOf(product.discountPercent.toString()) }
                        var editingOffer by remember(product.id) { mutableStateOf(false) }
                        Card(colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.size(62.dp), contentScale = ContentScale.Crop)
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text(product.name, color = XovaText, fontWeight = FontWeight.Bold)
                                        Text("মূল্য: ৳${product.price}  |  অফার মূল্য: ৳${(product.price * (100 - product.discountPercent) + 50) / 100}", color = XovaGreen)
                                        Text("বর্তমান ছাড়: ${product.discountPercent}%", color = XovaMuted, fontSize = 12.sp)
                                    }
                                }
                                if (editingOffer) {
                                    OutlinedTextField(editValue, { editValue = it.filter(Char::isDigit).take(2) }, label = { Text("Discount percent (0–50)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!editingOffer) {
                                        Button(onClick = { editValue = product.discountPercent.toString(); editingOffer = true }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("EDIT OFFER") }
                                    } else {
                                        Button(onClick = {
                                            val value = editValue.toIntOrNull()
                                            if (value == null || value !in 0..50) status = "০ থেকে ৫০ এর মধ্যে Discount লিখুন।"
                                            else {
                                                busy = true
                                                XovaApi.saveAdminDiscount(context, product.id, value) { ok, result ->
                                                    busy = false
                                                    status = result
                                                    if (ok) { editingOffer = false; reload() }
                                                }
                                            }
                                        }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("SAVE CHANGES") }
                                        OutlinedButton(onClick = { editingOffer = false; editValue = product.discountPercent.toString() }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("CANCEL") }
                                    }
                                    OutlinedButton(onClick = {
                                        busy = true
                                        XovaApi.saveAdminDiscount(context, product.id, 0) { ok, result -> busy = false; status = result; if (ok) reload() }
                                    }, enabled = !busy, modifier = Modifier.weight(1f)) { Text("REMOVE OFFER") }
                                }
                            }
                        }
                    }
                }
            }
            "Orders" -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(orders, key = { it.id }) { order ->
                    Card(colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Order #${order.id.take(8).uppercase()} · ৳${order.total}", color = XovaGreen, fontWeight = FontWeight.Bold)
                            Text("${order.customerName} · ${order.phone}", color = XovaText)
                            Text(order.address, color = XovaMuted, fontSize = 12.sp)
                            if (order.items.isNotEmpty()) {
                                Text("ORDER ITEMS", color = XovaGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                order.items.forEach { item ->
                                    Text("• ${item.name} × ${item.quantity} — ৳${item.lineTotal}", color = XovaText, fontSize = 12.sp)
                                }
                            }
                            Text("Delivery charge: ৳${order.deliveryCharge}", color = XovaMuted, fontSize = 12.sp)
                            Text("Placed: ${order.createdAt}", color = XovaMuted, fontSize = 11.sp)
                            Text("Status: ${order.status}", color = XovaMuted)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("Confirmed", "Processing", "Shipped", "Delivered", "Cancelled", "Returned").forEach { next ->
                                    TextButton(onClick = {
                                        XovaApi.updateAdminOrderStatus(context, order.id, next) { ok, result ->
                                            status = result
                                            if (ok) reload()
                                        }
                                    }) { Text(next, fontSize = 10.sp) }
                                }
                            }
                        }
                    }
                }
            }
            "Customers" -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(customers, key = { it.id }) { c ->
                    Card(colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(c.name.ifBlank { "XOVA Customer" }, color = XovaText, fontWeight = FontWeight.Bold)
                            Text(c.phone, color = XovaMuted)
                        }
                    }
                }
            }
            "Database" -> {
                Text("SUPABASE DATABASE MANAGEMENT", color = XovaGreen, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("নিচের অপশনগুলো Supabase Dashboard-এ খুলবে। প্রয়োজন হলে Supabase account দিয়ে আবার sign in করতে হবে।", color = XovaMuted, fontSize = 12.sp)
                val databasePages = listOf(
                    "Schema Visualizer" to "database/schemas",
                    "Tables" to "database/tables",
                    "Functions" to "database/functions",
                    "Triggers" to "database/triggers/data",
                    "Enumerated Types" to "database/types",
                    "Extensions" to "database/extensions",
                    "Indexes" to "database/indexes",
                    "Publications" to "database/publications",
                    "Policies" to "database/policies",
                    "Roles" to "database/roles",
                    "Database Settings" to "database/settings",
                    "Pipelines" to "database/pipelines",
                    "Backups" to "database/backups/scheduled",
                    "Migrations" to "database/migrations"
                )
                databasePages.forEach { (label, page) ->
                    OutlinedButton(
                        onClick = { openDatabasePage(page) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(label, color = XovaText)
                    }
                }
                Text("সতর্কতা: Database schema, policies, roles বা migrations পরিবর্তনের আগে backup ও SQL যাচাই করে নিও।", color = Color(0xFFFFC46B), fontSize = 12.sp)
            }
            "Branding" -> {
                OutlinedTextField(logoImage, { logoImage = it }, label = { Text("App logo image URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { logoImagePicker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("UPLOAD APP LOGO FROM GALLERY") }
                OutlinedTextField(bannerTitle, { bannerTitle = it }, label = { Text("Home banner title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bannerSubtitle, { bannerSubtitle = it }, label = { Text("Home banner subtitle") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bannerBadge, { bannerBadge = it }, label = { Text("Offer badge") }, modifier = Modifier.fillMaxWidth())
                Text("HOME PAGE — 3 AUTO SLIDING BANNERS", color = XovaGreen, fontWeight = FontWeight.Bold)
                OutlinedTextField(bannerImage1, { bannerImage1 = it }, label = { Text("Banner 1 image URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { banner1Picker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("UPLOAD BANNER 1 FROM GALLERY") }
                if (bannerImage1.isNotBlank()) AsyncImage(model = bannerImage1, contentDescription = "Banner 1 preview", modifier = Modifier.fillMaxWidth().height(110.dp), contentScale = ContentScale.Crop)
                OutlinedTextField(bannerImage2, { bannerImage2 = it }, label = { Text("Banner 2 image URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { banner2Picker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("UPLOAD BANNER 2 FROM GALLERY") }
                if (bannerImage2.isNotBlank()) AsyncImage(model = bannerImage2, contentDescription = "Banner 2 preview", modifier = Modifier.fillMaxWidth().height(110.dp), contentScale = ContentScale.Crop)
                OutlinedTextField(bannerImage3, { bannerImage3 = it }, label = { Text("Banner 3 image URL") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { banner3Picker.launch("image/*") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("UPLOAD BANNER 3 FROM GALLERY") }
                if (bannerImage3.isNotBlank()) AsyncImage(model = bannerImage3, contentDescription = "Banner 3 preview", modifier = Modifier.fillMaxWidth().height(110.dp), contentScale = ContentScale.Crop)
                Button(onClick = {
                    busy = true
                    XovaApi.saveBranding(context, logoImage, bannerTitle, bannerSubtitle, bannerBadge, listOf(bannerImage1, bannerImage2, bannerImage3)) { ok, result ->
                        busy = false; status = result
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("SAVE LOGO & 3 BANNERS") }
            }
        }
        Text(status, color = XovaMuted, fontSize = 12.sp)
        Text("Developed by ASIF ARIYAN", color = XovaMuted, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
fun ConfirmationScreen(message: String, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("✓", color = XovaGreen, fontSize = 64.sp, fontWeight = FontWeight.Black)
        Text("Thank you!", color = XovaText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(message, color = XovaMuted)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onContinue) { Text("Continue Shopping") }
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = XovaGreen) }
        Text(title, color = XovaText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CollectionProductsScreen(title: String, products: List<Product>, onBack: () -> Unit, onDetails: (Product) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TopBar(title, onBack)
        Text("XOVA COLLECTION", color = XovaGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        if (products.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("এই Collection-এ এখনো কোনো Product যোগ করা হয়নি।", color = XovaMuted) }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) { items(products, key = { it.id ?: it.name }) { product ->
            Card(modifier = Modifier.fillMaxWidth().clickable { onDetails(product) }, colors = CardDefaults.cardColors(containerColor = XovaPanel)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!product.imageUrl.isNullOrBlank()) AsyncImage(model = product.imageUrl, contentDescription = product.name, modifier = Modifier.size(82.dp), contentScale = ContentScale.Crop) else Box(Modifier.size(82.dp).background(Color(0xFF22362A), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text(product.emoji, fontSize = 32.sp) }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(product.name, color = XovaText, fontWeight = FontWeight.Bold); Text(product.category, color = XovaMuted, fontSize = 11.sp); Text("৳${product.offerPrice}", color = XovaGreen, fontSize = 17.sp, fontWeight = FontWeight.Black) }
                }
            }
        } }
    }
}
