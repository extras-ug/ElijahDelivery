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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
            if (granted && message != null) {
                postSystemNotification(message)
            }
        }
        createNotificationChannel()

        setContent {
            MaterialTheme {
                Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = Color(0xFFF7F8FA)
                ) {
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
            return
        }
        postSystemNotification(message)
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

        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(nextNotificationId++, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Delivery updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Updates when you search for or select a delivery service."
            }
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
    val category: String,
    val estimate: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliveryHomeScreen(onSystemNotification: (String) -> Unit) {
    var destination by rememberSaveable { mutableStateOf("") }
    var selectedMessage by rememberSaveable { mutableStateOf("Choose a service to get started.") }
    var notificationMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var favoriteServices by rememberSaveable { mutableStateOf(setOf<String>()) }
    var selectedServiceTitle by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(notificationMessage) {
        if (notificationMessage != null) {
            delay(3_000)
            notificationMessage = null
        }
    }

    val services = listOf(
        DeliveryService("Food delivery", "Meals from nearby restaurants", "From UGX 3,000", "Food", "25–40 min"),
        DeliveryService("Parcel delivery", "Send packages across town", "From UGX 5,000", "Parcels", "45–90 min"),
        DeliveryService("Shopping delivery", "Everyday items delivered to you", "From UGX 4,000", "Shopping", "30–60 min")
    )
    val categories = listOf("All", "Food", "Parcels", "Shopping")
    val visibleServices = services.filter { service ->
        (selectedCategory == "All" || service.category == selectedCategory) &&
            (!favoritesOnly || service.title in favoriteServices)
    }
    val selectedService = services.firstOrNull { it.title == selectedServiceTitle }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("ElijahDelivery", fontWeight = FontWeight.Bold)
                            Text("Fast, simple local delivery", fontSize = 12.sp, color = Color.Gray)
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
                            Button(
                                onClick = {
                                    selectedMessage = if (destination.isBlank()) {
                                        "Please enter a delivery location first."
                                    } else {
                                        "Delivery location saved: ${destination.trim()}. Choose a service below."
                                    }
                                    notificationMessage = selectedMessage
                                    if (destination.isNotBlank()) onSystemNotification(selectedMessage)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Text("  Save delivery location")
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Our services",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF17211C)
                        )
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("Favorites") },
                            leadingIcon = {
                                Icon(
                                    if (favoritesOnly) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = null
                                )
                            }
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category) }
                            )
                        }
                    }
                }

                if (visibleServices.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Text(
                                "No saved favorites in this category yet. Tap the heart on a service to save it.",
                                modifier = Modifier.padding(18.dp),
                                color = Color.Gray
                            )
                        }
                    }
                }

                items(visibleServices, key = { it.title }) { service ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFFE6F3EC), RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalShipping,
                                    contentDescription = null,
                                    tint = Color(0xFF176B4D)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 12.dp)
                            ) {
                                Text(service.title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(service.description, color = Color.Gray, fontSize = 13.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    service.price,
                                    color = Color(0xFF176B4D),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text("Estimated time: ${service.estimate}", color = Color.Gray, fontSize = 12.sp)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(
                                    onClick = {
                                        favoriteServices = if (service.title in favoriteServices) {
                                            favoriteServices - service.title
                                        } else {
                                            favoriteServices + service.title
                                        }
                                    }
                                ) {
                                    Icon(
                                        if (service.title in favoriteServices) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = if (service.title in favoriteServices) "Remove ${service.title} from favorites" else "Add ${service.title} to favorites",
                                        tint = if (service.title in favoriteServices) Color(0xFF176B4D) else Color.Gray
                                    )
                                }
                                Button(
                                    onClick = {
                                        selectedServiceTitle = service.title
                                        selectedMessage = "${service.title} selected. Add a location to prepare your demo order."
                                        notificationMessage = selectedMessage
                                    }
                                ) {
                                    Text(if (selectedServiceTitle == service.title) "Selected" else "Choose")
                                }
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
                                Text("Your selection", fontWeight = FontWeight.Bold, color = Color(0xFF176B4D))
                                Spacer(Modifier.height(4.dp))
                                Text("${selectedService.title} · ${selectedService.estimate}")
                                Text(selectedService.price, color = Color.Gray, fontSize = 13.sp)
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        selectedMessage = if (destination.isBlank()) {
                                            "Add a delivery location before preparing your order."
                                        } else {
                                            "Demo order prepared: ${selectedService.title} to ${destination.trim()}. Connect a delivery backend to place real orders."
                                        }
                                        notificationMessage = selectedMessage
                                        if (destination.isNotBlank()) onSystemNotification(selectedMessage)
                                    }
                                ) {
                                    Text("Prepare demo order")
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
                        Text(
                            selectedMessage,
                            modifier = Modifier.padding(16.dp),
                            color = Color(0xFF176B4D),
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }

        AnimatedVisibility(
            visible = notificationMessage != null,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 76.dp, start = 16.dp, end = 16.dp),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF176B4D), CircleShape)
                            .padding(9.dp)
                    ) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = "Notification",
                            tint = Color.White
                        )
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
