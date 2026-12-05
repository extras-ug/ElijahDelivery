package com.elijahdelivery.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import java.io.File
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

private data class ChatUser(
    val uid: String,
    val name: String,
    val photoUrl: String = "",
    val online: Boolean = false,
    val lastSeen: Timestamp? = null
)

private data class ChatMessage(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val text: String,
    val type: String,
    val mediaUrl: String,
    val status: String,
    val replyToText: String,
    val deleted: Boolean,
    val createdAt: Timestamp?
)

private data class RecentChat(
    val user: ChatUser,
    val lastMessage: String,
    val updatedAt: Timestamp?
)

private data class RecentChatRaw(val otherId: String, val lastMessage: String, val updatedAt: Timestamp?)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
        window.statusBarColor = android.graphics.Color.rgb(17, 27, 33)
        window.navigationBarColor = android.graphics.Color.rgb(17, 27, 33)
        setContent { FirebaseMessengerApp() }
    }

    override fun onStart() {
        super.onStart()
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .update(mapOf("online" to true, "lastSeen" to Timestamp.now()))
        }
    }

    override fun onStop() {
        FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .update(mapOf("online" to false, "lastSeen" to Timestamp.now()))
        }
        super.onStop()
    }
}

@Composable
private fun FirebaseMessengerApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val storage = remember { FirebaseStorage.getInstance() }
    var currentUid by remember { mutableStateOf(auth.currentUser?.uid) }
    var displayName by remember { mutableStateOf("") }
    var profilePhoto by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var users by remember { mutableStateOf<List<ChatUser>>(emptyList()) }
    var recentChats by remember { mutableStateOf<List<RecentChat>>(emptyList()) }
    var rawChats by remember { mutableStateOf<List<RecentChatRaw>>(emptyList()) }
    var selectedUser by remember { mutableStateOf<ChatUser?>(null) }
    var search by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val existing = auth.currentUser
        if (existing != null) {
            currentUid = existing.uid
            db.collection("users").document(existing.uid).get()
                .addOnSuccessListener { snap ->
                    displayName = snap.getString("name").orEmpty()
                    profilePhoto = snap.getString("photoUrl").orEmpty()
                    loading = false
                }.addOnFailureListener { error = it.localizedMessage; loading = false }
        } else {
            auth.signInAnonymously().addOnSuccessListener {
                currentUid = it.user?.uid
                loading = false
            }.addOnFailureListener { error = it.localizedMessage; loading = false }
        }
    }

    LaunchedEffect(currentUid) {
        val uid = currentUid ?: return@LaunchedEffect
        FirebaseMessagingToken.save(uid)
        db.collection("users").document(uid).update("online", true, "lastSeen", Timestamp.now())
    }

    LaunchedEffect(rawChats, users) {
        recentChats = rawChats.mapNotNull { raw ->
            val other = users.firstOrNull { it.uid == raw.otherId } ?: return@mapNotNull null
            RecentChat(other, raw.lastMessage, raw.updatedAt)
        }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
    }

    DisposableEffect(currentUid, displayName) {
        val uid = currentUid
        if (uid.isNullOrBlank() || displayName.isBlank()) onDispose { }
        else {
            val usersListener = db.collection("users").addSnapshotListener { snap, ex ->
                if (ex != null) error = ex.localizedMessage
                else users = snap?.documents.orEmpty().mapNotNull { doc ->
                    val name = doc.getString("name") ?: return@mapNotNull null
                    if (doc.id == uid) null else ChatUser(
                        doc.id, name, doc.getString("photoUrl").orEmpty(),
                        doc.getBoolean("online") ?: false, doc.getTimestamp("lastSeen")
                    )
                }.sortedBy { it.name.lowercase() }
            }
            val chatsListener = db.collection("chats").whereArrayContains("participants", uid)
                .addSnapshotListener { snap, ex ->
                    if (ex != null) error = ex.localizedMessage
                    else {
                        rawChats = snap?.documents.orEmpty().mapNotNull { chat ->
                            val participants = chat.get("participants") as? List<*> ?: return@mapNotNull null
                            val otherId = participants.filterIsInstance<String>().firstOrNull { it != uid } ?: return@mapNotNull null
                            RecentChatRaw(otherId, chat.getString("lastMessage").orEmpty(), chat.getTimestamp("updatedAt"))
                        }
                    }
                }
            onDispose { usersListener.remove(); chatsListener.remove() }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Green, secondary = BrightGreen, background = AppBackground, surface = SurfaceDark,
        onPrimary = Color.White, onSecondary = Color(0xFF071B16), onBackground = PrimaryText,
        onSurface = PrimaryText, error = Color(0xFFFF6B6B)
    )) {
        when {
            loading -> Box(Modifier.fillMaxSize().background(AppBackground), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Green) }
            currentUid.isNullOrBlank() -> ErrorScreen(error ?: "Could not sign in to Firebase.")
            displayName.isBlank() -> NameSetupScreen(nameInput, { nameInput = it }, error) {
                val clean = nameInput.trim()
                if (clean.length < 2) error = "Enter at least 2 characters."
                else db.collection("users").document(currentUid!!).set(mapOf(
                    "name" to clean, "photoUrl" to "", "online" to true,
                    "lastSeen" to Timestamp.now(), "createdAt" to Timestamp.now()
                )).addOnSuccessListener { displayName = clean; error = null }
                    .addOnFailureListener { error = it.localizedMessage }
            }
            selectedUser != null -> FirebaseChatScreen(currentUid!!, selectedUser!!, onBack = { selectedUser = null })
            else -> MessengerHome(
                uid = currentUid!!, myName = displayName, myPhoto = profilePhoto,
                users = users, chats = recentChats, search = search,
                onSearchChange = { search = it }, onOpenUser = { selectedUser = it },
                onPhotoChanged = { profilePhoto = it }, error = error
            )
        }
    }
}

private object FirebaseMessagingToken {
    fun save(uid: String) {
        com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("private").document("fcm").set(mapOf("token" to token))
        }
    }
}

@Composable
private fun NameSetupScreen(name: String, onNameChange: (String) -> Unit, error: String?, onContinue: () -> Unit) {
    Column(Modifier.fillMaxSize().background(AppBackground).padding(24.dp), verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Chat, null, tint = Green, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(18.dp))
        Text("Elijah Messenger", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Choose the name other people will see.", color = Muted)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(value = name, onValueChange = onNameChange, modifier = Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(18.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
        Text("Prototype accounts use anonymous Firebase sign-in.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessengerHome(
    uid: String, myName: String, myPhoto: String, users: List<ChatUser>, chats: List<RecentChat>,
    search: String, onSearchChange: (String) -> Unit, onOpenUser: (ChatUser) -> Unit,
    onPhotoChanged: (String) -> Unit, error: String?
) {
    val context = LocalContext.current
    val storage = remember { FirebaseStorage.getInstance() }
    var tab by remember { mutableStateOf("Chats") }
    var uploading by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            uploading = true
            storage.reference.child("profilePhotos/$uid/avatar_${System.currentTimeMillis()}.jpg").putFile(uri)
                .continueWithTask { task -> if (!task.isSuccessful) throw task.exception ?: Exception("Upload failed"); task.result.storage.downloadUrl }
                .addOnSuccessListener { url ->
                    FirebaseFirestore.getInstance().collection("users").document(uid).update("photoUrl", url.toString())
                    onPhotoChanged(url.toString()); uploading = false
                }.addOnFailureListener { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show(); uploading = false }
        }
    }
    Scaffold(containerColor = AppBackground, topBar = {
        Column(Modifier.background(SurfaceDark)) {
            TopAppBar(title = {
                Column { Text("Elijah Messenger", color = BrightGreen, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("$myName · private chats", color = Muted, fontSize = 10.sp) }
            }, actions = {
                if (uploading) CircularProgressIndicator(Modifier.size(22.dp), color = Green, strokeWidth = 2.dp)
                IconButton(onClick = { photoPicker.launch("image/*") }) {
                    if (myPhoto.isNotBlank()) AsyncImage(model = myPhoto, contentDescription = "Profile photo", modifier = Modifier.size(34.dp).clip(CircleShape))
                    else Icon(Icons.Default.AccountCircle, "Change profile photo", tint = Green)
                }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark))
            OutlinedTextField(value = search, onValueChange = onSearchChange, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), placeholder = { Text("Search chats or people") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, shape = RoundedCornerShape(26.dp))
            TabRow(selectedTabIndex = if (tab == "Chats") 0 else 1, containerColor = SurfaceDark, contentColor = Green) {
                listOf("Chats", "People").forEachIndexed { index, label -> Tab(selected = tab == label, onClick = { tab = label }, text = { Text(label) }) }
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(10.dp)) }
            if (tab == "Chats") {
                if (chats.isEmpty()) EmptyPanel("No conversations yet", "Open People and choose someone to start chatting.")
                else LazyColumn {
                    items(chats.filter { it.user.name.contains(search, true) || it.lastMessage.contains(search, true) }, key = { it.user.uid }) { chat ->
                        UserRow(chat.user, chat.lastMessage.ifBlank { "Start a conversation" }, onClick = { onOpenUser(chat.user) }, trailing = chat.updatedAt?.toDate()?.let { formatTime(it) }.orEmpty())
                    }
                }
            } else {
                val filtered = users.filter { it.name.contains(search, true) }
                if (filtered.isEmpty()) EmptyPanel("No other users yet", "Create a profile on another phone to test messaging.")
                else LazyColumn { items(filtered, key = { it.uid }) { user ->
                    UserRow(user, if (user.online) "online" else "Last seen ${formatLastSeen(user.lastSeen)}", onClick = { onOpenUser(user) }, trailing = "")
                } }
            }
        }
    }
}

@Composable
private fun UserRow(user: ChatUser, subtitle: String, onClick: () -> Unit, trailing: String) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(user.name, user.photoUrl, 50.dp, user.online)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(user.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(subtitle, color = if (user.online) BrightGreen else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing.isNotBlank()) Text(trailing, color = Muted, fontSize = 10.sp)
    }
    HorizontalDivider(color = Color(0xFF26353D), modifier = Modifier.padding(start = 78.dp))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
@Suppress("DEPRECATION")
private fun FirebaseChatScreen(me: String, other: ChatUser, onBack: () -> Unit) {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    val storage = remember { FirebaseStorage.getInstance() }
    val chatId = remember(me, other.uid) { listOf(me, other.uid).sorted().joinToString("_") }
    val chatRef = remember(chatId) { db.collection("chats").document(chatId) }
    var messages by remember(chatId) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var sendError by remember { mutableStateOf<String?>(null) }
    var typing by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<ChatMessage?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioFile by remember { mutableStateOf<File?>(null) }
    var otherOnline by remember(other.uid) { mutableStateOf(other.online) }
    var otherLastSeen by remember(other.uid) { mutableStateOf(other.lastSeen) }
    var otherPhoto by remember(other.uid) { mutableStateOf(other.photoUrl) }
    val listState = rememberLazyListState()

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) uploadMedia(uri, "image", me, other.uid, chatRef, storage) { uploading = it; sendError = null }
    }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            try {
                val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
                val mr: MediaRecorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
                mr.setAudioSource(MediaRecorder.AudioSource.MIC); mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); mr.setOutputFile(file.absolutePath); mr.prepare(); mr.start()
                recorder = mr; audioFile = file; recording = true
            } catch (e: Exception) { sendError = e.localizedMessage ?: "Could not start recording." }
        } else sendError = "Microphone permission is needed for voice messages."
    }

    DisposableEffect(other.uid) {
        val profileListener = db.collection("users").document(other.uid).addSnapshotListener { doc, _ ->
            otherOnline = doc?.getBoolean("online") ?: false
            otherLastSeen = doc?.getTimestamp("lastSeen")
            otherPhoto = doc?.getString("photoUrl").orEmpty()
        }
        onDispose { profileListener.remove() }
    }

    DisposableEffect(chatId) {
        val messagesListener: ListenerRegistration = chatRef.collection("messages").orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, exception ->
                if (exception != null) sendError = exception.localizedMessage
                else {
                    val newMessages = snapshot?.documents.orEmpty().map { doc -> ChatMessage(
                        doc.id, doc.getString("senderId").orEmpty(), doc.getString("receiverId").orEmpty(),
                        doc.getString("text").orEmpty(), doc.getString("type") ?: "text", doc.getString("mediaUrl").orEmpty(),
                        doc.getString("status") ?: "sent", doc.getString("replyToText").orEmpty(),
                        doc.getBoolean("deleted") ?: false, doc.getTimestamp("createdAt")
                    ) }
                    messages = newMessages
                    newMessages.filter { it.receiverId == me && it.status != "read" }.forEach { message ->
                        chatRef.collection("messages").document(message.id).update("status", "read", "readAt", Timestamp.now())
                    }
                }
            }
        val chatListener = chatRef.addSnapshotListener { snap, _ ->
            val typingMap = snap?.get("typing") as? Map<*, *>
            typing = typingMap?.get(other.uid) == true
        }
        onDispose { messagesListener.remove(); chatListener.remove(); recorder?.let { runCatching { it.stop(); it.release() } } }
    }

    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }
    LaunchedEffect(input) {
        chatRef.update("typing.$me", input.isNotBlank())
    }

    fun sendText() {
        val text = input.trim()
        if (text.isBlank()) return
        sendError = null
        val messageRef = chatRef.collection("messages").document()
        val message = hashMapOf<String, Any>(
            "senderId" to me, "receiverId" to other.uid, "text" to text, "type" to "text",
            "mediaUrl" to "", "status" to "sent", "replyToText" to (replyTo?.text ?: ""),
            "deleted" to false, "createdAt" to Timestamp.now()
        )
        db.runBatch { batch ->
            batch.set(chatRef, mapOf("participants" to listOf(me, other.uid).sorted(), "lastMessage" to text, "lastSenderId" to me, "updatedAt" to Timestamp.now()))
            batch.set(messageRef, message)
        }.addOnSuccessListener { input = ""; replyTo = null; chatRef.update("typing.$me", false) }
            .addOnFailureListener { sendError = it.localizedMessage ?: "Message could not be sent." }
    }

    fun sendAudioFile(file: File) {
        uploading = true
        val ref = storage.reference.child("chatMedia/$chatId/voice_${System.currentTimeMillis()}.m4a")
        chatRef.set(mapOf("participants" to listOf(me, other.uid).sorted()), com.google.firebase.firestore.SetOptions.merge())
            .continueWithTask { task -> if (!task.isSuccessful) throw task.exception ?: Exception("Chat setup failed"); ref.putFile(Uri.fromFile(file)) }
            .continueWithTask { task -> if (!task.isSuccessful) throw task.exception ?: Exception("Upload failed"); task.result.storage.downloadUrl }
            .addOnSuccessListener { url ->
                createMediaMessage(chatRef, me, other.uid, url.toString(), "audio", "Voice message", replyTo?.text)
                uploading = false; replyTo = null; file.delete()
            }.addOnFailureListener { sendError = it.localizedMessage; uploading = false }
    }

    Scaffold(containerColor = ChatBackground, topBar = {
        Row(Modifier.fillMaxWidth().height(66.dp).background(SurfaceDark).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
            Avatar(other.name, otherPhoto, 42.dp, otherOnline)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(other.name, fontWeight = FontWeight.Bold)
                Text(if (typing) "typing…" else if (otherOnline) "online" else "last seen ${formatLastSeen(otherLastSeen)}", color = if (typing || otherOnline) BrightGreen else Muted, fontSize = 11.sp)
            }
            IconButton(onClick = { Toast.makeText(context, "Voice/video calling is not configured yet.", Toast.LENGTH_SHORT).show() }) { Icon(Icons.Default.Call, "Call") }
            IconButton(onClick = { Toast.makeText(context, "More chat options", Toast.LENGTH_SHORT).show() }) { Icon(Icons.Default.MoreVert, "More") }
        }
    }, bottomBar = {
        Column(Modifier.background(AppBackground)) {
            replyTo?.let { msg -> Row(Modifier.fillMaxWidth().background(SurfaceDark).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Replying to ${if (msg.senderId == me) "yourself" else other.name}", color = Green, fontSize = 11.sp); Text(msg.text.ifBlank { "Attachment" }, color = Muted, maxLines = 1, fontSize = 12.sp) }
                IconButton(onClick = { replyTo = null }) { Icon(Icons.Default.Close, "Cancel reply") }
            } }
            Row(Modifier.fillMaxWidth().padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { mediaPicker.launch("image/*") }, enabled = !uploading) { Icon(Icons.Default.AttachFile, "Attach photo", tint = Muted) }
                Row(Modifier.weight(1f).clip(RoundedCornerShape(25.dp)).background(SurfaceDark).padding(horizontal = 13.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, color = PrimaryText), decorationBox = { inner -> Box { if (input.isEmpty()) Text("Message", color = Muted, fontSize = 15.sp); inner() } })
                    IconButton(onClick = {
                        if (!recording) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                            else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            try { recorder?.stop(); recorder?.release(); recorder = null; recording = false; audioFile?.let { sendAudioFile(it) } }
                            catch (e: Exception) { sendError = "Recording was too short. Try again."; recorder?.release(); recorder = null; recording = false; audioFile?.delete() }
                        }
                    }) { Icon(if (recording) Icons.Default.Stop else Icons.Default.Mic, if (recording) "Stop and send voice message" else "Record voice message", tint = if (recording) Color.Red else Muted) }
                }
                Spacer(Modifier.width(7.dp))
                FloatingActionButton(onClick = { sendText() }, modifier = Modifier.size(48.dp), shape = CircleShape, containerColor = Green, contentColor = Color.White) { Icon(Icons.Default.Send, "Send") }
            }
            if (uploading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Green)
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items(messages, key = { it.id }) { message ->
                    val mine = message.senderId == me
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Column(Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = if (mine) 12.dp else 3.dp, bottomEnd = if (mine) 3.dp else 12.dp))
                            .background(if (mine) SentBubble else SurfaceDark)
                            .combinedClickable(onClick = { replyTo = message }, onLongClick = {
                                if (mine && !message.deleted) chatRef.collection("messages").document(message.id).update(mapOf("text" to "This message was deleted", "type" to "text", "mediaUrl" to "", "deleted" to true, "deletedAt" to Timestamp.now()))
                            }).padding(horizontal = 11.dp, vertical = 8.dp)) {
                            if (message.replyToText.isNotBlank()) Text("↪ ${message.replyToText}", color = Color(0xFFB7D9D0), fontSize = 11.sp, maxLines = 1)
                            when {
                                message.deleted -> Text("This message was deleted", color = Muted, fontSize = 13.sp)
                                message.type == "image" -> AsyncImage(model = message.mediaUrl, contentDescription = "Shared photo", modifier = Modifier.widthIn(max = 260.dp).heightIn(max = 260.dp).clip(RoundedCornerShape(8.dp)))
                                message.type == "audio" -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GraphicEq, null, tint = BrightGreen)
                                    Text("  Voice message", color = PrimaryText, modifier = Modifier.clickable { openMedia(context, message.mediaUrl) })
                                }
                                else -> Text(message.text, color = PrimaryText, fontSize = 14.sp)
                            }
                            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                                Text(message.createdAt?.toDate()?.let { formatTime(it) } ?: "Sending…", color = Muted, fontSize = 10.sp)
                                if (mine) { Spacer(Modifier.width(4.dp)); Text(if (message.status == "read") "✓✓" else if (message.status == "delivered") "✓✓" else "✓", color = if (message.status == "read") Color(0xFF53BDEB) else Muted, fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }
            sendError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.sp, modifier = Modifier.padding(8.dp)) }
            Text("Tap a message to reply · Hold your message to delete", color = Muted, fontSize = 9.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 3.dp))
        }
    }
}

private fun uploadMedia(uri: Uri, type: String, me: String, receiver: String, chatRef: com.google.firebase.firestore.DocumentReference, storage: FirebaseStorage, setUploading: (Boolean) -> Unit) {
    setUploading(true)
    val chatId = chatRef.id
    val ref = storage.reference.child("chatMedia/$chatId/${System.currentTimeMillis()}.jpg")
    chatRef.set(mapOf("participants" to listOf(me, receiver).sorted()), com.google.firebase.firestore.SetOptions.merge())
        .continueWithTask { task -> if (!task.isSuccessful) throw task.exception ?: Exception("Chat setup failed"); ref.putFile(uri) }
        .continueWithTask { task -> if (!task.isSuccessful) throw task.exception ?: Exception("Upload failed"); task.result.storage.downloadUrl }
        .addOnSuccessListener { url -> createMediaMessage(chatRef, me, receiver, url.toString(), type, "Photo", null); setUploading(false) }
        .addOnFailureListener { setUploading(false) }
}

private fun createMediaMessage(chatRef: com.google.firebase.firestore.DocumentReference, me: String, receiver: String, url: String, type: String, preview: String, reply: String?) {
    val messageRef = chatRef.collection("messages").document()
    val batch = FirebaseFirestore.getInstance().batch()
    batch.set(chatRef, mapOf("participants" to listOf(me, receiver).sorted(), "lastMessage" to preview, "lastSenderId" to me, "updatedAt" to Timestamp.now()))
    batch.set(messageRef, mapOf("senderId" to me, "receiverId" to receiver, "text" to preview, "type" to type, "mediaUrl" to url, "status" to "sent", "replyToText" to (reply ?: ""), "deleted" to false, "createdAt" to Timestamp.now()))
    batch.commit()
}

private fun openMedia(context: android.content.Context, url: String) {
    try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(url))) }
    catch (_: Exception) { Toast.makeText(context, "Cannot open this audio file.", Toast.LENGTH_SHORT).show() }
}

@Composable
private fun Avatar(name: String, photoUrl: String, size: Dp, online: Boolean = false) {
    Box(Modifier.size(size)) {
        if (photoUrl.isNotBlank()) AsyncImage(model = photoUrl, contentDescription = "$name profile photo", modifier = Modifier.fillMaxSize().clip(CircleShape))
        else Box(Modifier.fillMaxSize().clip(CircleShape).background(Green), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        if (online) Box(Modifier.size(11.dp).align(Alignment.BottomEnd).clip(CircleShape).background(BrightGreen))
    }
}

@Composable
private fun EmptyPanel(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.ChatBubbleOutline, null, tint = Muted, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(10.dp)); Text(title, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ErrorScreen(message: String) {
    Box(Modifier.fillMaxSize().background(AppBackground).padding(24.dp), contentAlignment = Alignment.Center) { Text(message, color = MaterialTheme.colorScheme.error) }
}

private fun formatTime(date: Date): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
private fun formatLastSeen(timestamp: Timestamp?): String = timestamp?.toDate()?.let { formatTime(it) } ?: "recently"
