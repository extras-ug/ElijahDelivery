package com.elijahdelivery.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Comment(val author: String, val text: String)

private data class Post(
    val id: Int,
    val author: String,
    val handle: String,
    val time: String,
    val text: String,
    val likes: Int,
    val comments: List<Comment>,
    var liked: Boolean = false,
    var following: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SocialApp()
        }
    }
}

@Composable
private fun SocialApp() {
    var selectedTab by remember { mutableIntStateOf(0) }

    val posts = remember {
        mutableStateListOf(
            Post(1, "Maya Lin", "@mayalin", "12m", "A quiet morning, a strong coffee, and a new idea. What are you building today?", 184, listOf(Comment("Alex", "This sounds like a perfect start!"))),
            Post(2, "Jordan Miles", "@jordanm", "38m", "Small steps become visible progress. Keep going.", 96, listOf(Comment("Sam", "Needed this today."), Comment("Maya", "Exactly!"))),
            Post(3, "Nia Cole", "@niacole", "1h", "Made it outside for a sunset walk. Sometimes the best reset is already nearby.", 241, listOf(Comment("Leo", "Beautiful reminder")))
        )
    }

    MaterialTheme {
        Scaffold(
            containerColor = Color(0xFFF7F8FC),
            topBar = {
                if (selectedTab == 0) SocialTopBar()
            },
            bottomBar = { SocialBottomBar(selectedTab) { selectedTab = it } },
            floatingActionButton = {
                if (selectedTab == 0) {
                    FloatingActionButton(
                        onClick = {},
                        containerColor = Color(0xFF635BFF),
                        contentColor = Color.White,
                        shape = CircleShape
                    ) { Icon(Icons.Default.Add, contentDescription = "Create post") }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (selectedTab) {
                    0 -> FeedScreen(posts)
                    1 -> SearchScreen()
                    2 -> NotificationsScreen()
                    3 -> ProfileScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SocialTopBar() {
    TopAppBar(
        title = { Text("Social", fontWeight = FontWeight.ExtraBold, fontSize = 21.sp) },
        actions = {
            IconButton(onClick = {}) { Icon(Icons.Default.Search, contentDescription = "Search") }
            IconButton(onClick = {}) { Icon(Icons.Default.NotificationsNone, contentDescription = "Notifications") }
        }
    )
}

@Composable
private fun FeedScreen(posts: MutableList<Post>) {
    var postText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar("Y", Color(0xFF635BFF), 46.dp)
                    Spacer(Modifier.width(10.dp))
                    OutlinedTextField(
                        value = postText,
                        onValueChange = { postText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Share something...") },
                        shape = RoundedCornerShape(24.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color(0xFFE8E9F0))
                    )
                    if (postText.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        FilledTonalIconButton(onClick = {
                            posts.add(0, Post(posts.size + 1, "You", "@you", "now", postText, 0, emptyList()))
                            postText = ""
                        }) { Icon(Icons.Default.Send, contentDescription = "Post") }
                    }
                }
            }
        }

        items(posts, key = { it.id }) { post ->
            PostCard(post)
        }
    }
}

@Composable
private fun PostCard(post: Post) {
    var liked by remember(post.id) { mutableStateOf(post.liked) }
    var likeCount by remember(post.id) { mutableIntStateOf(post.likes) }
    var following by remember(post.id) { mutableStateOf(post.following) }
    var showComments by remember(post.id) { mutableStateOf(false) }
    var commentText by remember(post.id) { mutableStateOf("") }
    val comments = remember(post.id) { mutableStateListOf<Comment>().also { it.addAll(post.comments) } }

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.TopVertically) {
                Avatar(post.author.first().toString(), avatarColor(post.author), 44.dp)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.author, fontWeight = FontWeight.Bold)
                    Text("${post.handle} · ${post.time}", color = Color(0xFF8C8FA3), fontSize = 13.sp)
                }
                TextButton(onClick = { following = !following }) {
                    Text(if (following) "Following" else "Follow", color = if (following) Color(0xFF8C8FA3) else Color(0xFF635BFF))
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(post.text, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    liked = !liked
                    likeCount += if (liked) 1 else -1
                    post.liked = liked
                    post.likes = likeCount
                }) {
                    Icon(
                        if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (liked) Color(0xFFE84A72) else Color(0xFF777B8E)
                    )
                }
                Text(likeCount.toString(), color = Color(0xFF777B8E), fontSize = 13.sp)
                Spacer(Modifier.width(14.dp))
                IconButton(onClick = { showComments = !showComments }) {
                    Icon(Icons.Default.ModeComment, contentDescription = "Comments", tint = Color(0xFF777B8E))
                }
                Text(comments.size.toString(), color = Color(0xFF777B8E), fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {}) { Icon(Icons.Default.Share, contentDescription = "Share", tint = Color(0xFF777B8E)) }
            }

            if (showComments) {
                HorizontalDivider(color = Color(0xFFF0F1F5))
                comments.forEach { comment ->
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.TopVertically) {
                        Avatar(comment.author.first().toString(), avatarColor(comment.author), 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(comment.author, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(comment.text, fontSize = 13.sp)
                        }
                    }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Write a comment", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = {
                        if (commentText.isNotBlank()) {
                            comments.add(Comment("You", commentText.trim()))
                            commentText = ""
                        }
                    }) { Icon(Icons.Default.Send, contentDescription = "Send comment", tint = Color(0xFF635BFF)) }
                }
            }
        }
    }
}

@Composable
private fun Avatar(initial: String, color: Color, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) { Text(initial, color = Color.White, fontWeight = FontWeight.Bold) }
}

private fun avatarColor(name: String): Color = when (name.hashCode() and 3) {
    0 -> Color(0xFF635BFF)
    1 -> Color(0xFFEC6F66)
    2 -> Color(0xFF35A6A0)
    else -> Color(0xFF9B6DD6)
}

@Composable
private fun SearchScreen() {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Discover", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = "", onValueChange = {}, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search people and posts") }, leadingIcon = { Icon(Icons.Default.Search, null) },
            shape = RoundedCornerShape(24.dp)
        )
        Spacer(Modifier.height(24.dp))
        Text("Popular now", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        listOf("#Creativity", "#DailyLife", "#Tech", "#Community").forEach { tag ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Text(tag, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun NotificationsScreen() {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Notifications", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(16.dp))
        listOf("Maya liked your post", "Jordan started following you", "Nia commented: Beautiful!", "Alex shared your post").forEach { item ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, tint = Color(0xFF635BFF), contentDescription = null)
                    Spacer(Modifier.width(12.dp)); Text(item)
                }
            }
        }
    }
}

@Composable
private fun ProfileScreen() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(32.dp)); Avatar("Y", Color(0xFF635BFF), 88.dp)
        Spacer(Modifier.height(12.dp)); Text("Your Name", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("@you", color = Color(0xFF8C8FA3)); Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ProfileStat("128", "Posts"); ProfileStat("2.4k", "Followers"); ProfileStat("316", "Following")
        }
        Spacer(Modifier.height(20.dp)); Button(onClick = {}, shape = RoundedCornerShape(20.dp)) { Text("Edit profile") }
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp); Text(label, color = Color(0xFF8C8FA3), fontSize = 13.sp)
    }
}

@Composable
private fun SocialBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = Color.White) {
        val items = listOf(
            Icons.Default.Home to "Home",
            Icons.Default.Search to "Search",
            Icons.Default.Notifications to "Alerts",
            Icons.Default.Person to "Profile"
        )
        items.forEachIndexed { index, item ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = { Icon(item.first, contentDescription = item.second) },
                label = { Text(item.second) },
                colors = NavigationBarItemDefaults.colors(selectedIconColor = Color(0xFF635BFF), selectedTextColor = Color(0xFF635BFF), indicatorColor = Color(0xFFEAE9FF))
            )
        }
    }
}
