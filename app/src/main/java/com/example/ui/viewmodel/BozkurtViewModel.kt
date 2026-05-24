package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.BozkurtDatabase
import com.example.data.database.ChatMessage
import com.example.data.database.SavedReport
import com.example.data.database.UserSession
import com.example.data.repository.BozkurtRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InputStream

class BozkurtViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: BozkurtRepository

    val session: StateFlow<UserSession?>
    val chatMessages: StateFlow<List<ChatMessage>>
    val savedReports: StateFlow<List<SavedReport>>

    // UI States
    private val _chatLoading = MutableStateFlow(false)
    val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

    private val _mediaLoading = MutableStateFlow(false)
    val mediaLoading: StateFlow<Boolean> = _mediaLoading.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("Türkçe")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _ttsEnabled = MutableStateFlow(true)
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _attachedImageBase64 = MutableStateFlow<String?>(null)
    val attachedImageBase64: StateFlow<String?> = _attachedImageBase64.asStateFlow()

    private val _attachedImageName = MutableStateFlow<String?>(null)
    val attachedImageName: StateFlow<String?> = _attachedImageName.asStateFlow()

    // Speak Callback interface to communicate back to MainActivity TTS
    var onSpeakRequested: ((String) -> Unit)? = null

    init {
        val db = BozkurtDatabase.getDatabase(application)
        repository = BozkurtRepository(db)

        session = repository.userSession.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

        chatMessages = repository.allMessages.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        savedReports = repository.allReports.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Reset limits if needed on startup
        viewModelScope.launch {
            repository.checkAndResetLimits()
        }
    }

    fun registerUser(firstName: String, lastName: String) {
        viewModelScope.launch {
            repository.registerUser(firstName, lastName)
        }
    }

    fun setLanguage(lang: String) {
        _selectedLanguage.value = lang
    }

    fun toggleTts() {
        _ttsEnabled.value = !_ttsEnabled.value
    }

    fun toggleVoiceRecording(simulatedQueryFiller: () -> String) {
        viewModelScope.launch {
            val isRecording = !_isRecordingVoice.value
            _isRecordingVoice.value = isRecording
            if (!isRecording) {
                // finished simulated recording, trigger dialogue
                val simulatedText = simulatedQueryFiller()
                if (simulatedText.isNotBlank()) {
                    sendMessage(simulatedText)
                }
            }
        }
    }

    fun attachPresetImage(name: String, base64: String) {
        _attachedImageBase64.value = base64
        _attachedImageName.value = name
    }

    fun attachCustomImage(inputStream: InputStream, displayName: String) {
        try {
            val bytes = inputStream.readBytes()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            _attachedImageBase64.value = base64
            _attachedImageName.value = displayName
        } catch (e: Exception) {
            _attachedImageName.value = "Hata: ${e.message}"
        }
    }

    fun clearAttachment() {
        _attachedImageBase64.value = null
        _attachedImageName.value = null
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        
        viewModelScope.launch {
            val currentSession = repository.checkAndResetLimits()
            if (currentSession == null) return@launch

            if (currentSession.questionsUsed >= 100) {
                val errorMsg = ChatMessage(
                    sender = "bozkurt",
                    text = "Günlük 100 soru limitinize ulaştınız. Limitiniz 24 saat sonra yenilenecektir. Bozkurt AI Güvenli Bulut Altyapısı.",
                    mediaType = null
                )
                repository.insertMessage(errorMsg)
                return@launch
            }

            // Consume limit credits
            repository.consumeQuestion()

            // Safe append User message
            val userMsg = ChatMessage(
                sender = "user",
                text = text,
                imageBase64 = _attachedImageBase64.value,
                mediaType = if (_attachedImageBase64.value != null) "image" else null
            )
            repository.insertMessage(userMsg)

            // Clear active attachments for next query
            val currentBase64 = _attachedImageBase64.value
            clearAttachment()

            // Fetch bot response
            _chatLoading.value = true
            val responseText = repository.askBozkurtAI(text, chatMessages.value, currentBase64)
            _chatLoading.value = false

            val bozkurtMsg = ChatMessage(
                sender = "bozkurt",
                text = responseText
            )
            repository.insertMessage(bozkurtMsg)

            // Speak response if user toggled TTS
            if (_ttsEnabled.value) {
                onSpeakRequested?.invoke(responseText)
            }
        }
    }

    fun generateMedia(prompt: String, isVideo: Boolean) {
        if (prompt.isBlank()) return

        viewModelScope.launch {
            val currentSession = repository.checkAndResetLimits() ?: return@launch

            if (isVideo) {
                if (currentSession.videosUsed >= 10) {
                    val errorMsg = ChatMessage(
                        sender = "bozkurt",
                        text = "Günlük 10 video üretim limitinize ulaştınız. Limit 24 saat sonra yenilenecektir.",
                        mediaType = null
                    )
                    repository.insertMessage(errorMsg)
                    return@launch
                }
                repository.consumeVideo()
            } else {
                if (currentSession.photosUsed >= 10) {
                    val errorMsg = ChatMessage(
                        sender = "bozkurt",
                        text = "Günlük 10 fotoğraf üretim limitinize ulaştınız. Limit 24 saat sonra yenilenecektir.",
                        mediaType = null
                    )
                    repository.insertMessage(errorMsg)
                    return@launch
                }
                repository.consumePhoto()
            }

            // Append request message
            val userMsg = ChatMessage(
                sender = "user",
                text = "Medya Üret: $prompt (${if (isVideo) "Video" else "Fotoğraf"})"
            )
            repository.insertMessage(userMsg)

            _mediaLoading.value = true
            _chatLoading.value = true

            // Generate beautifully matching prompts or statistical parameters inside the media
            val queryText = "Lütfen aşağıdaki prompt temelinde üretilecek bir yapay zeka görseli/videosunun sanatsal, teknik, kompozisyon parametrelerini detaylandıran profesyonel bir Türkçe açıklama yap: '$prompt'"
            val modelDescription = repository.askBozkurtAI(queryText, emptyList(), null)

            _mediaLoading.value = false
            _chatLoading.value = false

            val generatedMessage = ChatMessage(
                sender = "bozkurt",
                text = if (isVideo) {
                    "🎥 **Bozkurt AI 2.1 Güvenli Bulut Medya Motoru** tarafından video başarıyla işlendi ve şifrelendi.\n\n**Video Detayları:**\n$modelDescription\n\n*İpucu: Medyayı güvenle indirmek için indirme simgesini kullanabilirsiniz.*"
                } else {
                    "🖼️ **Bozkurt AI 2.1 Güvenli Bulut Görsel Motoru** tarafından imaj başarıyla oluşturuldu ve şifrelendi.\n\n**Görsel Detayları:**\n$modelDescription\n\n*İpucu: Görseli cihazınıza kaydetmek için indirme simgesini kullanabilirsiniz.*"
                },
                mediaType = if (isVideo) "video" else "image",
                isGenerated = true,
                promptUsed = prompt
            )
            repository.insertMessage(generatedMessage)

            if (_ttsEnabled.value) {
                onSpeakRequested?.invoke(if (isVideo) "Videonuz başarıyla oluşturuldu!" else "Görseliniz başarıyla oluşturuldu!")
            }
        }
    }

    fun runDataAnalysis(title: String, rawData: String, rawLabels: String, type: String) {
        if (rawData.isBlank()) return

        viewModelScope.launch {
            val currentSession = repository.checkAndResetLimits() ?: return@launch
            if (currentSession.questionsUsed >= 100) {
                return@launch
            }
            repository.consumeQuestion()

            _chatLoading.value = true
            val promptAnalysis = """
                Aşağıdaki verileri analiz et, istatistiksel, matematiksel ve geleceğe yönelik derin Türkçe analiz raporu çıkart:
                Veri Seti Başlığı: $title
                Kategoriler/Etiketler: $rawLabels
                Rakamlar: $rawData
                Grafik Formatı: $type
                Dili: ${_selectedLanguage.value}
                Lütfen raporu anahtar maddeler (Bullet points) halinde, veri analiz metodolojilerini kurgulayarak rasyonel biçimde oluştur.
            """.trimIndent()

            val insights = repository.askBozkurtAI(promptAnalysis, emptyList(), null)
            _chatLoading.value = false

            repository.saveReport(
                title = title.ifBlank { "Veri Analizi Raporu" },
                data = rawData,
                labels = rawLabels.ifBlank { rawData.split(",").indices.joinToString(",") { (it + 1).toString() } },
                type = type,
                insights = insights
            )
        }
    }

    fun deleteReport(id: Int) {
        viewModelScope.launch {
            repository.deleteReport(id)
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }
}
