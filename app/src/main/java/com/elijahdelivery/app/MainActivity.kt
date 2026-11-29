package com.elijahdelivery.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var pendingNotificationMessage: String? = null
    private var nextNotificationId = 1
    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        notificationPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            val message = pendingNotificationMessage
            pendingNotificationMessage = null
            if (granted && message != null) postSystemNotification(message)
        }
        createNotificationChannel()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFF7F8FA)) {
                    DeliveryHomeScreen(
                        onSystemNotification = ::showSystemNotification,
                        onPlaceOrder = ::saveOrderToFirebase,
                        onSms = ::openSmsComposer,
                        onWhatsApp = ::openWhatsApp,
                        firebaseConfigured = FirebaseApp.getApps(this).isNotEmpty()
                    )
                }
            }
        }
    }

    private fun saveOrderToFirebase(
        service: DeliveryService,
        destination: String,
        customerPhone: String,
        onResult: (Result<String>) -> Unit
    ) {
        if (FirebaseApp.getApps(this).isEmpty()) {
            onResult(Result.failure(IllegalStateException("Firebase is not configured. Add google-services.json and enable Anonymous Authentication.")))
            return
        }

        val auth = FirebaseAuth.getInstance()
        val saveForUser: (String) -> Unit = { uid ->
            val order = hashMapOf(
                "customerId" to uid,
                "service" to service.title,
                "description" to service.description,
                "price" to service.price,
                "destination" to destination.trim(),
                "customerPhone" to customerPhone.trim(),
                "status" to "demo_pending",
                "createdAt" to FieldValue.serverTimestamp()
            )
            FirebaseFirestore.getInstance()
                .collection("orders")
                .add(order)
                .addOnSuccessListener { document -> onResult(Result.success(document.id)) }
                .addOnFailureListener { error -> onResult(Result.failure(error)) }
        }

        val existingUser = auth.currentUser
        if (existingUser != null) {
            saveForUser(existingUser.uid)
        } else {
            auth.signInAnonymously()
                .addOnSuccessListener { result ->
                    val uid = result.user?.uid
                    if (uid == null) {
                        onResult(Result.failure(IllegalStateException("Could not create an anonymous Firebase account.")))
                    } else {
                        saveForUser(uid)
                    }
                }
                .addOnFailureListener { error -> onResult(Result.failure(error)) }
        }
    }

    private fun openSmsComposer(phone: String, message: String, onError: (String) -> Unit) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(phone)}")
                putExtra("sms_body", message)
            }
            if (intent.resolveActivity(packageManager) == null) {
                onError("No messaging app is available on this device.")
            } else {
                startActivity(intent)
            }
        } catch (_: Exception) {
            onError("Could not open the messaging app.")
        }
    }

    private fun openWhatsApp(phone: String, message: String, onError: (String) -> Unit) {
        try {
            val normalizedPhone = phone.replace(Regex("[^0-9]"), "")
            val internationalPhone = if (normalizedPhone.startsWith("0")) "256${normalizedPhone.drop(1)}" else normalizedPhone
            val uri = Uri.parse("https://wa.me/$internationalPhone?text=${Uri.encode(message)}")
            val intent = Intent(Intent.ACTION_VIEW, uri)
            if (intent.resolveActivity(packageManager) == null) {
                onError("No app is available to open WhatsApp.")
            } else {
                startActivity(intent)
            }
        } catch (_: Exception) {
            onError("Could not open WhatsApp.")
        }
    }

    private fun showSystemNotification(message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingNotificationMessage = message
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            postSystemNotification(message)
        }
    }

    private fun postSystemNotification(message: String) {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notification = builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("ElijahDelivery")
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setColor(android.graphics.Color.rgb(23, 107, 77))
            .setAutoCancel(true)
            .build()
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(nextNotificationId++, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Delivery updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Updates for your delivery order." }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private companion object {
        const val NOTIFICATION_CHANNEL_ID = "delivery_updates"
        const val SUPPORT_PHONE = "0732884216"
    }
}

private data class DeliveryService(
    val title: String,
    val description: String,
    val price: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliveryHomeScreen(
    onSystemNotification: (String) -> Unit,
    onPlaceOrder: (DeliveryService, String, String, (Result<String>) -> Unit) -> Unit,
    onSms: (String, String, (String) -> Unit) -> Unit,
    onWhatsApp: (String, String, (String) -> Unit) -> Unit,
    firebaseConfigured: Boolean
) {
    var destination by rememberSaveable { mutableStateOf("") }
    var customerPhone by rememberSaveable { mutableStateOf("") }
    var statusMessage by rememberSaveable {
        mutableStateOf(if (firebaseConfigured) "Choose a service to begin." else "Firebase setup needed to save orders online.")
    }
    var notificationMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedServiceTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by rememberSaveable { mutableStateOf(false) }
    var savedOrderId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(notificationMessage) {
        if (notificationMessage != null) {
            delay(3_000)
            notificationMessage = null
        }
    }

    val services = listOf(
        DeliveryService("Food delivery", "Meals from nearby restaurants", "UGX 3,000"),
        DeliveryService("Parcel delivery", "Send packages across town", "UGX 5,000"),
        DeliveryService("Shopping delivery", "Everyday items delivered to you", "UGX 4,000")
    )
    val selectedService = services.firstOrNull { it.title == selectedServiceTitle }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("ElijahDelivery", fontWeight = FontWeight.Bold)
                            Text("Support: 0732884216", fontSize = 12.sp, color = Color.Gray)
                        }
                    },
                    navigationIcon = {
                        Icon(Icons.Default.LocalShipping, contentDescription = "Local delivery", modifier = Modifier.padding(horizontal = 12.dp), tint = Color(0xFF176B4D))
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF176B4D)), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Delivery details", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Text("Add a destination and contact number.", color = Color.White.copy(alpha = 0.88f))
                            Spacer(Modifier.height(14.dp))
                            OutlinedTextField(
                                value = destination,
                                onValueChange = { destination = it; savedOrderId = null },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Delivery location") },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customerPhone,
                                onValueChange = { customerPhone = it; savedOrderId = null },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Customer phone number") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }

                item { Text("Choose a delivery", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF17211C)) }
                items(services) { service ->
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.background(Color(0xFFE6F3EC), RoundedCornerShape(14.dp)).padding(12.dp)) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = Color(0xFF176B4D))
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(service.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(service.description, color = Color.Gray, fontSize = 13.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(service.price, color = Color(0xFF176B4D), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            Button(onClick = { selectedServiceTitle = service.title; savedOrderId = null; statusMessage = "${service.title} selected." }) {
                                Text(if (selectedServiceTitle == service.title) "Selected" else "Choose")
                            }
                        }
                    }
                }

                if (selectedService != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2EE)), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Order summary", fontWeight = FontWeight.Bold, color = Color(0xFF176B4D))
                                Spacer(Modifier.height(6.dp))
                                Text(selectedService.title)
                                Text("Deliver to: ${destination.ifBlank { "Add a location above" }}", color = Color.Gray, fontSize = 13.sp)
                                Text(selectedService.price, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !isSaving && savedOrderId == null && destination.isNotBlank() && customerPhone.isNotBlank() && firebaseConfigured,
                                    onClick = {
                                        isSaving = true
                                        onPlaceOrder(selectedService, destination, customerPhone) { result ->
                                            isSaving = false
                                            result.fold(
                                                onSuccess = { orderId ->
                                                    savedOrderId = orderId
                                                    statusMessage = "Order saved to Firebase. Reference: $orderId"
                                                    notificationMessage = "Your order has been saved. Reference: $orderId"
                                                    onSystemNotification("Order saved. Reference: $orderId")
                                                },
                                                onFailure = { error ->
                                                    statusMessage = "Could not save order: ${error.localizedMessage ?: "Check Firebase setup and Firestore rules."}"
                                                    notificationMessage = statusMessage
                                                }
                                            )
                                        }
                                    }
                                ) {
                                    if (isSaving) CircularProgressIndicator(modifier = Modifier.height(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    else Text(if (savedOrderId != null) "Order saved" else "Save order to Firebase")
                                }
                                if (savedOrderId != null) {
                                    Spacer(Modifier.height(8.dp))
                                    val orderMessage = "ElijahDelivery order $savedOrderId: ${selectedService.title} to ${destination.trim()}. Total ${selectedService.price}."
                                    Button(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { onSms(customerPhone.trim(), orderMessage) { error -> statusMessage = error } }
                                    ) { Text("Open SMS with order update") }
                                    Spacer(Modifier.height(6.dp))
                                    Button(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { onWhatsApp("0732884216", orderMessage) { error -> statusMessage = error } }
                                    ) { Text("WhatsApp support: 0732884216") }
                                    Text("SMS and WhatsApp open in apps for review. You choose whether to send; no message is sent automatically.", color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(statusMessage, color = Color(0xFF176B4D), fontWeight = FontWeight.Medium)
                            if (!firebaseConfigured) {
                                Spacer(Modifier.height(6.dp))
                                Text("Add app/google-services.json and enable Anonymous Authentication to enable cloud storage.", color = Color.Gray, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }

        AnimatedVisibility(visible = notificationMessage != null, modifier = Modifier.align(Alignment.TopCenter).padding(top = 76.dp, start = 16.dp, end = 16.dp), enter = fadeIn(), exit = fadeOut()) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.background(Color(0xFF176B4D), CircleShape).padding(9.dp)) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notification", tint = Color.White)
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text("ElijahDelivery", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(notificationMessage.orEmpty(), color = Color.DarkGray, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
