package com.xova.store

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val XovaBlack = Color(0xFF090D0B)
private val XovaPanel = Color(0xFF151D18)
private val XovaGreen = Color(0xFF39D98A)
private val XovaText = Color(0xFFF2F7F3)
private val XovaMuted = Color(0xFF9AA79F)

data class Product(val name: String, val category: String, val price: Int, val emoji: String)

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
    var screen by remember { mutableStateOf("shop") }
    var customerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val categories = listOf("All", "Necklace", "Bracelet", "Earrings", "Ring")
    val visibleProducts = if (selectedCategory == "All") demoProducts
        else demoProducts.filter { it.category == selectedCategory }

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
            when (screen) {
                "cart" -> CartScreen(
                    cart = cart,
                    onBack = { screen = "shop" },
                    onRemove = { product -> cart = cart - product },
                    onCheckout = { screen = "checkout" }
                )
                "checkout" -> CheckoutScreen(
                    name = customerName, onName = { customerName = it },
                    phone = phone, onPhone = { phone = it },
                    address = address, onAddress = { address = it },
                    total = cart.sumOf { it.price },
                    onBack = { screen = "cart" },
                    onPlaceOrder = {
                        message = "Demo order received! Cash on Delivery."
                        cart = emptyList()
                        screen = "confirmation"
                    }
                )
                "login" -> LoginScreen(
                    context = context,
                    onBack = { screen = "shop" },
                    onAuthSuccess = { screen = "shop" }
                )
                "admin" -> AdminScreen(onBack = { screen = "shop" })
                "confirmation" -> ConfirmationScreen(message) {
                    message = ""
                    screen = "shop"
                }
                else -> ShopScreen(
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onCategory = { selectedCategory = it },
                    products = visibleProducts,
                    cartCount = cart.size,
                    onAdd = { cart = cart + it },
                    onCart = { screen = "cart" },
                    onLogin = { screen = "login" },
                    onAdmin = { screen = "admin" }
                )
            }
        }
    }
}

@Composable
fun ShopScreen(
    categories: List<String>, selectedCategory: String, onCategory: (String) -> Unit,
    products: List<Product>, cartCount: Int, onAdd: (Product) -> Unit,
    onCart: () -> Unit, onLogin: () -> Unit, onAdmin: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("XOVA", color = XovaGreen, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("JEWELLERY • ELEGANCE EVERY DAY", color = XovaMuted, fontSize = 10.sp)
            }
            TextButton(onClick = onLogin) { Text("Login", color = XovaText) }
            IconButton(onClick = onCart) {
                BadgedBox(badge = { if (cartCount > 0) Badge { Text(cartCount.toString()) } }) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = "Cart", tint = XovaGreen)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Discover your shine.", color = XovaText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Text("Premium looks. Everyday prices.", color = XovaMuted)
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onCategory(category) },
                    label = { Text(category) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = XovaGreen,
                        selectedLabelColor = XovaBlack,
                        labelColor = XovaText
                    )
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(products) { product ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = XovaPanel),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(76.dp).background(Color(0xFF23352A), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text(product.emoji, fontSize = 36.sp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold, color = XovaText)
                            Text(product.category, color = XovaMuted, fontSize = 12.sp)
                            Text("৳${product.price}", color = XovaGreen, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalIconButton(onClick = { onAdd(product) }) {
                            Icon(Icons.Default.AddShoppingCart, contentDescription = "Add to cart")
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onAdmin, modifier = Modifier.fillMaxWidth()) {
                    Text("Admin Panel (Demo)")
                }
                Spacer(Modifier.height(20.dp))
            }
        }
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
                        Text(p.emoji, fontSize = 28.sp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(p.name, color = XovaText, fontWeight = FontWeight.Bold)
                            Text("৳${p.price}", color = XovaGreen)
                        }
                        IconButton(onClick = { onRemove(p) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFFF7777))
                        }
                    }
                }
            }
            Text("Total: ৳${cart.sumOf { it.price }}", color = XovaGreen, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth()) { Text("Checkout • Cash on Delivery") }
        }
    }
}

@Composable
fun CheckoutScreen(
    name: String, onName: (String) -> Unit, phone: String, onPhone: (String) -> Unit,
    address: String, onAddress: (String) -> Unit, total: Int, onBack: () -> Unit,
    onPlaceOrder: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopBar("Checkout", onBack)
        Text("Customer information", color = XovaGreen, fontWeight = FontWeight.Bold)
        OutlinedTextField(name, onName, label = { Text("Your name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            phone, onPhone, label = { Text("Mobile number") }, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
        )
        OutlinedTextField(address, onAddress, label = { Text("Full delivery address") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Text("Payment: Cash on Delivery", color = XovaText)
        Text("Order total: ৳$total", color = XovaGreen, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Button(
            onClick = onPlaceOrder,
            enabled = name.isNotBlank() && phone.isNotBlank() && address.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Place Demo Order") }
        Text("Demo only: this order is not sent to a real admin database yet.", color = XovaMuted, fontSize = 12.sp)
    }
}

@Composable
fun LoginScreen(
    context: android.content.Context,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    var isSignUp by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TopBar("XOVA Account", onBack)
        Text(
            "WELCOME TO XOVA JEWELLERY",
            color = XovaGreen,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            "Create your account or login to continue.",
            color = XovaMuted
        )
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
        Text(
            "Use your mobile number and password. Phone verification may be required if enabled in Supabase.",
            color = XovaMuted,
            fontSize = 12.sp
        )
    }
}

@Composable
fun AdminScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TopBar("Admin Dashboard", onBack)
        Text("XOVA ADMIN", color = XovaGreen, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text("Products: ${demoProducts.size}", color = XovaText)
        Text("Orders: 0", color = XovaText)
        Text("This is a demo dashboard. Product editing and order management need a connected database.", color = XovaMuted)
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
