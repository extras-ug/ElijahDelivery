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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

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

        // Keep your existing Compose UI here.
        // No UI redesign is required.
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
                            Exception(
                                readableFirebaseError(exception)
                            )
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
                                IllegalStateException(
                                    "Authentication failed."
                                )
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

            val intent = Intent(Intent.ACTION_VIEW, uri)

            startActivity(intent)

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

        val openAppIntent = Intent(
            this,
            MainActivity::class.java
        ).apply {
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
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(data.message)
            )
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

            val manager =
                getSystemService(NotificationManager::class.java)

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

            else ->
                error.localizedMessage ?: "Unknown Firebase error."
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
