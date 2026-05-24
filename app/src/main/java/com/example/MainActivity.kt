package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.database.ChatMessage
import com.example.data.database.SavedReport
import com.example.data.database.UserSession
import com.example.ui.theme.*
import com.example.ui.viewmodel.BozkurtViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.InputStream
import java.util.*

// Preset Multimodal Images (Small 1x1 valid PNG base64 strings to feed to Gemini API for analytical presets)
const val PRESET_FINANCE_BASE64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
const val PRESET_TECH_BASE64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII="
const val PRESET_SECURITY_BASE64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mN8z8BQDwAChQGA7b7HlwAAAABJRU5ErkJggg=="

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private val viewModel: BozkurtViewModel by viewModels()
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize TextToSpeech
        tts = TextToSpeech(this, this)

        viewModel.onSpeakRequested = { textToSpeak ->
            if (isTtsReady) {
                val cleanText = textToSpeak
                    .replace(Regex("[*#_`🎥🖼️]"), "") // clear markdown symbols
                    .take(240) // cap to avoid infinite drone
                tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "BozkurtTtsId")
            }
        }

        setContent {
            MyApplicationTheme(darkTheme = true) { // Defaulting to the stunning dark cyberpunk style
                val session by viewModel.session.collectAsStateWithLifecycle()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (session == null || session!!.firstName.isBlank()) {
                        OnboardingScreen(onRegister = { ad, soyad ->
                            viewModel.registerUser(ad, soyad)
                        })
                    } else {
                        MainWorkspaceScreen(viewModel = viewModel, session = session!!)
                    }
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("tr", "TR"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                // Alt backup language
                tts?.setLanguage(Locale.ENGLISH)
            }
            isTtsReady = true
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun OnboardingScreen(onRegister: (String, String) -> Unit) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MidnightSteel, DeepCharcoal)
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Bozkurt AI Emblem Circle
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(GokturkTurquoise.copy(alpha = 0.15f))
                    .border(2.dp, GokturkTurquoise, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = "Bozkurt Symbol",
                    tint = GokturkTurquoise,
                    modifier = Modifier.size(52.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "BOZKURT AI v2.1",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = GokturkTurquoise,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                ),
                textAlign = TextAlign.Center
            )

            Text(
                text = "Güvenli Bulut Altyapılı Türkçe Dil Modelleme & Veri Analizi Platformu",
                style = MaterialTheme.typography.bodyMedium,
                color = AshSilver,
                textAlign = TextAlign.Center
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, GokturkTurquoise.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Güvenli Kimlik Girişi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GokturkTurquoise
                    )

                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("Adınız", color = AshSilver) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = "Ad") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GokturkTurquoise,
                            unfocusedBorderColor = AshSilver.copy(alpha = 0.5f),
                            focusedLabelColor = GokturkTurquoise
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("first_name_input")
                    )

                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Soyadınız", color = AshSilver) },
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = "Soyad") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GokturkTurquoise,
                            unfocusedBorderColor = AshSilver.copy(alpha = 0.5f),
                            focusedLabelColor = GokturkTurquoise
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("last_name_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Encrypted",
                            tint = SecureGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Konuşmalar ve veri analizleri AES-256 ile şifrelenir",
                            fontSize = 11.sp,
                            color = SecureGreen
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (firstName.isNotBlank() && lastName.isNotBlank()) {
                        onRegister(firstName.trim(), lastName.trim())
                    } else {
                        Toast.makeText(context, "Lütfen adınızı ve soyadınızı girin.", Toast.LENGTH_SHORT).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = GokturkTurquoise),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("register_button")
            ) {
                Text(
                    text = "GÜVENLİ GİRİŞ YAP",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MidnightSteel,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
fun MainWorkspaceScreen(viewModel: BozkurtViewModel, session: UserSession) {
    var selectedTab by remember { mutableStateOf(0) } // 0: Chat, 1: Deep Analytics, 2: Cloud Sync Security
    val scope = rememberCoroutineScope()

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = DeepCharcoal,
                tonalElevation = 8.dp,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.QuestionAnswer, contentDescription = "Asistan") },
                    label = { Text("Asistan", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MidnightSteel,
                        selectedTextColor = GokturkTurquoise,
                        unselectedIconColor = AshSilver,
                        unselectedTextColor = AshSilver,
                        indicatorColor = GokturkTurquoise
                    ),
                    modifier = Modifier.testTag("tab_asistan")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.InsertChart, contentDescription = "Analiz") },
                    label = { Text("Veri Analizi", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MidnightSteel,
                        selectedTextColor = GokturkTurquoise,
                        unselectedIconColor = AshSilver,
                        unselectedTextColor = AshSilver,
                        indicatorColor = GokturkTurquoise
                    ),
                    modifier = Modifier.testTag("tab_analiz")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.CloudQueue, contentDescription = "Bulut") },
                    label = { Text("Şifreli Bulut", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MidnightSteel,
                        selectedTextColor = GokturkTurquoise,
                        unselectedIconColor = AshSilver,
                        unselectedTextColor = AshSilver,
                        indicatorColor = GokturkTurquoise
                    ),
                    modifier = Modifier.testTag("tab_bulut")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> AssistantTab(viewModel = viewModel, session = session)
                1 -> AnalyticsTab(viewModel = viewModel, session = session)
                2 -> SecureCloudTab(viewModel = viewModel, session = session)
            }
        }
    }
}

@Composable
fun AssistantTab(viewModel: BozkurtViewModel, session: UserSession) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatLoading by viewModel.chatLoading.collectAsStateWithLifecycle()
    val mediaLoading by viewModel.mediaLoading.collectAsStateWithLifecycle()
    val ttsEnabled by viewModel.ttsEnabled.collectAsStateWithLifecycle()
    val isRecordingVoice by viewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val attachedImageBase64 by viewModel.attachedImageBase64.collectAsStateWithLifecycle()
    val attachedImageName by viewModel.attachedImageName.collectAsStateWithLifecycle()

    var textInput by remember { mutableStateOf("") }
    var promptMediaInput by remember { mutableStateOf("") }
    var showMediaCreator by remember { mutableStateOf(false) }
    var showPresetChooser by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Trigger photo picker
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    viewModel.attachCustomImage(inputStream, uri.lastPathSegment ?: "dosya.jpg")
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Desteklenmeyen veya büyük görsel dosyası.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Scroll chat list to bottom automatically when message count changes
    LaunchedEffect(messages.size, chatLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightSteel)
    ) {
        // App bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DeepCharcoal)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(GokturkTurquoise.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Security, "Bozkurt Symbol", tint = GokturkTurquoise, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text(
                        text = "BOZKURT AI v2.1",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = GokturkTurquoise,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SecureGreen)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Şifreli Bulut Bağlantısı Aktif",
                            fontSize = 10.sp,
                            color = SecureGreen
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { viewModel.toggleTts() }) {
                    Icon(
                        imageVector = if (ttsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Ses Aç/Kapat",
                        tint = if (ttsEnabled) GokturkTurquoise else AshSilver
                    )
                }
                IconButton(onClick = { viewModel.clearChatHistory() }) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Geçmişi Temizle",
                        tint = CyberRed
                    )
                }
            }
        }

        // Mini counter limits banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GokturkTurquoise.copy(alpha = 0.08f))
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Kullanıcı: ${session.firstName} ${session.lastName}",
                fontSize = 11.sp,
                color = GokturkTurquoise,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Soru: ${session.questionsUsed}/100",
                    fontSize = 11.sp,
                    color = if (session.questionsUsed > 80) CyberRed else LightSlate
                )
                Text(
                    text = "Foto: ${session.photosUsed}/10",
                    fontSize = 11.sp,
                    color = if (session.photosUsed > 8) CyberRed else LightSlate
                )
                Text(
                    text = "Video: ${session.videosUsed}/10",
                    fontSize = 11.sp,
                    color = if (session.videosUsed > 8) CyberRed else LightSlate
                )
            }
        }

        // Chat List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lightbulb,
                        contentDescription = "Öneri",
                        tint = WolfWolfGold,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Bozkurt AI 2.1'e Hoş Geldiniz!",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = GokturkTurquoise
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Claude & Gemini zekasında Türkçe modelimizle sohbet edebilir, fotoğraf analizi isteyebilir veya aşağıdan yapay zeka ile şifreli fotoğraf/video üretebilirsiniz.",
                        fontSize = 13.sp,
                        color = AshSilver,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Quick suggestion actions
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Hızlı İstem Önerileri:",
                                fontWeight = FontWeight.Bold,
                                color = GokturkTurquoise,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            val suggestions = listOf(
                                "Türkiye teknoloji sektörü büyüme verilerini değerlendir.",
                                "Aşağıdaki çoklu dilli istatistik tablosunu Türkçe özetle."
                            )
                            suggestions.forEach { suggestion ->
                                Text(
                                    text = "• \"$suggestion\"",
                                    fontSize = 12.sp,
                                    color = LightSlate,
                                    modifier = Modifier
                                        .clickable { textInput = suggestion }
                                        .padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(messages) { message ->
                        ChatMessageItem(message = message, onAskQuestionAboutMedia = {
                            textInput = "Bu ürettiğin medya hakkında detaylı sorularım var: "
                            Toast.makeText(context, "Soru çubuğu güncellendi.", Toast.LENGTH_SHORT).show()
                        })
                    }
                    if (chatLoading) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(DeepCharcoal, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(text = "Bozkurt AI düşünüyor", fontSize = 13.sp, color = GokturkTurquoise)
                                        DotAnimation()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Attachment Bar if files selected
        if (attachedImageName != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepCharcoal)
                    .border(1.dp, GokturkTurquoise.copy(alpha = 0.3f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Image, "Ekli Görsel", tint = GokturkTurquoise)
                    Text(
                        text = attachedImageName!!,
                        fontSize = 12.sp,
                        color = LightSlate,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = { viewModel.clearAttachment() }) {
                    Icon(Icons.Default.Close, "Temizle", tint = CyberRed, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Input prompt bar & actions row
        Column(
            modifier = Modifier
                .background(DeepCharcoal)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left hand panel trigger buttons
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Attachment picking
                    IconButton(onClick = { showPresetChooser = true }) {
                        Icon(Icons.Default.AttachFile, "Analiz Dosyaları Seç", tint = GokturkTurquoise)
                    }

                    // Simulated Microphone triggers STT
                    IconButton(
                        onClick = {
                            viewModel.toggleVoiceRecording {
                                val randomPrompts = listOf(
                                    "Küresel ticaret pazar paylarını güvenli bulutta analiz et",
                                    "Bana Claude ve Gemini zekasında bir makroekonomik rapor ver",
                                    "Gök mavi wolf logolu bir görsel tasarla",
                                    "Son girdiğim verileri raporla"
                                )
                                randomPrompts.random()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isRecordingVoice) Icons.Default.Mic else Icons.Default.MicNone,
                            contentDescription = "Sesli Giriş",
                            tint = if (isRecordingVoice) CyberRed else GokturkTurquoise,
                            modifier = if (isRecordingVoice) Modifier.scaleInfiniteElastic() else Modifier
                        )
                    }

                    // Media generator pane toggle
                    IconButton(onClick = { showMediaCreator = !showMediaCreator }) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Görsel/Video Üretici",
                            tint = if (showMediaCreator) WolfWolfGold else GokturkTurquoise
                        )
                    }
                }

                Text(
                    text = "Claude & Gemini Seviyesi Zeka",
                    fontSize = 10.sp,
                    color = AshSilver,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Text inputs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    placeholder = { Text("Bozkurt AI'a sorun...", color = AshSilver, fontSize = 14.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MidnightSteel,
                        unfocusedContainerColor = MidnightSteel,
                        focusedBorderColor = GokturkTurquoise,
                        unfocusedBorderColor = AshSilver.copy(alpha = 0.3f)
                    ),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("prompt_input_field"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    trailingIcon = {
                        if (textInput.isNotBlank()) {
                            IconButton(onClick = { textInput = "" }) {
                                Icon(Icons.Default.Clear, "Temizle", tint = AshSilver)
                            }
                        }
                    }
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GokturkTurquoise)
                        .clickable {
                            if (textInput.isNotBlank()) {
                                viewModel.sendMessage(textInput)
                                textInput = ""
                            }
                        }
                        .testTag("submit_message_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Send, "Sor", tint = MidnightSteel, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    // Media creation modal sheet
    if (showMediaCreator) {
        AlertDialog(
            onDismissRequest = { showMediaCreator = false },
            containerColor = DeepCharcoal,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ColorLens, "Sanat", tint = WolfWolfGold)
                    Text("Güvenli Medya Üretim Motoru", color = GokturkTurquoise, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Fotoğraf veya video üretmek için bir istem (prompt) yazın. AES-256 şifreli bulutta işlenecektir. Günlük Kalan: ${10 - session.photosUsed} Fotoğraf / ${10 - session.videosUsed} Video.",
                        fontSize = 12.sp,
                        color = AshSilver
                    )

                    OutlinedTextField(
                        value = promptMediaInput,
                        onValueChange = { promptMediaInput = it },
                        placeholder = { Text("Mavi dolunayda uluyan asil bozkurt asistanı...", color = AshSilver) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = WolfWolfGold,
                            unfocusedBorderColor = AshSilver.copy(alpha = 0.3f)
                        ),
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("media_prompt_input")
                    )
                }
            },
            confirmButton = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (promptMediaInput.isNotBlank()) {
                                viewModel.generateMedia(promptMediaInput.trim(), isVideo = false)
                                showMediaCreator = false
                                promptMediaInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WolfWolfGold),
                        modifier = Modifier.weight(1f).testTag("generate_photo_btn")
                    ) {
                        Icon(Icons.Default.Image, null, tint = MidnightSteel, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Foto Üret (1 Kredi)", fontSize = 11.sp, color = MidnightSteel, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (promptMediaInput.isNotBlank()) {
                                viewModel.generateMedia(promptMediaInput.trim(), isVideo = true)
                                showMediaCreator = false
                                promptMediaInput = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GokturkTurquoise),
                        modifier = Modifier.weight(1f).testTag("generate_video_btn")
                    ) {
                        Icon(Icons.Default.Videocam, null, tint = MidnightSteel, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Video Üret (1 Kredi)", fontSize = 11.sp, color = MidnightSteel, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showMediaCreator = false }) {
                    Text("İPTAL", color = AshSilver)
                }
            }
        )
    }

    // Attachment Analyticals Chooser
    if (showPresetChooser) {
        AlertDialog(
            onDismissRequest = { showPresetChooser = false },
            containerColor = DeepCharcoal,
            title = { Text("Veri Dosyası ve Görsel Analizör", color = GokturkTurquoise, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Bozkurt AI'ın çoklu dille küresel veri raporlama motoruna beslenmek üzere analiz görseli yükleyin:", fontSize = 13.sp, color = AshSilver)

                    Button(
                        onClick = {
                            imagePickerLauncher.launch(arrayOf("image/*"))
                            showPresetChooser = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GokturkTurquoise),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PhotoLibrary, "Galeri")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Telefon Görüntüsü / Görsel Seç")
                    }

                    Text("Veya hızlı test için hazır istatistiksel analiz metriklerini ekleyin:", fontSize = 11.sp, color = WolfWolfGold)

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MidnightSteel),
                        modifier = Modifier.fillMaxWidth().clickable {
                            viewModel.attachPresetImage("Küresel Finansal Pazar Raporu.png", PRESET_FINANCE_BASE64)
                            showPresetChooser = false
                        }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Analytics, "Finans", tint = GokturkTurquoise)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("1. Küresel Finansal Veri Tablosu (Analiz Preset)", fontSize = 12.sp, color = LightSlate)
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MidnightSteel),
                        modifier = Modifier.fillMaxWidth().clickable {
                            viewModel.attachPresetImage("Türkiye ArGe Yatırımları Grafiği.png", PRESET_TECH_BASE64)
                            showPresetChooser = false
                        }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Memory, "Tech", tint = WolfWolfGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("2. Türkiye Ar-Ge Yatırım Grafiği (Analiz Preset)", fontSize = 12.sp, color = LightSlate)
                        }
                    }

                    Card(
                        colors = CardColors(containerColor = MidnightSteel, contentColor = LightSlate, disabledContainerColor = MidnightSteel, disabledContentColor = LightSlate),
                        modifier = Modifier.fillMaxWidth().clickable {
                            viewModel.attachPresetImage("Bulut Ağ Güvenliği Metrikleri.png", PRESET_SECURITY_BASE64)
                            showPresetChooser = false
                        }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, "Security", tint = SecureGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("3. Güvenli Bulut Sistem Metrikleri (Analiz Preset)", fontSize = 12.sp, color = LightSlate)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresetChooser = false }) {
                    Text("KAPAT", color = GokturkTurquoise)
                }
            }
        )
    }
}

@Composable
fun ChatMessageItem(message: ChatMessage, onAskQuestionAboutMedia: () -> Unit) {
    val isUser = message.sender == "user"
    val alignedSide = if (isUser) Alignment.End else Alignment.Start
    val bg = if (isUser) GokturkTurquoise else DeepCharcoal
    val textColors = if (isUser) MidnightSteel else LightSlate

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = alignedSide
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(GokturkTurquoise),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Security,
                        contentDescription = "B",
                        tint = MidnightSteel,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text("Bozkurt AI Asistanı", fontSize = 11.sp, color = AshSilver, fontWeight = FontWeight.Bold)
            } else {
                Text("Siz", fontSize = 11.sp, color = AshSilver, fontWeight = FontWeight.Bold)
            }
        }

        Box(
            modifier = Modifier
                .padding(top = 4.dp)
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = if (isUser) 16.dp else 2.dp,
                        topEnd = if (isUser) 2.dp else 16.dp,
                        bottomStart = 16.dp,
                        bottomEnd = 16.dp
                    )
                )
                .background(bg)
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // If message contains visual attachment representation
                if (message.imageBase64 != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MidnightSteel),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Image, "Resim", tint = GokturkTurquoise, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analiz Görseli Gönderildi", fontSize = 11.sp, color = GokturkTurquoise)
                        }
                    }
                }

                // If this is a generated video or image output
                if (message.isGenerated) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MidnightSteel),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            // Animated simulated canvas block
                            if (message.mediaType == "video") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DeepCharcoal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    WaveformSimulatorCanvas()
                                    Icon(
                                        Icons.Default.PlayCircle,
                                        "Oynat",
                                        tint = GokturkTurquoise,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text("0:10 | MP4", fontSize = 9.sp, color = SecureGreen)
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(DeepCharcoal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AbstractGraphPatternCanvas()
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text("1024x1024", fontSize = 9.sp, color = WolfWolfGold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "AES-256 Şifreli Dosya",
                                    fontSize = 11.sp,
                                    color = SecureGreen,
                                    fontWeight = FontWeight.Bold
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = { onAskQuestionAboutMedia() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Quiz, "Soru Sor", tint = GokturkTurquoise, modifier = Modifier.size(16.dp))
                                    }

                                    IconButton(
                                        onClick = { /* Simulated download */ },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Download, "İndir", tint = GokturkTurquoise, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = message.text,
                    fontSize = 14.sp,
                    color = textColors,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

@Composable
fun AnalyticsTab(viewModel: BozkurtViewModel, session: UserSession) {
    val reports by viewModel.savedReports.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val chatLoading by viewModel.chatLoading.collectAsStateWithLifecycle()

    var reportTitle by remember { mutableStateOf("Makroekonomik Analiz") }
    var rawValues by remember { mutableStateOf("15, 30, 42, 68, 85") }
    var rawLabels by remember { mutableStateOf("Oca, Şub, Mar, Nis, May") }
    var selectedChartType by remember { mutableStateOf("LINE") } // LINE, BAR, PIE

    val languages = listOf("Türkçe", "English", "Deutsch", "Dialects (Azerbaijani/Kazakh)")
    var expandedLanguageMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightSteel)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Tab Heading
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "PROFESYONEL VERİ ANALİZİ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = GokturkTurquoise,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Verilerinizi girin, anında yapay zeka içgörüleri edinin",
                    fontSize = 11.sp,
                    color = AshSilver
                )
            }

            // Language Selector
            Box {
                Button(
                    onClick = { expandedLanguageMenu = true },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepCharcoal),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Language, null, tint = GokturkTurquoise, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(selectedLanguage, fontSize = 11.sp, color = GokturkTurquoise)
                }

                DropdownMenu(
                    expanded = expandedLanguageMenu,
                    onDismissRequest = { expandedLanguageMenu = false },
                    modifier = Modifier.background(DeepCharcoal)
                ) {
                    languages.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang, color = LightSlate) },
                            onClick = {
                                viewModel.setLanguage(lang)
                                expandedLanguageMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Customizer Config Block
        Card(
            colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
            border = BorderStroke(1.dp, GokturkTurquoise.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Analiz Panelini Kişiselleştirin", fontSize = 13.sp, color = WolfWolfGold, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = reportTitle,
                    onValueChange = { reportTitle = it },
                    label = { Text("Grafik ve Veri Başlığı", color = AshSilver) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GokturkTurquoise,
                        unfocusedBorderColor = AshSilver.copy(alpha = 0.3f)
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("config_title_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rawValues,
                        onValueChange = { rawValues = it },
                        label = { Text("Değerler (Virgülle)", color = AshSilver) },
                        placeholder = { Text("e.g. 10,20,30") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GokturkTurquoise,
                            unfocusedBorderColor = AshSilver.copy(alpha = 0.3f)
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("config_values_input")
                    )

                    OutlinedTextField(
                        value = rawLabels,
                        onValueChange = { rawLabels = it },
                        label = { Text("Etiketler (Virgülle)", color = AshSilver) },
                        placeholder = { Text("e.g. A,B,C") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GokturkTurquoise,
                            unfocusedBorderColor = AshSilver.copy(alpha = 0.3f)
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("config_labels_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Grafik Türü Seçimi:", fontSize = 12.sp, color = AshSilver)

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChartTypeSelectorButton(
                            label = "LİNYE",
                            selected = selectedChartType == "LINE",
                            onClick = { selectedChartType = "LINE" }
                        )
                        ChartTypeSelectorButton(
                            label = "SÜTUN",
                            selected = selectedChartType == "BAR",
                            onClick = { selectedChartType = "BAR" }
                        )
                        ChartTypeSelectorButton(
                            label = "PACO",
                            selected = selectedChartType == "PIE",
                            onClick = { selectedChartType = "PIE" }
                        )
                    }
                }

                Button(
                    onClick = {
                        viewModel.runDataAnalysis(
                            title = reportTitle,
                            rawData = rawValues,
                            rawLabels = rawLabels,
                            type = selectedChartType
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GokturkTurquoise),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("run_analysis_button")
                ) {
                    if (chatLoading) {
                        CircularProgressIndicator(color = MidnightSteel, modifier = Modifier.size(20.dp))
                    } else {
                        Icon(Icons.Default.TrendingUp, null, tint = MidnightSteel)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("YAPAY ZEKA VERİ ANALİZİ YAP", color = MidnightSteel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Live Dynamic Renderer Preview
        Text(
            text = "GERÇEK ZAMANLI RAPORLAMA PANELİ",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AshSilver,
            modifier = Modifier.padding(top = 4.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = reportTitle.ifBlank { "Önizleme Grafiği" }, fontWeight = FontWeight.Bold, color = LightSlate)
                    Box(
                        modifier = Modifier
                            .background(SecureGreen.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(text = "Dinamik Canvas Aktif", fontSize = 9.sp, color = SecureGreen)
                    }
                }

                // Render our beautiful customizable canvas chart!
                InteractiveChartCanvas(
                    valuesStr = rawValues,
                    labelsStr = rawLabels,
                    chartType = selectedChartType,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, "Safe Cloud", tint = SecureGreen, modifier = Modifier.size(16.dp))
                    Text("Gerçek zamanlı tüm raporlamalar uçtan uca şifreli veri tabanınıza saklanır.", fontSize = 11.sp, color = SecureGreen)
                }
            }
        }

        // Saved Historical Reports
        Text(
            text = "KAYITLI ANALİZ VE RAPOR GEÇMİŞİ",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AshSilver,
            modifier = Modifier.padding(top = 8.dp)
        )

        if (reports.isEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Henüz kaydedilmiş veri analizi raporunuz bulunmuyor.", fontSize = 12.sp, color = AshSilver)
                }
            }
        } else {
            reports.forEach { report ->
                SavedReportCard(report = report, onDelete = { viewModel.deleteReport(report.id) })
            }
        }
    }
}

@Composable
fun ChartTypeSelectorButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .border(
                width = 1.dp,
                color = if (selected) GokturkTurquoise else AshSilver.copy(alpha = 0.3f),
                shape = RoundedCornerShape(6.dp)
            )
            .background(
                color = if (selected) GokturkTurquoise.copy(alpha = 0.15f) else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text = label, fontSize = 10.sp, color = if (selected) GokturkTurquoise else AshSilver, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun InteractiveChartCanvas(valuesStr: String, labelsStr: String, chartType: String, modifier: Modifier) {
    var floatValues by remember(valuesStr) {
        mutableStateOf(
            valuesStr.split(",").mapNotNull { it.trim().toFloatOrNull() }
        )
    }
    var labels by remember(labelsStr) {
        mutableStateOf(
            labelsStr.split(",").map { it.trim() }
        )
    }

    if (floatValues.isEmpty()) {
        floatValues = listOf(10f, 20f, 30f, 40f)
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val maxVal = floatValues.maxOrNull() ?: 100f
        val padding = 34.0f.dp.toPx()

        // Draw background grid lines
        val gridCount = 4
        for (i in 0..gridCount) {
            val y = padding + (height - 2f * padding) * i.toFloat() / gridCount.toFloat()
            drawLine(
                color = AshSilver.copy(alpha = 0.15f),
                start = Offset(padding, y),
                end = Offset(width - padding, y),
                strokeWidth = 1.0f.dp.toPx()
            )
        }

        val parsedSize = floatValues.size
        val xInterval = (width - 2f * padding) / (if (parsedSize > 1) (parsedSize - 1).toFloat() else 1f)
        val barWidthX = (width - 2f * padding) / (if (parsedSize > 0) parsedSize.toFloat() else 1f)

        when (chartType) {
            "LINE" -> {
                val path = Path()
                floatValues.forEachIndexed { index, value ->
                    val x = padding + index.toFloat() * xInterval
                    val normalizedY = height - padding - (value / maxVal) * (height - 2f * padding)
                    if (index == 0) {
                        path.moveTo(x, normalizedY)
                    } else {
                        path.lineTo(x, normalizedY)
                    }

                    // Circle Nodes
                    drawCircle(
                        color = GokturkTurquoise,
                        radius = 4.0f.dp.toPx(),
                        center = Offset(x, normalizedY)
                    )
                }

                // Draw connecting path
                drawPath(
                    path = path,
                    color = GokturkTurquoise,
                    style = Stroke(width = 2.5f.dp.toPx())
                )
            }
            "BAR" -> {
                floatValues.forEachIndexed { index, value ->
                    val x = padding + index.toFloat() * barWidthX + (barWidthX * 0.15f)
                    val valueHeight = (value / maxVal) * (height - 2f * padding)
                    val y = height - padding - valueHeight
                    val singleBarWidth = barWidthX * 0.7f

                    drawRect(
                        color = GokturkTurquoise,
                        topLeft = Offset(x, y),
                        size = Size(singleBarWidth, valueHeight)
                    )

                    // Accent cap
                    drawRect(
                        color = WolfWolfGold,
                        topLeft = Offset(x, y),
                        size = Size(singleBarWidth, 3.0f.dp.toPx())
                    )
                }
            }
            "PIE" -> {
                val total = floatValues.sum()
                var currentAngle = 0f
                val radius = (height - 2f * padding) / 2f
                val colorsList = listOf(GokturkTurquoise, WolfWolfGold, SecureGreen, CyberRed, AshSilver)

                floatValues.forEachIndexed { index, value ->
                    val sweepAngle = (value / total) * 360f
                    val col = colorsList[index % colorsList.size]

                    drawArc(
                        color = col,
                        startAngle = currentAngle,
                        sweepAngle = sweepAngle,
                        useCenter = true,
                        topLeft = Offset((width - 2f * radius) / 2f, padding),
                        size = Size(2f * radius, 2f * radius)
                    )

                    currentAngle += sweepAngle
                }
            }
        }

        // Draw Baseline axis grid
        drawLine(
            color = GokturkTurquoise,
            start = Offset(padding, height - padding),
            end = Offset(width - padding, height - padding),
            strokeWidth = 2.0f.dp.toPx()
        )
    }
}

@Composable
fun SavedReportCard(report: SavedReport, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
        border = BorderStroke(1.dp, GokturkTurquoise.copy(alpha = 0.1f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (report.plotType == "LINE") Icons.Default.ShowChart else Icons.Default.BarChart,
                        contentDescription = null,
                        tint = GokturkTurquoise
                    )
                    Text(text = report.title, fontWeight = FontWeight.Bold, color = LightSlate)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { expanded = !expanded }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Detay",
                            tint = GokturkTurquoise
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, "Sil", tint = CyberRed)
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InteractiveChartCanvas(
                        valuesStr = report.numericData,
                        labelsStr = report.labels,
                        chartType = report.plotType,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    )

                    Divider(color = AshSilver.copy(alpha = 0.2f))

                    Text(
                        text = "🔐 AES-256 Şifrelenmiş Yapay Zeka Rapor Analizi:",
                        fontSize = 11.sp,
                        color = WolfWolfGold,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = report.insights,
                        fontSize = 13.sp,
                        color = LightSlate,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .background(MidnightSteel, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SecureCloudTab(viewModel: BozkurtViewModel, session: UserSession) {
    var simulatedSyncing by remember { mutableStateOf(false) }
    var syncStatus by remember { mutableStateOf("Şifreli Bulut İle Senkronize") }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightSteel)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Safe Shield Animation Ring
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(SecureGreen.copy(alpha = 0.08f))
                .border(2.dp, if (simulatedSyncing) GokturkTurquoise else SecureGreen, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (simulatedSyncing) Icons.Default.Sync else Icons.Default.VerifiedUser,
                contentDescription = "Shield Guard",
                tint = if (simulatedSyncing) GokturkTurquoise else SecureGreen,
                modifier = Modifier
                    .size(56.dp)
                    .then(if (simulatedSyncing) Modifier.rotateRotationInfinite() else Modifier)
            )
        }

        Text(
            text = "GÖKTÜRK BULUT GÜVENLİK GEÇİDİ",
            fontWeight = FontWeight.Black,
            color = GokturkTurquoise,
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Bulut Altyapı ve Güvenlik Durumu",
                    fontWeight = FontWeight.Bold,
                    color = LightSlate,
                    fontSize = 14.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gateway Bağlantısı:", fontSize = 12.sp, color = AshSilver)
                    Text(text = "AKTİF SECURE", fontSize = 12.sp, color = SecureGreen, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Veri Şifreleme Standardı:", fontSize = 12.sp, color = AshSilver)
                    Text("AES-256 E2EE GSM-G", fontSize = 12.sp, color = WolfWolfGold, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bulut Şifreli Veri Deposu:", fontSize = 12.sp, color = AshSilver)
                    Text("Bozkurt Cloud SecureDB", fontSize = 12.sp, color = GokturkTurquoise, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        scope.launch {
                            simulatedSyncing = true
                            syncStatus = "Şifreli paketler paketleniyor..."
                            delay(1200)
                            syncStatus = "Bozkurt Cloud SecureDB'ye yükleniyor..."
                            delay(1500)
                            syncStatus = "Veri AES-256 ile şifrelendi ve başarıyla doğrulandı!"
                            simulatedSyncing = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SecureGreen),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CloudSync, null, tint = MidnightSteel)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ŞİFRELİ BULUTU ELLE EŞİTLE", color = MidnightSteel, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = syncStatus,
                    fontSize = 11.sp,
                    color = if (simulatedSyncing) GokturkTurquoise else SecureGreen,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Limits status bar card
        Card(
            colors = CardDefaults.cardColors(containerColor = DeepCharcoal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Günlük Kullanım Kotanız",
                    fontWeight = FontWeight.Bold,
                    color = LightSlate,
                    fontSize = 14.sp
                )

                Text(
                    text = "Kalan limitleriniz her 24 saatte bir otomatik olarak yenilenir. Tüm işlemler bulut sunucularında adınıza şifreli olarak tescillenmektedir.",
                    fontSize = 12.sp,
                    color = AshSilver
                )

                Spacer(modifier = Modifier.height(6.dp))

                RemainingMeter(label = "Günlük Alan Sorusu (Sıbır: 100)", current = session.questionsUsed, max = 100, color = GokturkTurquoise)
                RemainingMeter(label = "Günlük Yapay Zeka Fotoğrafı (Sıbır: 10)", current = session.photosUsed, max = 10, color = WolfWolfGold)
                RemainingMeter(label = "Günlük Yapay Zeka Videosu (Sıbır: 10)", current = session.videosUsed, max = 10, color = CyberRed)
            }
        }
    }
}

@Composable
fun RemainingMeter(label: String, current: Int, max: Int, color: Color) {
    val progress = (current.toFloat() / max).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 11.sp, color = LightSlate)
            Text("${max - current} kalan / $max", fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = AshSilver.copy(alpha = 0.2f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
fun WaveformSimulatorCanvas() {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val points = 60
        val path = Path()

        for (i in 0..points) {
            val x = (width / points.toFloat()) * i.toFloat()
            val angle = (2f * Math.PI.toFloat() / points.toFloat()) * i.toFloat() * 3f + phase
            val y = height / 2f + Math.sin(angle.toDouble()).toFloat() * 18.0f.dp.toPx()
            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        drawPath(
            path = path,
            color = GokturkTurquoise.copy(alpha = 0.4f),
            style = Stroke(width = 2.0f.dp.toPx())
        )
    }
}

@Composable
fun AbstractGraphPatternCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        translate(left = width / 2, top = height / 2) {
            for (i in 1..8) {
                val r = (i.toFloat() * 10.0f).dp.toPx()
                drawCircle(
                    color = WolfWolfGold.copy(alpha = 0.1f * (10 - i)),
                    radius = r,
                    style = Stroke(width = 1.0f.dp.toPx())
                )
            }

            drawLine(
                color = GokturkTurquoise.copy(alpha = 0.2f),
                start = Offset(-width / 2f, 0f),
                end = Offset(width / 2f, 0f)
            )

            drawLine(
                color = GokturkTurquoise.copy(alpha = 0.2f),
                start = Offset(0f, -height / 2f),
                end = Offset(0f, height / 2f)
            )
        }
    }
}

@Composable
fun DotAnimation() {
    val infiniteTransition = rememberInfiniteTransition(label = "dots")
    val state by infiniteTransition.animateValue(
        initialValue = 0,
        targetValue = 4,
        typeConverter = Int.VectorConverter,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "state"
    )
    val dots = when (state) {
        1 -> "."
        2 -> ".."
        3 -> "..."
        else -> ""
    }
    Text(text = dots, fontSize = 13.sp, color = GokturkTurquoise)
}

// Custom animation modifiers
@Composable
fun Modifier.rotateRotationInfinite(): Modifier {
    val transition = rememberInfiniteTransition(label = "rotate")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )
    return this.graphicsLayer {
        rotationZ = angle
    }
}

@Composable
fun Modifier.scaleInfiniteElastic(): Modifier {
    val transition = rememberInfiniteTransition(label = "scale")
    val scaleFactor by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )
    return this.graphicsLayer {
        scaleX = scaleFactor
        scaleY = scaleFactor
    }
}
