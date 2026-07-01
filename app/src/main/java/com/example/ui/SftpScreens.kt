package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FileNode
import com.example.data.SftpProfile
import com.example.ssh.ConnectionState
import com.example.ssh.SshManager
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun SftpAppContent(viewModel: SftpViewModel) {
    val context = LocalContext.current
    var isSplashing by remember { mutableStateOf(true) }

    if (isSplashing) {
        SplashScreen(onFinish = { isSplashing = false })
    } else {
        SftpAppMainContent(viewModel = viewModel)
    }
}

@Composable
fun SftpAppMainContent(viewModel: SftpViewModel) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(0) }
    
    val prefs = remember { context.getSharedPreferences("elaina_sftp_prefs", Context.MODE_PRIVATE) }
    var showWelcome by remember { mutableStateOf(!prefs.getBoolean("welcome_shown", false)) }

    // Handle Alerts / Toasts from SshManager
    LaunchedEffect(Unit) {
        viewModel.uiAlert.collectLatest { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        bottomBar = {
            if (viewModel.activeEditorFile == null && viewModel.currentScreen != Screen.TERMINAL) {
                NavigationBar(
                    containerColor = DarkSurface
                ) {
                    NavigationBarItem(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        icon = { Icon(Icons.Default.Dns, contentDescription = "Koneksi", modifier = Modifier.size(20.dp)) },
                        label = { Text("Koneksi", fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = Color.White,
                            indicatorColor = Color.White,
                            unselectedIconColor = SlateGray,
                            unselectedTextColor = SlateGray
                        )
                    )
                    NavigationBarItem(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        icon = { Icon(Icons.Default.Info, contentDescription = "Info", modifier = Modifier.size(20.dp)) },
                        label = { Text("Info", fontSize = 10.sp, fontFamily = FontFamily.Monospace) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = Color.White,
                            indicatorColor = Color.White,
                            unselectedIconColor = SlateGray,
                            unselectedTextColor = SlateGray
                        )
                    )
                }
            }
        },
        containerColor = PitchBlack
    ) { paddingValues ->
        val layoutDirection = LocalLayoutDirection.current
        val isTerminalOrEditor = viewModel.activeEditorFile != null || viewModel.currentScreen == Screen.TERMINAL
        val finalPadding = if (isTerminalOrEditor) {
            PaddingValues(
                top = paddingValues.calculateTopPadding(),
                bottom = 0.dp,
                start = paddingValues.calculateStartPadding(layoutDirection),
                end = paddingValues.calculateEndPadding(layoutDirection)
            )
        } else {
            paddingValues
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(finalPadding)
        ) {
            if (activeTab == 0) {
                when (viewModel.currentScreen) {
                    Screen.PROFILE_LIST -> {
                        ProfileListScreen(viewModel)
                    }
                    Screen.TERMINAL -> {
                        TerminalScreen(viewModel)
                    }
                }
            } else {
                DeveloperInfoScreen()
            }

            // Add/Edit Profile Dialog
            if (viewModel.showProfileDialog) {
                ProfileDialog(
                    profile = viewModel.editingProfile,
                    onDismiss = {
                        viewModel.showProfileDialog = false
                        viewModel.editingProfile = null
                    },
                    onSave = { profile ->
                        viewModel.saveProfile(profile)
                    }
                )
            }

            // File manager item creation dialog
            if (viewModel.showCreateDialog) {
                CreateRemoteItemDialog(
                    isFolder = viewModel.createIsFolder,
                    onDismiss = { viewModel.showCreateDialog = false },
                    onCreate = { name ->
                        viewModel.executeCreate(name)
                    }
                )
            }

            // Welcome Pop-up
            if (showWelcome) {
                WelcomePopup(
                    onDismiss = {
                        prefs.edit().putBoolean("welcome_shown", true).apply()
                        showWelcome = false
                    }
                )
            }
        }
    }
}

@Composable
fun SplashScreen(onFinish: () -> Unit) {
    var startAnimation by remember { mutableStateOf(false) }
    val alphaAnim by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0f,
        animationSpec = tween(durationMillis = 1000)
    )

    LaunchedEffect(Unit) {
        startAnimation = true
        kotlinx.coroutines.delay(1800)
        onFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { alpha = alphaAnim }
        ) {
            // Elaina-themed avatar / icon loaded with white border
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.foundation.Image(
                    painter = coil.compose.rememberAsyncImagePainter(
                        model = "https://s1.nefusoft.my.id/files/BQACAgUAAyEGAATJMpPgAAIBl2pFKETDPnzT8yZWSs9vAAGQz7qVbwACPyAAApwhKFa-_MvFOW_C2zwE.webp"
                    ),
                    contentDescription = "Elaina Logo",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "elaina.sftp",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 22.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = (-0.5).sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Aplikasi terminal & SFTP murni, aman, dan mulus",
                color = SlateGray,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun WelcomePopup(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = PitchBlack),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Mulai", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .border(1.dp, DarkBorder, RoundedCornerShape(10.dp)),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface)
                ) {
                    androidx.compose.foundation.Image(
                        painter = coil.compose.rememberAsyncImagePainter(
                            model = "https://s1.nefusoft.my.id/files/BQACAgUAAyEGAATJMpPgAAIBmWpFKfd196pEj1l1m1r1uCRzg2AzAAJCIAACnCEoVrpki-K8vnSqPAQ.webp"
                        ),
                        contentDescription = "Welcome to elaina.sftp",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Aman & Open Source",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Aplikasi ini aman tanpa terkait API pihak ketiga apapun. Menghubungkan langsung secara murni ke server SFTP Anda.\n\n" +
                            "Aplikasi ini juga bersifat open-source di github.com/alip-jmbd/elainasftp.\n\n" +
                            "Jika menemukan bug silakan laporkan ke developer melalui navigasi Info di pojok kanan bawah.",
                    color = SlateGray,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    lineHeight = 14.sp
                )
            }
        },
        containerColor = DarkSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.border(1.dp, DarkBorder, RoundedCornerShape(14.dp))
    )
}

@Composable
fun DeveloperInfoScreen() {
    val context = LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
            .statusBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = "INFO PENGEMBANG",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 18.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
                .padding(bottom = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(DarkSurface)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = coil.compose.rememberAsyncImagePainter(
                            model = "https://s1.nefusoft.my.id/files/BQACAgUAAyEGAATJMpPgAAIBmmpFKuhvq0eWhS68j1GtIgF5cXYXAAJDIAACnCEoVm02dfnn9SGgPAQ.webp"
                        ),
                        contentDescription = "Lipp Majotabi Profile Picture",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Lipp Majotabi",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Monospace
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Pengembang Utama elaina.sftp",
                    color = SlateGray,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Text(
            text = "Hubungi / Ikuti",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(bottom = 10.dp)
        )

        val links = listOf(
            SocialLinkItem("GitHub", "alip-jmbd", "https://github.com/alip-jmbd", Icons.Default.Code),
            SocialLinkItem("WhatsApp", "+62 831-9753-9757", "https://wa.me/6283197539757", Icons.Default.Phone),
            SocialLinkItem("Telegram", "@lippserfort", "https://t.me/lippserfort", Icons.Default.Send),
            SocialLinkItem("X / Twitter", "@lippwangsaff", "https://x.com/lippwangsaff", Icons.Default.Tag),
            SocialLinkItem("Instagram", "@alip_suka_elaina", "https://instagram.com/alip_suka_elaina", Icons.Default.AccountCircle)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(links) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(DarkSurface)
                        .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
                        .clickable {
                            try {
                                uriHandler.openUri(item.url)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = item.label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = item.value,
                                color = SlateGray,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = "Redirect",
                        tint = SlateGray,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

data class SocialLinkItem(
    val label: String,
    val value: String,
    val url: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun ProfileListScreen(viewModel: SftpViewModel) {
    val context = LocalContext.current
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PitchBlack)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .border(1.dp, DarkBorder, RoundedCornerShape(10.dp)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    androidx.compose.foundation.Image(
                        painter = coil.compose.rememberAsyncImagePainter(
                            model = "https://s1.nefusoft.my.id/files/BQACAgUAAyEGAATJMpPgAAIBmGpFKEjOHUDWGeJkMzBLPeqdGekqAAJAIAACnCEoVlXDiQNKb9icPAQ.webp"
                        ),
                        contentDescription = "elaina.sftp Banner",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "elaina.sftp",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Aplikasi terminal & SFTP murni, aman, dan mulus",
                    color = SlateGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        containerColor = PitchBlack,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    viewModel.editingProfile = null
                    viewModel.showProfileDialog = true
                },
                containerColor = NeonBlue,
                contentColor = PitchBlack,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_profile_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Server")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tambah Server", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (profiles.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.Dns,
                        contentDescription = null,
                        tint = DarkBorder,
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Belum Ada Server",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tekan tombol di kanan bawah untuk membuat server baru.",
                        color = SlateGray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(profiles, key = { it.id }) { profile ->
                        ProfileCard(
                            profile = profile,
                            onConnect = { viewModel.connectToProfile(context, profile) },
                            onEdit = {
                                viewModel.editingProfile = profile
                                viewModel.showProfileDialog = true
                            },
                            onDelete = { viewModel.deleteProfile(profile) }
                        )
                    }
                }
            }

            // Connection loading screen
            if (connectionState is ConnectionState.Connecting) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PitchBlack.copy(alpha = 0.85f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(color = NeonBlue)
                        Text(
                            text = "Menghubungkan ke SSH Server...",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProfileCard(
    profile: SftpProfile,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .border(1.dp, DarkBorder, RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onConnect,
                onLongClick = onEdit
            )
            .testTag("profile_card_${profile.id}"),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PitchBlack)
                        .border(1.dp, DarkBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = NeonGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text(
                        text = profile.label,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${profile.username}@${profile.host}:${profile.port}",
                        color = SlateGray,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = SlateGray, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = AlertRed.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun TerminalScreen(viewModel: SftpViewModel) {
    val context = LocalContext.current
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var inputCommand by remember { mutableStateOf("") }
    
    // Ctrl modifier key state
    var isCtrlActive by remember { mutableStateOf(false) }
    
    // FocusRequester for direct inline keyboard popup
    val focusRequester = remember { FocusRequester() }
    
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val coroutineScope = rememberCoroutineScope()

    // Automatic scroll to bottom on terminal line buffer update or typing
    LaunchedEffect(terminalLines.size, inputCommand) {
        if (terminalLines.isNotEmpty()) {
            try {
                listState.scrollToItem(terminalLines.size)
            } catch (e: Exception) {
                try {
                    listState.animateScrollToItem(terminalLines.size)
                } catch (ex: Exception) {}
            }
        }
    }

    // Auto focus terminal input on screen start
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(100)
        try {
            focusRequester.requestFocus()
        } catch (e: Exception) {
            // ignore
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack)
    ) {
        // Main Screen: Terminal interface
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .background(PitchBlack)
                        .border(0.dp, Color.Transparent)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // VS Code folder explorer toggle button
                        IconButton(
                            onClick = { viewModel.isSidebarOpen = !viewModel.isSidebarOpen },
                            modifier = Modifier
                                .testTag("toggle_sidebar")
                                .border(1.dp, DarkBorder, RoundedCornerShape(8.dp))
                                .background(DarkSurface)
                        ) {
                            Icon(
                                Icons.Filled.MenuOpen,
                                contentDescription = "Toggle Sidebar",
                                tint = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Server connected info with pulsing green icon
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(NeonGreen)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = SshManager.activeProfile?.label ?: "elaina.sftp",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Text(
                                text = SshManager.activeProfile?.host ?: "",
                                color = SlateGray,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    // Disconnect button
                    Button(
                        onClick = { viewModel.disconnectProfile(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = PitchBlack),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .border(1.dp, AlertRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = "Disconnect", tint = AlertRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Keluar", color = AlertRed, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            },
            containerColor = PitchBlack
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .imePadding()
            ) {
                // Interactive monospaced text display area (tapping anywhere requests keyboard focus)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) {
                            try {
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            } catch (e: Exception) {}
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .background(PitchBlack),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val displayLines = if (terminalLines.isNotEmpty()) terminalLines.dropLast(1) else emptyList()
                    val lastLine = terminalLines.lastOrNull() ?: ""

                    items(displayLines) { line ->
                        Text(
                            text = line,
                            color = if (line.startsWith("Connection error:") || line.startsWith("Gagal")) AlertRed else Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    
                    // Native Inline Terminal Input without duplicated prompts
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null
                                ) {
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lastLine,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                            BasicTextField(
                                value = inputCommand,
                                onValueChange = { newValue ->
                                    if (isCtrlActive && newValue.length > inputCommand.length) {
                                        val addedChar = newValue.substring(inputCommand.length)
                                        if (addedChar.length == 1) {
                                            val char = addedChar[0].uppercaseChar()
                                            if (char in 'A'..'Z') {
                                                val ctrlCode = (char - 'A' + 1).toChar().toString()
                                                viewModel.sendTerminalCommand(ctrlCode)
                                                isCtrlActive = false
                                                inputCommand = ""
                                            } else {
                                                inputCommand = newValue
                                            }
                                        } else {
                                            inputCommand = newValue
                                        }
                                    } else {
                                        inputCommand = newValue
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focusRequester)
                                    .testTag("terminal_inline_input"),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    color = Color.White,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                ),
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Send,
                                    autoCorrectEnabled = false
                                ),
                                keyboardActions = KeyboardActions(onSend = {
                                    if (inputCommand.isNotEmpty()) {
                                        if (isCtrlActive) {
                                            if (inputCommand.length == 1) {
                                                val char = inputCommand[0].uppercaseChar()
                                                if (char in 'A'..'Z') {
                                                    val ctrlCode = (char - 'A' + 1).toChar().toString()
                                                    viewModel.sendTerminalCommand(ctrlCode)
                                                }
                                            } else {
                                                viewModel.sendTerminalCommand(inputCommand + "\r")
                                            }
                                            isCtrlActive = false
                                        } else {
                                            viewModel.sendTerminalCommand(inputCommand + "\r")
                                        }
                                        inputCommand = ""
                                    } else {
                                        viewModel.sendTerminalCommand("\r")
                                    }
                                    // Keep keyboard open and focused using delayed coroutine!
                                    coroutineScope.launch {
                                        kotlinx.coroutines.delay(50)
                                        try {
                                            focusRequester.requestFocus()
                                            keyboardController?.show()
                                        } catch (e: Exception) {}
                                    }
                                }),
                                cursorBrush = SolidColor(NeonGreen)
                            )
                        }
                    }
                }

                // Keyboard utility bar: scrollable Termux-style keys
                val scrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DarkSurface)
                        .border(1.dp, DarkBorder)
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Ctrl Key
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .widthIn(min = 40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isCtrlActive) Color.White else PitchBlack)
                            .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
                            .clickable { isCtrlActive = !isCtrlActive },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("CTRL", color = if (isCtrlActive) PitchBlack else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    // Alt Key
                    var isAltActive by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .widthIn(min = 40.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isAltActive) Color.White else PitchBlack)
                            .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
                            .clickable { isAltActive = !isAltActive },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("ALT", color = if (isAltActive) PitchBlack else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    // ESC Key
                    TerminalKeyButton("ESC") {
                        viewModel.sendTerminalCommand("\u001b")
                    }

                    // TAB Key
                    TerminalKeyButton("TAB") {
                        viewModel.sendTerminalCommand("\t")
                    }

                    // Arrow Keys
                    TerminalKeyButton("↑") { viewModel.sendTerminalCommand("\u001b[A") }
                    TerminalKeyButton("↓") { viewModel.sendTerminalCommand("\u001b[B") }
                    TerminalKeyButton("←") { viewModel.sendTerminalCommand("\u001b[D") }
                    TerminalKeyButton("→") { viewModel.sendTerminalCommand("\u001b[C") }

                    // Custom chars
                    TerminalKeyButton("/") { viewModel.sendTerminalCommand("/") }
                    TerminalKeyButton("-") { viewModel.sendTerminalCommand("-") }
                    TerminalKeyButton("|") { viewModel.sendTerminalCommand("|") }
                    TerminalKeyButton("_") { viewModel.sendTerminalCommand("_") }
                    TerminalKeyButton("$") { viewModel.sendTerminalCommand("$") }
                    TerminalKeyButton(":") { viewModel.sendTerminalCommand(":") }
                    TerminalKeyButton(";") { viewModel.sendTerminalCommand(";") }
                    TerminalKeyButton("*") { viewModel.sendTerminalCommand("*") }

                    // Standard terminal keys
                    TerminalKeyButton("Home") { viewModel.sendTerminalCommand("\u001b[H") }
                    TerminalKeyButton("End") { viewModel.sendTerminalCommand("\u001b[F") }
                    TerminalKeyButton("PgUp") { viewModel.sendTerminalCommand("\u001b[5~") }
                    TerminalKeyButton("PgDn") { viewModel.sendTerminalCommand("\u001b[6~") }

                    // Clear
                    TerminalKeyButton("CLEAR") { SshManager.clearTerminal() }
                }
            }
        }

        // Left Side sliding Sidebar (VS Code collapsible tree files structure)
        if (viewModel.isSidebarOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { viewModel.isSidebarOpen = false } // Click outside to close
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(280.dp)
                        .background(PitchBlack)
                        .border(1.dp, DarkBorder)
                        .clickable(enabled = false) {} // Prevent click-through
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Sidebar Header Explorer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .background(DarkSurface)
                                .border(1.dp, DarkBorder)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "EXPLORER",
                                color = SlateGray,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )

                            // Quick create tools in root folder
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        viewModel.rootFileNode.value?.let { root ->
                                            viewModel.openCreateDialog(root.path, isFolder = false)
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.NoteAdd, contentDescription = "Buat File", tint = NeonBlue, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.rootFileNode.value?.let { root ->
                                            viewModel.openCreateDialog(root.path, isFolder = true)
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "Buat Folder", tint = NeonBlue, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // Scrollable file node lists
                        val rootNode by viewModel.rootFileNode.collectAsStateWithLifecycle()
                        val flatTree = remember(rootNode) { flattenTree(rootNode) }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(vertical = 4.dp)
                        ) {
                            items(flatTree, key = { it.path }) { node ->
                                FileNodeRow(
                                    node = node,
                                    onToggle = { viewModel.toggleDirectory(node) },
                                    onClick = { viewModel.openFileInEditor(node) },
                                    onCreateItem = { isFolder -> viewModel.openCreateDialog(node.path, isFolder) },
                                    onDeleteItem = { viewModel.deleteRemoteItem(node) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Built-in VS Code Text Editor Overlay
        viewModel.activeEditorFile?.let { path ->
            var editorValue by remember(path) {
                mutableStateOf(TextFieldValue(viewModel.activeEditorContent, TextRange(0)))
            }
            
            // Undo and Redo history stacks
            val undoStack = remember(path) { mutableStateListOf<TextFieldValue>() }
            val redoStack = remember(path) { mutableStateListOf<TextFieldValue>() }
            
            var showSearchBar by remember { mutableStateOf(false) }
            var searchQuery by remember { mutableStateOf("") }
            var replaceQuery by remember { mutableStateOf("") }
            var currentMatchIndex by remember { mutableStateOf(-1) }
            
            val matches = remember(editorValue.text, searchQuery) {
                if (searchQuery.isEmpty()) emptyList<Int>()
                else {
                    val list = mutableListOf<Int>()
                    var index = editorValue.text.indexOf(searchQuery, 0, ignoreCase = true)
                    while (index != -1) {
                        list.add(index)
                        index = editorValue.text.indexOf(searchQuery, index + searchQuery.length, ignoreCase = true)
                        if (searchQuery.isEmpty()) break
                    }
                    list
                }
            }
            
            // Keep viewModel content updated
            LaunchedEffect(editorValue.text) {
                viewModel.activeEditorContent = editorValue.text
            }
            
            val onValueChange: (TextFieldValue) -> Unit = { newValue ->
                if (newValue.text != editorValue.text) {
                    val oldText = editorValue.text
                    val newText = newValue.text
                    val isSeparator = newText.length > oldText.length && 
                        (newText.lastOrNull() == ' ' || newText.lastOrNull() == '\n' || newText.lastOrNull() == '\t')
                    val isBigChange = kotlin.math.abs(newText.length - oldText.length) > 5
                    
                    if (undoStack.isEmpty() || isSeparator || isBigChange) {
                        if (undoStack.size > 50) undoStack.removeAt(0)
                        undoStack.add(editorValue)
                        redoStack.clear()
                    }
                }
                editorValue = newValue
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PitchBlack)
            ) {
                Scaffold(
                    topBar = {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .background(DarkSurface)
                                    .border(1.dp, DarkBorder)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(onClick = { viewModel.closeEditor() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text(
                                            text = path.substringAfterLast("/"),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = path,
                                            color = SlateGray,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Search toggle button
                                    IconButton(onClick = { showSearchBar = !showSearchBar }) {
                                        Icon(
                                            Icons.Filled.Search,
                                            contentDescription = "Search",
                                            tint = if (showSearchBar) Color.White else SlateGray,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    if (viewModel.isEditorSaving) {
                                        CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(24.dp))
                                    } else {
                                        Button(
                                            onClick = { viewModel.saveActiveFile() },
                                            colors = ButtonDefaults.buttonColors(containerColor = PitchBlack),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.border(1.dp, NeonGreen.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Filled.Save, contentDescription = "Save", tint = NeonGreen, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Save", color = NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }

                            // Search & Replace bar
                            AnimatedVisibility(visible = showSearchBar) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(DarkSurface)
                                        .border(1.dp, DarkBorder)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // Search input row
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it; currentMatchIndex = -1 },
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(PitchBlack, RoundedCornerShape(4.dp))
                                                .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                            cursorBrush = SolidColor(Color.White),
                                            decorationBox = { innerTextField ->
                                                if (searchQuery.isEmpty()) {
                                                    Text("Cari kata...", color = SlateGray, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                                }
                                                innerTextField()
                                            }
                                        )

                                        // Match indicators
                                        Text(
                                            text = if (matches.isEmpty()) "0/0" else "${currentMatchIndex + 1}/${matches.size}",
                                            color = SlateGray,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )

                                        IconButton(
                                            onClick = {
                                                if (matches.isNotEmpty()) {
                                                    currentMatchIndex = if (currentMatchIndex <= 0) matches.size - 1 else currentMatchIndex - 1
                                                    val matchPos = matches[currentMatchIndex]
                                                    editorValue = editorValue.copy(selection = TextRange(matchPos, matchPos + searchQuery.length))
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Prev", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }

                                        IconButton(
                                            onClick = {
                                                if (matches.isNotEmpty()) {
                                                    currentMatchIndex = (currentMatchIndex + 1) % matches.size
                                                    val matchPos = matches[currentMatchIndex]
                                                    editorValue = editorValue.copy(selection = TextRange(matchPos, matchPos + searchQuery.length))
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    // Replace input row
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BasicTextField(
                                            value = replaceQuery,
                                            onValueChange = { replaceQuery = it },
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(PitchBlack, RoundedCornerShape(4.dp))
                                                .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                            cursorBrush = SolidColor(Color.White),
                                            decorationBox = { innerTextField ->
                                                if (replaceQuery.isEmpty()) {
                                                    Text("Ganti dengan...", color = SlateGray, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                                }
                                                innerTextField()
                                            }
                                        )

                                        Button(
                                            onClick = {
                                                if (searchQuery.isNotEmpty() && editorValue.selection.length > 0) {
                                                    val start = editorValue.selection.start
                                                    val end = editorValue.selection.end
                                                    val selected = editorValue.text.substring(start, end)
                                                    if (selected.equals(searchQuery, ignoreCase = true)) {
                                                        val newText = editorValue.text.replaceRange(start, end, replaceQuery)
                                                        if (undoStack.size > 50) undoStack.removeAt(0)
                                                        undoStack.add(editorValue)
                                                        editorValue = TextFieldValue(newText, selection = TextRange(start, start + replaceQuery.length))
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = PitchBlack),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.border(1.dp, DarkBorder, RoundedCornerShape(4.dp)),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Ganti", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }

                                        Button(
                                            onClick = {
                                                if (searchQuery.isNotEmpty()) {
                                                    val newText = editorValue.text.replace(searchQuery, replaceQuery, ignoreCase = true)
                                                    if (newText != editorValue.text) {
                                                        if (undoStack.size > 50) undoStack.removeAt(0)
                                                        undoStack.add(editorValue)
                                                        editorValue = TextFieldValue(newText, selection = TextRange(0))
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = PitchBlack),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.border(1.dp, DarkBorder, RoundedCornerShape(4.dp)),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Semua", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        val scrollState = rememberScrollState()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DarkSurface)
                                .border(1.dp, DarkBorder)
                                .horizontalScroll(scrollState)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Undo
                            IconButton(
                                onClick = {
                                    if (undoStack.isNotEmpty()) {
                                        redoStack.add(editorValue)
                                        editorValue = undoStack.removeAt(undoStack.lastIndex)
                                    }
                                },
                                enabled = undoStack.isNotEmpty(),
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(PitchBlack, RoundedCornerShape(4.dp))
                                    .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
                            ) {
                                Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = if (undoStack.isNotEmpty()) Color.White else SlateGray, modifier = Modifier.size(16.dp))
                            }

                            // Redo
                            IconButton(
                                onClick = {
                                    if (redoStack.isNotEmpty()) {
                                        undoStack.add(editorValue)
                                        editorValue = redoStack.removeAt(redoStack.lastIndex)
                                    }
                                },
                                enabled = redoStack.isNotEmpty(),
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(PitchBlack, RoundedCornerShape(4.dp))
                                    .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
                            ) {
                                Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) Color.White else SlateGray, modifier = Modifier.size(16.dp))
                            }

                            // Select All
                            TerminalKeyButton("ALL") {
                                editorValue = editorValue.copy(selection = TextRange(0, editorValue.text.length))
                            }

                            // Copy
                            val clipboardManager = LocalClipboardManager.current
                            TerminalKeyButton("COPY") {
                                val selectedText = editorValue.text.substring(editorValue.selection.start, editorValue.selection.end)
                                if (selectedText.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(selectedText))
                                } else {
                                    clipboardManager.setText(AnnotatedString(editorValue.text))
                                }
                            }

                            // Paste
                            TerminalKeyButton("PASTE") {
                                val pasteText = clipboardManager.getText()?.text ?: ""
                                if (pasteText.isNotEmpty()) {
                                    val start = editorValue.selection.start
                                    val end = editorValue.selection.end
                                    val newText = editorValue.text.replaceRange(start, end, pasteText)
                                    if (undoStack.size > 50) undoStack.removeAt(0)
                                    undoStack.add(editorValue)
                                    editorValue = TextFieldValue(newText, selection = TextRange(start + pasteText.length))
                                }
                            }

                            // Arrows
                            TerminalKeyButton("←") {
                                val newCursor = (editorValue.selection.start - 1).coerceAtLeast(0)
                                editorValue = editorValue.copy(selection = TextRange(newCursor))
                            }
                            TerminalKeyButton("→") {
                                val newCursor = (editorValue.selection.start + 1).coerceIn(0, editorValue.text.length)
                                editorValue = editorValue.copy(selection = TextRange(newCursor))
                            }
                            TerminalKeyButton("↑") {
                                val text = editorValue.text
                                val start = editorValue.selection.start
                                val currentLineStart = text.lastIndexOf('\n', start - 1)
                                if (currentLineStart != -1) {
                                    val prevLineStart = text.lastIndexOf('\n', currentLineStart - 1)
                                    val col = start - (currentLineStart + 1)
                                    val targetPos = (prevLineStart + 1 + col).coerceIn(prevLineStart + 1, currentLineStart)
                                    editorValue = editorValue.copy(selection = TextRange(targetPos))
                                } else {
                                    editorValue = editorValue.copy(selection = TextRange(0))
                                }
                            }
                            TerminalKeyButton("↓") {
                                val text = editorValue.text
                                val start = editorValue.selection.start
                                val currentLineStart = text.lastIndexOf('\n', start - 1)
                                val nextLineStart = text.indexOf('\n', start)
                                if (nextLineStart != -1) {
                                    val nextLineEnd = text.indexOf('\n', nextLineStart + 1).let { if (it == -1) text.length else it }
                                    val col = start - (currentLineStart + 1)
                                    val targetPos = (nextLineStart + 1 + col).coerceIn(nextLineStart + 1, nextLineEnd)
                                    editorValue = editorValue.copy(selection = TextRange(targetPos))
                                } else {
                                    editorValue = editorValue.copy(selection = TextRange(text.length))
                                }
                            }

                            // Tab key helper
                            TerminalKeyButton("TAB") {
                                val start = editorValue.selection.start
                                val end = editorValue.selection.end
                                val newText = editorValue.text.replaceRange(start, end, "    ")
                                if (undoStack.size > 50) undoStack.removeAt(0)
                                undoStack.add(editorValue)
                                editorValue = TextFieldValue(newText, selection = TextRange(start + 4))
                            }

                            // Symbols helper
                            listOf("{", "}", "(", ")", "[", "]", "<", ">", ";", "\"", "'", "=", "+", "-", "/").forEach { sym ->
                                TerminalKeyButton(sym) {
                                    val start = editorValue.selection.start
                                    val end = editorValue.selection.end
                                    val newText = editorValue.text.replaceRange(start, end, sym)
                                    if (undoStack.size > 50) undoStack.removeAt(0)
                                    undoStack.add(editorValue)
                                    editorValue = TextFieldValue(newText, selection = TextRange(start + sym.length))
                                }
                            }
                        }
                    },
                    containerColor = PitchBlack
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        BasicTextField(
                            value = editorValue,
                            onValueChange = onValueChange,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp)
                                .testTag("code_editor_field"),
                            textStyle = LocalTextStyle.current.copy(
                                color = Color.White,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            cursorBrush = SolidColor(Color(0xFF00B0FF)),
                            visualTransformation = CodeSyntaxHighlighter()
                        )
                    }
                }
            }
        }

        // Loading Overlay during file loads
        if (viewModel.isEditorLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PitchBlack.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = NeonBlue)
                    Text("Memuat file...", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun FileNodeRow(
    node: FileNode,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onCreateItem: (Boolean) -> Unit,
    onDeleteItem: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (node.isExpanded) 90f else 0f,
        animationSpec = tween(150), label = ""
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (node.isDirectory) onToggle() else onClick() }
            .padding(vertical = 6.dp, horizontal = 12.dp)
            .padding(start = (node.level * 12).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (node.isDirectory) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SlateGray,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(rotation)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (node.isExpanded) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                    contentDescription = null,
                    tint = NeonBlue,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Spacer(modifier = Modifier.width(20.dp)) // Equalize chevron indent
                Icon(
                    imageVector = when {
                        node.name.endsWith(".js") || node.name.endsWith(".ts") -> Icons.Filled.Code
                        node.name.endsWith(".json") || node.name.endsWith(".yaml") -> Icons.Filled.Settings
                        else -> Icons.Filled.Description
                    },
                    contentDescription = null,
                    tint = if (node.name.endsWith(".js")) NeonGreen else SlateGray,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = node.name,
                color = if (node.isDirectory) Color.White else Color(0xFFE0E0E0),
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (node.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Context / inline creation toolings for Folders or simple file deletions
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (node.isDirectory) {
                IconButton(onClick = { onCreateItem(false) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Filled.NoteAdd, contentDescription = "New File", tint = SlateGray.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = { onCreateItem(true) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "New Folder", tint = SlateGray.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                }
            }
            // Exclude root folder from deletion
            if (node.level > 0) {
                IconButton(onClick = onDeleteItem, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = AlertRed.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

/**
 * Traverse directory node tree recursively and flatten active components (hides collapsed children)
 */
private fun flattenTree(node: FileNode?): List<FileNode> {
    if (node == null) return emptyList()
    val list = mutableListOf<FileNode>()

    fun traverse(current: FileNode) {
        list.add(current)
        if (current.isDirectory && current.isExpanded) {
            for (child in current.children) {
                traverse(child)
            }
        }
    }

    // Traverse starting with childrens to avoid top-level redundant root label, or display root as top element
    traverse(node)
    return list
}

@Composable
fun TerminalKeyButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .widthIn(min = 40.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PitchBlack)
            .border(1.dp, DarkBorder, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
    }
}
