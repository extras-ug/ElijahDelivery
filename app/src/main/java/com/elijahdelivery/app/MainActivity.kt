package com.elijahdelivery.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.Search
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
                    DeliveryHomeScreen(onSystemNotification = ::showSystemNotification)
                }
            }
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
            .setContentTitle("ElijahDelivery Demo")
            .setContentText(message)
            .setStyle(Notification.BigTextStyle().bigText(message))
            .setColor(android.graphics.Color.rgb(23, 107, 77))
            .setAutoCancel(true)
            .build()

        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(nextNotificationId++, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Demo delivery updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Updates for demo delivery orders." }
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private companion object {
        const val NOTIFICATION_CHANNEL_ID = "delivery_updates"
    }
}

private data class DeliveryService(
    val title: String,
    val description: String,
    val price: String,
    val category: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliveryHomeScreen(onSystemNotification: (String) -> Unit) {
    var destination by rememberSaveable { mutableStateOf("") }
    var selectedMessage by rememberSaveable { mutableStateOf("Choose a service to start a demo order.") }
    var notificationMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedServiceTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var demoOrderPlaced by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(notificationMessage) {
        if (notificationMessage != null) {
            delay(3_000)
            notificationMessage = null
        }
    }

    val services = listOf(
        DeliveryService("Food delivery", "Meals from nearby restaurants", "UGX 3,000", "Food"),
        DeliveryService("Parcel delivery", "Send packages across town", "UGX 5,000", "Parcel"),
        DeliveryService("Shopping delivery", "Everyday items delivered to you", "UGX 4,000", "Shopping")
    )
    val selectedService = services.firstOrNull { it.title == selectedServiceTitle }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("ElijahDelivery Demo", fontWeight = FontWeight.Bold)
                            Text("Local delivery demonstration", fontSize = 12.sp, color = Color.Gray)
                        }
                    },
                    navigationIcon = {
                        Icon(
                            Icons.Default.LocalShipping,
                            contentDescription = "Local delivery",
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
                    Spacer(Modifier.height(4.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF176B4D)),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text("What can we deliver?", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("Try the complete demo order experience.", color = Color.White.copy(alpha = 0.88f))
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(
                                value = destination,
                                onValueChange = { destination = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Enter demo delivery location") },
                                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    selectedMessage = if (destination.isBlank()) {
                                        "Please enter a demo delivery location."
                                    } else {
                                        "Demo location saved: ${destination.trim()}"
                                    }
                                    notificationMessage = selectedMessage
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Text("  Save demo location")
                            }
                        }
                    }
                }

                item {
                    Text("Choose a delivery", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF17211C))
                }

                items(services) { service ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.background(Color(0xFFE6F3EC), RoundedCornerShape(14.dp)).padding(12.dp)
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = Color(0xFF176B4D))
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(service.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(service.description, color = Color.Gray, fontSize = 13.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(service.price, color = Color(0xFF176B4D), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            Button(onClick = {
                                selectedServiceTitle = service.title
                                demoOrderPlaced = false
                                selectedMessage = "${service.title} selected."
                                notificationMessage = selectedMessage
                            }) {
                                Text(if (selectedServiceTitle == service.title) "Selected" else "Choose")
                            }
                        }
                    }
                }

                if (selectedService != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF2EE)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Demo order summary", fontWeight = FontWeight.Bold, color = Color(0xFF176B4D))
                                Spacer(Modifier.height(6.dp))
                                Text(selectedService.title)
                                Text("Delivery to: ${destination.ifBlank { "Location not entered" }}", color = Color.Gray, fontSize = 13.sp)
                                Text(selectedService.price, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = destination.isNotBlank() && !demoOrderPlaced,
                                    onClick = {
                                        demoOrderPlaced = true
                                        selectedMessage = "Demo order placed! ${selectedService.title} to ${destination.trim()}."
                                        notificationMessage = selectedMessage
                                        onSystemNotification(selectedMessage)
                                    }
                                ) {
                                    Text(if (demoOrderPlaced) "Demo order placed" else "Place demo order")
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(selectedMessage, modifier = Modifier.padding(16.dp), color = Color(0xFF176B4D), fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = notificationMessage != null,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 76.dp, start = 16.dp, end = 16.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.background(Color(0xFF176B4D), CircleShape).padding(9.dp)) {
                        Icon(Icons.Default.Notifications, contentDescription = "Notification", tint = Color.White)
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text("ElijahDelivery Demo", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(notificationMessage.orEmpty(), color = Color.DarkGray, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
