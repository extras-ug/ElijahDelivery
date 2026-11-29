package com.elijahdelivery.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

private data class DeliveryService(
    val title: String,
    val description: String,
    val price: String
)

private val deliveryServices = listOf(
    DeliveryService("Food delivery", "Meals from nearby restaurants", "From UGX 3,000"),
    DeliveryService("Parcel delivery", "Send packages across town", "From UGX 5,000"),
    DeliveryService("Shopping delivery", "Everyday items delivered to you", "From UGX 4,000"),
    DeliveryService("Document delivery", "Fast and secure document transfer", "From UGX 3,500"),
    DeliveryService("Grocery delivery", "Fresh groceries delivered to your door", "From UGX 6,000"),
    DeliveryService("Express delivery", "Priority delivery when every minute matters", "From UGX 8,000"),
    DeliveryService("Medication delivery", "Reliable delivery of essential medicines", "From UGX 4,500")
)

class MainActivity : ComponentActivity() {

    private lateinit var notificationPermissionLauncher: ActivityResultLauncher<String>

    private var pendingNotification: NotificationData? = null
    private var notificationId = 1000

    private data class NotificationData(
        val title: String,
        val message: String,
        val orderId: String? = null
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        notificationPermissionLauncher =
            registerForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                val pending = pendingNotification
                pendingNotification = null

                if (granted && pending != null) {
                    postNotification(pending)
                }
            }

        createNotificationChannels()

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFFF7F8FA)
                ) {
                    DeliveryHomeScreen { service, destination, phone, onResult ->
                        saveOrderToFirebase(service, destination, phone, onResult)
                    }
                }
            }
        }
    }

    // =========================================================
    // FIREBASE ORDER SAVING
    // =========================================================

    private fun saveOrderToFirebase(
        service: DeliveryService,
        destination: String,
        customerPhone: String,
        onResult: (Result<String>) -> Unit
    ) {

        val cleanDestination = destination.trim()
        val cleanPhone = normalizePhone(customerPhone)

        if (cleanDestination.length < 3) {
            onResult(
                Result.failure(
                    IllegalArgumentException("Enter a valid delivery location.")
                )
            )
            return
        }

        if (!isValidUgandanPhone(cleanPhone)) {
            onResult(
                Result.failure(
                    IllegalArgumentException("Enter a valid phone number.")
                )
            )
            return
        }

        if (FirebaseApp.getApps(this).isEmpty()) {
            onResult(
                Result.failure(
                    IllegalStateException("Firebase is not configured.")
                )
            )
            return
        }

        val auth = FirebaseAuth.getInstance()

        fun submit(uid: String) {
            val order = hashMapOf(
                "customerId" to uid,
                "service" to service.title,
                "description" to service.description,
                "price" to service.price,
                "destination" to cleanDestination,
                "customerPhone" to cleanPhone,
                "status" to "pending",
                "orderStatus" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastUpdatedBy" to "customer",
                "notificationSent" to false
            )

            FirebaseFirestore.getInstance()
                .collection("orders")
                .add(order)
                .addOnSuccessListener { document ->
                    onResult(Result.success(document.id))
                }
                .addOnFailureListener { exception ->
                    onResult(
                        Result.failure(
                            Exception(readableFirebaseError(exception))
                        )
                    )
                }
        }

        val currentUser = auth.currentUser

        if (currentUser != null) {
            submit(currentUser.uid)
        } else {
            auth.signInAnonymously()
                .addOnSuccessListener { result ->
                    val uid = result.user?.uid

                    if (uid == null) {
                        onResult(
                            Result.failure(
                                IllegalStateException("Authentication failed.")
                            )
                        )
                    } else {
                        submit(uid)
                    }
                }
                .addOnFailureListener { exception ->
                    onResult(Result.failure(exception))
                }
        }
    }

    // =========================================================
    // PHONE NUMBER UTILITIES
    // =========================================================

    private fun normalizePhone(phone: String): String {
        return phone.trim().replace(Regex("[^0-9+]"), "")
    }

    private fun isValidUgandanPhone(phone: String): Boolean {
        val normalized = phone.replace("+", "")

        return normalized.matches(
            Regex("""^(256[0-9]{9}|0[0-9]{9})$""")
        )
    }

    private fun toInternationalPhone(phone: String): String {
        val digits = phone.replace(Regex("[^0-9]"), "")

        return when {
            digits.startsWith("256") -> digits
            digits.startsWith("0") -> "256${digits.drop(1)}"
            else -> digits
        }
    }

    // =========================================================
    // SMS HANDLING
    // =========================================================

    private fun openSmsComposer(
        phone: String,
        message: String,
        onError: (String) -> Unit
    ) {
        val number = normalizePhone(phone)

        if (number.isBlank()) {
            onError("Phone number is missing.")
            return
        }

        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(number)}")
                putExtra("sms_body", message)
            }

            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                onError("No SMS application was found.")
            }
        } catch (e: Exception) {
            onError("Unable to open SMS: ${e.localizedMessage}")
        }
    }

    private fun buildOrderSms(
        orderId: String,
        service: String,
        destination: String,
        price: String
    ): String {
        return """
            ElijahDelivery
            Order Reference: $orderId
            Service: $service
            Destination: $destination
            Delivery Fee: $price
            Status: Pending

            Thank you for using ElijahDelivery.
        """.trimIndent()
    }

    // =========================================================
    // WHATSAPP
    // =========================================================

    private fun openWhatsApp(
        phone: String,
        message: String,
        onError: (String) -> Unit
    ) {
        val internationalPhone = toInternationalPhone(phone)

        if (internationalPhone.isBlank()) {
            onError("Invalid WhatsApp number.")
            return
        }

        try {
            val uri = Uri.parse(
                "https://wa.me/$internationalPhone?text=${Uri.encode(message)}"
            )
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: Exception) {
            onError("Could not open WhatsApp.")
        }
    }

    // =========================================================
    // NOTIFICATIONS
    // =========================================================

    private fun showSystemNotification(
        message: String,
        title: String = "ElijahDelivery",
        orderId: String? = null
    ) {
        val data = NotificationData(
            title = title,
            message = message,
            orderId = orderId
        )

        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingNotification = data
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
            return
        }

        postNotification(data)
    }

    private fun postNotification(data: NotificationData) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) return

        val currentId = notificationId++
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags =
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("notification_order_id", data.orderId)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            currentId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            this,
            ORDER_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(data.title)
            .setContentText(data.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(data.message))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .build()

        manager.notify(currentId, notification)
    }

    // =========================================================
    // NOTIFICATION CHANNELS
    // =========================================================

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val orderChannel = NotificationChannel(
                ORDER_CHANNEL_ID,
                "Order updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Order confirmations and delivery progress."
                enableVibration(true)
            }

            val generalChannel = NotificationChannel(
                GENERAL_CHANNEL_ID,
                "General notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General ElijahDelivery notifications."
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(orderChannel)
            manager.createNotificationChannel(generalChannel)
        }
    }

    // =========================================================
    // FIREBASE ERROR HANDLING
    // =========================================================

    private fun readableFirebaseError(error: Exception): String {
        return when {
            error.message?.contains("PERMISSION_DENIED", true) == true ->
                "Firebase permission denied. Check Firestore security rules."

            error.message?.contains("UNAVAILABLE", true) == true ->
                "Firebase is temporarily unavailable. Try again."

            error.message?.contains("network", true) == true ->
                "Network error. Check your internet connection."

            else -> error.localizedMessage ?: "Unknown Firebase error."
        }
    }

    // =========================================================
    // CONSTANTS
    // =========================================================

    companion object {
        const val ORDER_CHANNEL_ID = "elijahdelivery_orders"
        const val GENERAL_CHANNEL_ID = "elijahdelivery_general"
        const val SUPPORT_PHONE = "0732884216"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliveryHomeScreen(
    onPlaceOrder: (
        DeliveryService,
        String,
        String,
        (Result<String>) -> Unit
    ) -> Unit
) {
    var destination by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var selectedServiceTitle by rememberSaveable {
        mutableStateOf(deliveryServices.first().title)
    }
    var statusMessage by rememberSaveable {
        mutableStateOf("Choose a service and enter your delivery details.")
    }
    var isSubmitting by rememberSaveable { mutableStateOf(false) }

    val selectedService = deliveryServices.first { it.title == selectedServiceTitle }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ElijahDelivery", fontWeight = FontWeight.Bold)
                        Text(
                            "Fast, simple local delivery",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                },
                navigationIcon = {
                    Icon(
                        Icons.Default.DeliveryDining,
                        contentDescription = "Delivery",
                        modifier = Modifier.padding(horizontal = 12.dp),
                        tint = Color(0xFF176B4D)
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF176B4D)
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text(
                            "What can we deliver?",
                            color = Color.White,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Your neighbourhood, at your fingertips.",
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = destination,
                            onValueChange = { destination = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Enter delivery location") },
                            leadingIcon = {
                                Icon(Icons.Default.LocationOn, contentDescription = null)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Enter Ugandan phone number") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }
            }

            item {
                Text(
                    "Our services",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF17211C)
                )
            }

            items(deliveryServices) { service ->
                val isSelected = service.title == selectedServiceTitle
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) Color(0xFFEAF2EE) else Color.White
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Color(0xFFE6F3EC),
                                    RoundedCornerShape(14.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Icon(
                                Icons.Default.DeliveryDining,
                                contentDescription = null,
                                tint = Color(0xFF176B4D)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp)
                        ) {
                            Text(
                                service.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                service.description,
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                service.price,
                                color = Color(0xFF176B4D),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                        Button(onClick = { selectedServiceTitle = service.title }) {
                            Text(if (isSelected) "Selected" else "Select")
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        isSubmitting = true
                        statusMessage = "Submitting your order..."
                        onPlaceOrder(selectedService, destination, phone) { result ->
                            isSubmitting = false
                            result.fold(
                                onSuccess = { orderId ->
                                    statusMessage = "Order placed! Reference: $orderId"
                                },
                                onFailure = { error ->
                                    statusMessage = error.message
                                        ?: "Could not place your order. Please try again."
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSubmitting
                ) {
                    Text(if (isSubmitting) "Placing order..." else "Place order")
                }

                Spacer(Modifier.height(4.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFEAF2EE)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        statusMessage,
                        modifier = Modifier.padding(16.dp),
                        color = Color(0xFF176B4D),
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
