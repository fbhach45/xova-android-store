package com.xova.store

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Green = Color(0xFF16A36A)
private val Dark = Color(0xFF0D1712)
private val SurfaceDark = Color(0xFF17231C)
private val Cream = Color(0xFFF3F5F1)

data class Product(val name: String, val category: String, val price: Int, val description: String)

private val demoProducts = listOf(
    Product("Heart Stone Necklace", "Necklace", 450, "Elegant heart-shaped stone necklace for everyday style."),
    Product("Golden Charm Bracelet", "Bracelet", 350, "A premium golden-look bracelet."),
    Product("Classic Drop Earrings", "Earrings", 280, "Lightweight earrings for special occasions."),
    Product("Minimal Gold Ring", "Ring", 220, "A simple and elegant everyday ring."),
    Product("Butterfly Pendant Set", "Necklace", 520, "Butterfly pendant with a beautiful golden finish."),
    Product("Pearl Style Earrings", "Earrings", 300, "Pearl-inspired fashion earrings.")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { XovaApp() }
    }
}

@Composable
fun XovaApp() {
    var page by remember { mutableStateOf("home") }
    var selected by remember { mutableStateOf(demoProducts.first()) }
    var cart by remember { mutableStateOf(listOf<Product>()) }
    var role by remember { mutableStateOf("Customer") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Green,
            background = Dark,
            surface = SurfaceDark,
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Dark,
            topBar = {
                TopAppBarXova(
                    title = when (page) {
                        "cart" -> "Your Cart"
                        "login" -> "Login"
                        "admin" -> "Admin Dashboard"
                        "details" -> "Product Details"
                        else -> "XOVA"
                    },
                    onBack = { page = "home" }
                )
            },
            bottomBar = {
                if (page == "home" || page == "cart") {
                    NavigationBar(containerColor = SurfaceDark, contentColor = Color.White) {
                        NavigationBarItem(
                            selected = page == "home",
                            onClick = { page = "home" },
                            icon = { Icon(Icons.Default.Home, null) },
                            label = { Text("Shop") }
                        )
                        NavigationBarItem(
                            selected = page == "cart",
                            onClick = { page = "cart" },
                            icon = { Icon(Icons.Default.ShoppingCart, null) },
                            label = { Text("Cart (${cart.size})") }
                        )
                        NavigationBarItem(
                            selected = page == "login" || page == "admin",
                            onClick = { page = "login" },
                            icon = { Icon(Icons.Default.Person, null) },
                            label = { Text("Account") }
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (page) {
                    "home" -> HomeScreen(
                        onProduct = { selected = it; page = "details" },
                        onAdmin = { page = "login" }
                    )
                    "details" -> ProductDetails(selected, onAdd = {
                        cart = cart + selected
                        page = "cart"
                    })
                    "cart" -> CartScreen(cart, onRemove = { cart = cart - it }, onCheckout = { page = "checkout" })
                    "checkout" -> CheckoutScreen(cart)
                    "login" -> LoginScreen(
                        onLogin = { email, password, chosenRole ->
                            role = chosenRole
                            // Demo-only login screen. Connect Supabase Auth before real customer use.
                            page = if (chosenRole == "Admin") "admin" else "home"
                        }
                    )
                    "admin" -> AdminScreen(productsCount = demoProducts.size, ordersCount = 0)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopAppBarXova(title: String, onBack: () -> Unit) {
    CenterAlignedTopAppBar(
        title = { Text(title, fontWeight = FontWeight.Bold, letterSpacing = 2.sp) },
        navigationIcon = {
            if (title != "XOVA") IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = Dark,
            titleContentColor = Color.White,
            navigationIconContentColor = Green
        )
    )
}

@Composable
fun HomeScreen(onProduct: (Product) -> Unit, onAdmin: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(22.dp)).padding(22.dp)
            ) {
                Text("NEW COLLECTION", color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Discover Your\nElegance", fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
                Spacer(Modifier.height(8.dp))
                Text("Jewellery that completes your style.", color = Color.LightGray)
                Spacer(Modifier.height(18.dp))
                Text("SHOP THE COLLECTION  →", color = Green, fontWeight = FontWeight.Bold)
            }
        }
        item {
            Text("SHOP BY CATEGORY", color = Green, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                listOf("Necklace", "Bracelet", "Earrings", "Ring").forEach {
                    Surface(color = SurfaceDark, shape = RoundedCornerShape(30.dp)) {
                        Text(it, Modifier.padding(horizontal = 12.dp, vertical = 9.dp), fontSize = 11.sp)
                    }
                }
            }
        }
        item { Text("FEATURED PRODUCTS", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        items(demoProducts) { product ->
            ProductCard(product, onClick = { onProduct(product) })
        }
        item {
            Text(
                "Admin access: use Account tab. Demo login only — secure authentication will be connected in the next setup step.",
                color = Color.LightGray,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun ProductCard(product: Product, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(16.dp))
            .clickable { onClick() }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(76.dp).background(Color(0xFF26382D), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Diamond, null, tint = Green, modifier = Modifier.size(34.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(product.name, fontWeight = FontWeight.SemiBold)
            Text(product.category, color = Color.LightGray, fontSize = 12.sp)
            Text("৳${product.price}", color = Green, fontWeight = FontWeight.Bold)
        }
        Icon(Icons.Default.ChevronRight, null, tint = Green)
    }
}

@Composable
fun ProductDetails(product: Product, onAdd: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.fillMaxWidth().height(220.dp).background(SurfaceDark, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Diamond, null, tint = Green, modifier = Modifier.size(100.dp)) }
        Text(product.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("৳${product.price}", color = Green, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(product.description, color = Color.LightGray)
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Green)) {
            Icon(Icons.Default.AddShoppingCart, null)
            Spacer(Modifier.width(8.dp))
            Text("ADD TO CART")
        }
    }
}

@Composable
fun CartScreen(cart: List<Product>, onRemove: (Product) -> Unit, onCheckout: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        if (cart.isEmpty()) {
            Text("Your cart is empty.", color = Color.LightGray)
        } else {
            LazyColumn(Modifier.weight(1f)) {
                items(cart) { product ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.SemiBold)
                            Text("৳${product.price}", color = Green)
                        }
                        TextButton(onClick = { onRemove(product) }) { Text("Remove", color = Color(0xFFFF8A80)) }
                    }
                    HorizontalDivider(color = SurfaceDark)
                }
            }
            val total = cart.sumOf { it.price }
            Text("Total: ৳$total", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Green)) {
                Text("CHECKOUT")
            }
        }
    }
}

@Composable
fun CheckoutScreen(cart: List<Product>) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Cash on Delivery", color = Green, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, { name = it }, label = { Text("Customer name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text("Mobile number") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(address, { address = it }, label = { Text("Delivery address") }, modifier = Modifier.fillMaxWidth())
        Text("Payment method: Cash on Delivery")
        Button(
            onClick = { submitted = name.isNotBlank() && phone.isNotBlank() && address.isNotBlank() && cart.isNotEmpty() },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Green)
        ) { Text("PLACE DEMO ORDER") }
        if (submitted) Text("Demo order details accepted. Online order saving will be enabled after backend setup.", color = Green)
    }
}

@Composable
fun LoginScreen(onLogin: (String, String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("Customer") }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Welcome to XOVA", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Sign in to continue", color = Color.LightGray)
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = role == "Customer", onClick = { role = "Customer" }, label = { Text("Customer") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = role == "Admin", onClick = { role = "Admin" }, label = { Text("Admin") })
        }
        Button(
            onClick = { onLogin(email, password, role) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Green)
        ) { Text("CONTINUE (DEMO)") }
        Text("Important: This is a UI prototype. Do not use real passwords yet. Supabase authentication will be connected before launch.", color = Color(0xFFFFD180), fontSize = 12.sp)
    }
}

@Composable
fun AdminScreen(productsCount: Int, ordersCount: Int) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("XOVA CONTROL CENTER", color = Green, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Products", productsCount.toString(), Modifier.weight(1f))
            StatCard("Orders", ordersCount.toString(), Modifier.weight(1f))
        }
        Text("Admin features planned for backend connection:", fontWeight = FontWeight.SemiBold)
        listOf("Add / edit / delete products", "Manage customer orders", "Update order status", "View sales and inventory").forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, null, tint = Green)
                Spacer(Modifier.width(8.dp))
                Text(it)
            }
        }
        Text("Admin screen is currently a prototype. Secure admin role and database access must be configured before launch.", color = Color(0xFFFFD180), fontSize = 12.sp)
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(SurfaceDark, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Text(label, color = Color.LightGray)
        Text(value, fontSize = 28.sp, color = Green, fontWeight = FontWeight.Bold)
    }
}
