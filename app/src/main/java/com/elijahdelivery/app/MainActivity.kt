package com.elijahdelivery.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.graphics.toArgb
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.messaging.FirebaseMessaging
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Green = Color(0xFF00A884)
private val BrightGreen = Color(0xFF25D366)
private val SentBubble = Color(0xFF005C4B)
private val ChatBackground = Color(0xFF0B141A)
private val Muted = Color(0xFF8696A0)
private val AppBackground = Color(0xFF111B21)
private val SurfaceDark = Color(0xFF202C33)
private val PrimaryText = Color(0xFFE9EDEF)

data class ChatUser(
    val uid: String = "",
    val name: String = ""
)

data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                1001
            )
        }

        window.statusBarColor = Color(0xFF111B21).toArgb()
        window.navigationBarColor = Color(0xFF111B21).toArgb()
        setContent { FirebaseMessengerApp() }
    }
}

@Composable
private fun FirebaseMessengerApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var currentUid by remember { mutableStateOf(auth.currentUser?.uid) }
    var displayName by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var users by remember { mutableStateOf<List<ChatUser>>(emptyList()) }
    var selectedUser by remember { mutableStateOf<ChatUser?>(null) }
    var search by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    // Anonymous sign-in gives each installation a Firebase UID for the prototype.
    // Replace this with phone/email sign-in before a public production launch.
    LaunchedEffect(Unit) {
        val existing = auth.currentUser
        if (existing != null) {
            currentUid = existing.uid
            db.collection("users").document(existing.uid).get()
                .addOnSuccessListener { snapshot ->
                    displayName = snapshot.getString("name").orEmpty()
                    loading = false
                }
                .addOnFailureListener {
                    error = it.localizedMessage
                    loading = false
                }
        } else {
            auth.signInAnonymously()
                .addOnSuccessListener {
                    currentUid = it.user?.uid
                    loading = false
                }
                .addOnFailureListener {
                    error = it.localizedMessage
                    loading = false
                }
        }
    }

    // Store the current device token in a private profile document.
    // Keeping it separate prevents other users from reading notification tokens.
    LaunchedEffect(currentUid, displayName) {
        val uid = currentUid
        if (!uid.isNullOrBlank() && displayName.isNotBlank()) {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    db.collection("users").document(uid)
                        .collection("private").document("fcm")
                        .set(mapOf("token" to token))
                }
        }
    }

    // Keep the directory live so other registered app users appear automatically.
    DisposableEffect(currentUid, displayName) {
        if (currentUid.isNullOrBlank() || displayName.isBlank()) {
            onDispose { }
        } else {
            val registration = db.collection("users")
                .addSnapshotListener { snapshot, exception ->
                    if (exception != null) {
                        error = exception.localizedMessage
                    } else {
                        users = snapshot?.documents.orEmpty().mapNotNull { doc ->
                            val name = doc.getString("name") ?: return@mapNotNull null
                            ChatUser(doc.id, name)
                        }.filter { it.uid != currentUid }.sortedBy { it.name.lowercase() }
                    }
                }
            onDispose { registration.remove() }
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Green,
            secondary = BrightGreen,
            background = AppBackground,
            surface = SurfaceDark,
            onPrimary = Color.White,
            onSecondary = Color(0xFF071B16),
            onBackground = PrimaryText,
            onSurface = PrimaryText,
            error = Color(0xFFFF6B6B)
        )
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Green)
            }
            currentUid.isNullOrBlank() -> ErrorScreen(error ?: "Could not sign in to Firebase.")
            displayName.isBlank() -> NameSetupScreen(
                name = nameInput,
                onNameChange = { nameInput = it },
                error = error,
                onContinue = {
                    val cleanName = nameInput.trim()
                    if (cleanName.length < 2) {
                        error = "Enter a name with at least 2 characters."
                    } else {
                        val uid = currentUid
                        if (uid.isNullOrBlank()) {
                            error = "Your sign-in is not ready. Please restart the app."
                        } else {
                            val profile = hashMapOf(
                                "name" to cleanName,
                                "createdAt" to Timestamp.now()
                            )
                            db.collection("users").document(uid).set(profile)
                                .addOnSuccessListener {
                                    displayName = cleanName
                                    error = null
                                }
                                .addOnFailureListener { error = it.localizedMessage }
                        }
                    }
                }
            )
            selectedUser != null -> FirebaseChatScreen(
                me = currentUid!!,
                other = selectedUser!!,
                onBack = { selectedUser = null }
            )
            else -> MessengerHome(
                myName = displayName,
                users = users,
                search = search,
                onSearchChange = { search = it },
                onOpenUser = { selectedUser = it },
                error = error
            )
        }
    }
}

@Composable
private fun NameSetupScreen(
    name: String,
    onNameChange: (String) -> Unit,
    error: String?,
    onContinue: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(AppBackground).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Chat, contentDescription = null, tint = Green, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(18.dp))
        Text("Welcome to Messenger", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Choose the name other people will see.", color = Muted)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Your display name") },
            singleLine = true
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Spacer(Modifier.height(18.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text("Continue")
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Prototype sign-in uses an anonymous Firebase account on this device.",
            color = Muted,
            fontSize = 11.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessengerHome(
    myName: String,
    users: List<ChatUser>,
    search: String,
    onSearchChange: (String) -> Unit,
    onOpenUser: (ChatUser) -> Unit,
    error: String?
) {
    Scaffold(
        containerColor = AppBackground,
        topBar = {
            Column(Modifier.background(SurfaceDark)) {
                TopAppBar(
                    title = {
                        Column {
                            Text("Messenger", color = BrightGreen, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                            Text("Signed in as $myName", color = Muted, fontSize = 10.sp)
                        }
                    },
                    actions = {
                        IconButton(onClick = {}) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                    placeholder = { Text("Search people") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(26.dp)
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (error != null) {
                Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
            }
            Text(
                "PEOPLE",
                color = Green,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            if (users.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PeopleOutline, contentDescription = null, tint = Muted, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No other users yet", fontWeight = FontWeight.SemiBold)
                    Text("Install the app on another phone and create a profile to test messaging.", color = Muted, fontSize = 12.sp)
                }
            } else {
                LazyColumn {
                    items(users.filter { it.name.contains(search, ignoreCase = true) }, key = { it.uid }) { user ->
                        Row(
                            Modifier.fillMaxWidth().background(AppBackground)
                                .clickable { onOpenUser(user) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(user.name.take(1).uppercase(), 50.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(user.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text("Tap to start a conversation", color = Muted, fontSize = 12.sp)
                            }
                            Icon(Icons.Default.ChatBubbleOutline, contentDescription = "Message", tint = Green)
                        }
                        HorizontalDivider(color = Color(0xFF26353D), modifier = Modifier.padding(start = 78.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FirebaseChatScreen(me: String, other: ChatUser, onBack: () -> Unit) {
    val db = remember { FirebaseFirestore.getInstance() }
    val chatId = remember(me, other.uid) { listOf(me, other.uid).sorted().joinToString("_") }
    var messages by remember(chatId) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var sendError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    DisposableEffect(chatId) {
        val listener: ListenerRegistration = db.collection("chats").document(chatId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, exception ->
                if (exception != null) {
                    sendError = exception.localizedMessage
                } else {
                    messages = snapshot?.documents.orEmpty().map { doc ->
                        ChatMessage(
                            id = doc.id,
                            senderId = doc.getString("senderId").orEmpty(),
                            receiverId = doc.getString("receiverId").orEmpty(),
                            text = doc.getString("text").orEmpty(),
                            createdAt = doc.getTimestamp("createdAt")
                        )
                    }
                }
            }
        onDispose { listener.remove() }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        containerColor = ChatBackground,
        topBar = {
            Row(
                Modifier.fillMaxWidth().height(62.dp).background(SurfaceDark).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                Avatar(other.name.take(1).uppercase(), 40.dp)
                Spacer(Modifier.width(10.dp))
                Text(other.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = {}) { Icon(Icons.Default.Call, contentDescription = "Call") }
                IconButton(onClick = {}) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
            }
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(AppBackground).padding(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(25.dp)).background(SurfaceDark)
                        .padding(horizontal = 13.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.EmojiEmotions, contentDescription = "Emoji", tint = Muted)
                    Spacer(Modifier.width(9.dp))
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, color = PrimaryText),
                        decorationBox = { inner ->
                            Box {
                                if (input.isEmpty()) Text("Message", color = Muted, fontSize = 15.sp)
                                inner()
                            }
                        }
                    )
                    Icon(Icons.Default.AttachFile, contentDescription = "Attachment", tint = Muted)
                }
                Spacer(Modifier.width(7.dp))
                FloatingActionButton(
                    onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            sendError = null
                            val chatRef = db.collection("chats").document(chatId)
                            val message = hashMapOf(
                                "senderId" to me,
                                "receiverId" to other.uid,
                                "text" to text,
                                "createdAt" to Timestamp.now()
                            )
                            val participants = listOf(me, other.uid)
                            db.runBatch { batch ->
                                batch.set(
                                    chatRef,
                                    mapOf(
                                        "participants" to participants,
                                        "lastMessage" to text,
                                        "lastSenderId" to me,
                                        "updatedAt" to Timestamp.now()
                                    )
                                )
                                batch.set(chatRef.collection("messages").document(), message)
                            }.addOnSuccessListener {
                                input = ""
                            }.addOnFailureListener {
                                sendError = it.localizedMessage ?: "Message could not be sent."
                            }
                        }
                    },
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    containerColor = Green,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Send")
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val mine = message.senderId == me
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            Modifier.widthIn(max = 300.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 12.dp, topEnd = 12.dp,
                                        bottomStart = if (mine) 12.dp else 3.dp,
                                        bottomEnd = if (mine) 3.dp else 12.dp
                                    )
                                )
                                .background(if (mine) SentBubble else SurfaceDark)
                                .padding(horizontal = 11.dp, vertical = 8.dp)
                        ) {
                            Text(message.text, color = PrimaryText, fontSize = 14.sp)
                            Text(
                                message.createdAt?.toDate()?.let {
                                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(it)
                                } ?: "Sending…",
                                color = Muted,
                                fontSize = 10.sp,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }
            if (sendError != null) {
                Text(sendError!!, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
            }
        }
    }
}

@Composable
private fun Avatar(initial: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Green),
        contentAlignment = Alignment.Center
    ) {
        Text(initial, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun ErrorScreen(message: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.error)
    }
}
