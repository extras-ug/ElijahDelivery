package com.elijahdelivery.app

import android.os.Bundle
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AppGreen = Color(0xFF075E54)
private val ChatGreen = Color(0xFFDCF8C6)
private val PageBackground = Color(0xFFF7F8F6)
private val MutedText = Color(0xFF667781)

private data class ChatMessage(
    val id: Long,
    val text: String,
    val time: String,
    val isMine: Boolean,
    val status: String = "sent"
)

private data class Contact(
    val id: Int,
    val name: String,
    val initials: String,
    val lastMessage: String,
    val lastTime: String,
    val unread: Int = 0,
    val online: Boolean = false,
    val color: Color,
    val messages: List<ChatMessage>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MessagingApp() }
    }
}

@Composable
private fun MessagingApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedContactId by remember { mutableIntStateOf(-1) }
    var searchQuery by remember { mutableStateOf("") }

    val contacts = remember {
        mutableStateListOf(
            Contact(
                1, "Maya Lin", "ML", "Are we still meeting today?", "12:42",
                unread = 2, online = true, color = Color(0xFFB56B80),
                messages = listOf(
                    ChatMessage(1, "Hey! How is your day going?", "12:30", false, "read"),
                    ChatMessage(2, "It's going well. How about yours?", "12:32", true, "read"),
                    ChatMessage(3, "Pretty good! Are we still meeting today?", "12:42", false)
                )
            ),
            Contact(
                2, "Jordan Miles", "JM", "That sounds great 👍", "11:18",
                online = true, color = Color(0xFF6688B8),
                messages = listOf(
                    ChatMessage(4, "I have finished the design.", "11:10", true, "read"),
                    ChatMessage(5, "That sounds great 👍", "11:18", false)
                )
            ),
            Contact(
                3, "Nia Cole", "NC", "Sent you the photos", "Yesterday",
                color = Color(0xFFB18A52),
                messages = listOf(
                    ChatMessage(6, "I will send the photos shortly.", "Yesterday", false),
                    ChatMessage(7, "Thank you!", "Yesterday", true, "read")
                )
            ),
            Contact(
                4, "Alex Morgan", "AM", "Call me when free", "Yesterday",
                unread = 1, color = Color(0xFF7B78B5),
                messages = listOf(
                    ChatMessage(8, "Call me when free", "Yesterday", false)
                )
            ),
            Contact(
                5, "Sam Taylor", "ST", "See you soon!", "Monday",
                color = Color(0xFF4D9B8C),
                messages = listOf(
                    ChatMessage(9, "See you soon!", "Monday", false)
                )
            )
        )
    }

    val selectedContact = contacts.find { it.id == selectedContactId }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AppGreen,
            secondary = Color(0xFF25D366),
            background = PageBackground,
            surface = Color.White
        )
    ) {
        if (selectedContact != null) {
            ChatScreen(
                contact = selectedContact,
                onBack = { selectedContactId = -1 },
                onSend = { message ->
                    val now = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                    val updatedMessages = selectedContact.messages + ChatMessage(
                        System.currentTimeMillis(), message, now, true, "sent"
                    )
                    val index = contacts.indexOfFirst { it.id == selectedContact.id }
                    if (index >= 0) {
                        contacts[index] = selectedContact.copy(
                            lastMessage = message,
                            lastTime = now,
                            unread = 0,
                            messages = updatedMessages
                        )
                    }
                }
            )
        } else {
            Scaffold(
                containerColor = PageBackground,
                topBar = {
                    MessagingTopBar(
                        title = when (selectedTab) {
                            0 -> "WhatsApp"
                            1 -> "Updates"
                            else -> "Calls"
                        },
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it }
                    )
                },
                bottomBar = {
                    MessagingBottomBar(selectedTab) { selectedTab = it }
                },
                floatingActionButton = {
                    if (selectedTab == 0) {
                        FloatingActionButton(
                            onClick = { searchQuery = "" },
                            containerColor = Color(0xFF25D366),
                            contentColor = Color.White
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = "New chat")
                        }
                    }
                }
            ) { padding ->
                when (selectedTab) {
                    0 -> ChatListScreen(
                        modifier = Modifier.padding(padding),
                        contacts = contacts,
                        searchQuery = searchQuery,
                        onOpenChat = { id ->
                            selectedContactId = id
                            val index = contacts.indexOfFirst { it.id == id }
                            if (index >= 0) contacts[index] = contacts[index].copy(unread = 0)
                        }
                    )
                    1 -> UpdatesScreen(Modifier.padding(padding))
                    else -> CallsScreen(Modifier.padding(padding))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessagingTopBar(
    title: String,
    searchQuery: String,
    onSearchChange: (String) -> Unit
) {
    Column(Modifier.background(Color.White)) {
        TopAppBar(
            title = {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppGreen)
            },
            actions = {
                IconButton(onClick = {}) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Camera")
                }
                IconButton(onClick = {}) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
        )
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
            placeholder = { Text("Search chats") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                unfocusedContainerColor = PageBackground,
                focusedContainerColor = PageBackground
            )
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChatListScreen(
    modifier: Modifier = Modifier,
    contacts: List<Contact>,
    searchQuery: String,
    onOpenChat: (Int) -> Unit
) {
    val filtered = contacts.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
            it.lastMessage.contains(searchQuery, ignoreCase = true)
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("CHATS", color = AppGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text("Messages are private", color = MutedText, fontSize = 11.sp)
        }

        LazyColumn(contentPadding = PaddingValues(bottom = 90.dp)) {
            items(filtered, key = { it.id }) { contact ->
                ChatRow(contact = contact, onClick = { onOpenChat(contact.id) })
            }
        }
    }
}

@Composable
private fun ChatRow(contact: Contact, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Avatar(contact.initials, contact.color, 54.dp)
            if (contact.online) {
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF25D366))
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(contact.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text(contact.lastTime, color = if (contact.unread > 0) AppGreen else MutedText, fontSize = 11.sp)
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    contact.lastMessage,
                    color = MutedText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (contact.unread > 0) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.size(21.dp).clip(CircleShape).background(Color(0xFF25D366)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(contact.unread.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 83.dp),
        color = Color(0xFFF0F1F0),
        thickness = 0.7.dp
    )
}

@Composable
private fun ChatScreen(
    contact: Contact,
    onBack: () -> Unit,
    onSend: (String) -> Unit
) {
    var messageText by remember(contact.id) { mutableStateOf("") }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(contact.messages.size) {
        if (contact.messages.isNotEmpty()) {
            listState.animateScrollToItem(contact.messages.size - 1)
        }
    }

    Scaffold(
        containerColor = Color(0xFFECE5DD),
        topBar = {
            Row(
                Modifier.fillMaxWidth().background(Color.White).height(64.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
                Avatar(contact.initials, contact.color, 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(contact.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(if (contact.online) "online" else "tap here for contact info", color = MutedText, fontSize = 11.sp)
                }
                IconButton(onClick = {}) { Icon(Icons.Default.Videocam, contentDescription = "Video call") }
                IconButton(onClick = {}) { Icon(Icons.Default.Call, contentDescription = "Voice call") }
                IconButton(onClick = {}) { Icon(Icons.Default.MoreVert, contentDescription = "More") }
            }
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFF7F7F7)).padding(horizontal = 7.dp, vertical = 7.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box {
                    IconButton(onClick = { showAttachmentMenu = true }) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach", tint = MutedText)
                    }
                    DropdownMenu(
                        expanded = showAttachmentMenu,
                        onDismissRequest = { showAttachmentMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Document") },
                            leadingIcon = { Icon(Icons.Default.Description, null) },
                            onClick = { showAttachmentMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Gallery") },
                            leadingIcon = { Icon(Icons.Default.Image, null) },
                            onClick = { showAttachmentMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Location") },
                            leadingIcon = { Icon(Icons.Default.LocationOn, null) },
                            onClick = { showAttachmentMenu = false }
                        )
                    }
                }
                Row(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.White)
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.EmojiEmotions, contentDescription = "Emoji", tint = MutedText)
                    Spacer(Modifier.width(9.dp))
                    BasicTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(fontSize = 15.sp, color = Color(0xFF202C33)),
                        decorationBox = { inner ->
                            Box {
                                if (messageText.isEmpty()) {
                                    Text("Message", color = MutedText, fontSize = 15.sp)
                                }
                                inner()
                            }
                        }
                    )
                    Icon(Icons.Default.CameraAlt, contentDescription = "Camera", tint = MutedText)
                }
                Spacer(Modifier.width(6.dp))
                FloatingActionButton(
                    onClick = {
                        val clean = messageText.trim()
                        if (clean.isNotEmpty()) {
                            onSend(clean)
                            messageText = ""
                        }
                    },
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    containerColor = AppGreen,
                    contentColor = Color.White
                ) {
                    Icon(
                        if (messageText.isBlank()) Icons.Default.Mic else Icons.Default.Send,
                        contentDescription = if (messageText.isBlank()) "Voice message" else "Send message"
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "Messages are shown in this conversation",
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFFF4D6)).padding(horizontal = 10.dp, vertical = 6.dp),
                        color = Color(0xFF7A6A43),
                        fontSize = 10.sp
                    )
                }
            }
            items(contact.messages, key = { it.id }) { message ->
                MessageBubble(message)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            Modifier.widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 12.dp,
                        topEnd = 12.dp,
                        bottomStart = if (message.isMine) 12.dp else 3.dp,
                        bottomEnd = if (message.isMine) 3.dp else 12.dp
                    )
                )
                .background(if (message.isMine) ChatGreen else Color.White)
                .padding(start = 11.dp, end = 9.dp, top = 8.dp, bottom = 6.dp)
        ) {
            Text(message.text, color = Color(0xFF202C33), fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(3.dp))
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(message.time, color = MutedText, fontSize = 10.sp)
                if (message.isMine) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.DoneAll,
                        contentDescription = message.status,
                        tint = if (message.status == "read") Color(0xFF34B7F1) else MutedText,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdatesScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(PageBackground).padding(16.dp)) {
        Text("Status", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar("Y", AppGreen, 54.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("My status", fontWeight = FontWeight.SemiBold)
                Text("Tap to add a status update", color = MutedText, fontSize = 12.sp)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = {}) {
                Icon(Icons.Default.AddCircle, contentDescription = "Add status", tint = AppGreen)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Recent updates", color = AppGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Text("Status updates from your contacts will appear here.", color = MutedText, fontSize = 13.sp)
    }
}

@Composable
private fun CallsScreen(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(PageBackground).padding(16.dp)) {
        Text("Calls", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFE1F2E8)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Link, contentDescription = null, tint = AppGreen)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Create call link", fontWeight = FontWeight.SemiBold)
                Text("Share a link for your WhatsApp call", color = MutedText, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Recent", color = AppGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Text("Your recent calls will appear here.", color = MutedText, fontSize = 13.sp)
    }
}

@Composable
private fun MessagingBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = Color.White) {
        val tabs = listOf(
            Triple(Icons.Default.Chat, "Chats", 0),
            Triple(Icons.Default.Circle, "Updates", 1),
            Triple(Icons.Default.Call, "Calls", 2)
        )
        tabs.forEach { (icon, label, index) ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AppGreen,
                    selectedTextColor = AppGreen,
                    indicatorColor = Color(0xFFE2F2E9),
                    unselectedIconColor = MutedText,
                    unselectedTextColor = MutedText
                )
            )
        }
    }
}

@Composable
private fun Avatar(initials: String, color: Color, size: androidx.compose.ui.unit.Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}
