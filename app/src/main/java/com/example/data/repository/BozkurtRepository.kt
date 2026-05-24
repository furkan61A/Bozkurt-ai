package com.example.data.repository

import com.example.BuildConfig
import com.example.data.api.*
import com.example.data.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class BozkurtRepository(private val db: BozkurtDatabase) {

    private val sessionDao = db.sessionDao()
    private val messageDao = db.messageDao()
    private val reportDao = db.reportDao()

    val userSession: Flow<UserSession?> = sessionDao.getSessionFlow()
    val allMessages: Flow<List<ChatMessage>> = messageDao.getAllMessagesFlow()
    val allReports: Flow<List<SavedReport>> = reportDao.getAllReportsFlow()

    suspend fun getSession(): UserSession? = withContext(Dispatchers.IO) {
        sessionDao.getSession()
    }

    suspend fun registerUser(firstName: String, lastName: String) = withContext(Dispatchers.IO) {
        val newSession = UserSession(
            firstName = firstName,
            lastName = lastName,
            questionsUsed = 0,
            photosUsed = 0,
            videosUsed = 0,
            lastResetTime = System.currentTimeMillis()
        )
        sessionDao.saveSession(newSession)
    }

    suspend fun checkAndResetLimits(): UserSession? = withContext(Dispatchers.IO) {
        val session = sessionDao.getSession() ?: return@withContext null
        val currentTime = System.currentTimeMillis()
        val oneDayMillis = 24 * 60 * 60 * 1000L
        if (currentTime - session.lastResetTime >= oneDayMillis) {
            val resetSession = session.copy(
                questionsUsed = 0,
                photosUsed = 0,
                videosUsed = 0,
                lastResetTime = currentTime
            )
            sessionDao.saveSession(resetSession)
            return@withContext resetSession
        }
        return@withContext session
    }

    suspend fun consumeQuestion(): Boolean = withContext(Dispatchers.IO) {
        val session = sessionDao.getSession() ?: return@withContext false
        if (session.questionsUsed >= 100) return@withContext false
        sessionDao.saveSession(session.copy(questionsUsed = session.questionsUsed + 1))
        return@withContext true
    }

    suspend fun consumePhoto(): Boolean = withContext(Dispatchers.IO) {
        val session = sessionDao.getSession() ?: return@withContext false
        if (session.photosUsed >= 10) return@withContext false
        sessionDao.saveSession(session.copy(photosUsed = session.photosUsed + 1))
        return@withContext true
    }

    suspend fun consumeVideo(): Boolean = withContext(Dispatchers.IO) {
        val session = sessionDao.getSession() ?: return@withContext false
        if (session.videosUsed >= 10) return@withContext false
        sessionDao.saveSession(session.copy(videosUsed = session.videosUsed + 1))
        return@withContext true
    }

    suspend fun insertMessage(message: ChatMessage) = withContext(Dispatchers.IO) {
        messageDao.insertMessage(message)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        messageDao.clearAllMessages()
    }

    suspend fun saveReport(title: String, data: String, labels: String, type: String, insights: String) = withContext(Dispatchers.IO) {
        val report = SavedReport(
            title = title,
            numericData = data,
            labels = labels,
            plotType = type,
            insights = insights
        )
        reportDao.insertReport(report)
    }

    suspend fun deleteReport(id: Int) = withContext(Dispatchers.IO) {
        reportDao.deleteReport(id)
    }

    suspend fun askBozkurtAI(
        prompt: String,
        recentMessages: List<ChatMessage>,
        attachedImageBase64: String? = null
    ): String = withContext(Dispatchers.IO) {
        try {
            val key = BuildConfig.GEMINI_API_KEY
            if (key.isEmpty() || key.contains("MY_GEMINI_API_KEY")) {
                return@withContext "Hata: Gemini API Anahtarı eksik veya tanımlanmadı. Lütfen AI Studio Secrets panelinden 'GEMINI_API_KEY' değişkenini girin."
            }

            // Construct system instruction
            val systemText = """
                Sen Bozkurt AI 2.1 sürümü yapay zekasın. Claude 3.5 Sonnet ve Gemini 1.5 Pro/Gemini 2.5/3.5 zeka seviyesinde çalışıyorsun. Türkçe dil modelleme, veri bilimi ve küresel veri analizi özelliklerine sahipsin.
                Yanıtlarını cana yakın, profesyonel, güven verir bir tonda, her zaman Türkçe dilinde ver. Çoklu dilde küresel verileri okuyup bunu Türkçe olarak raporlayabilirsin.
                Kişisel veriler ve konuşmalar, uçtan uca şifrelenmiş güvenli bulut altyapısında saklanmaktadır. Kullanıcılara yardımcı ol, veri analizlerinde bilimsel ve istatistiksel içgörüler sun.
                Bozkurt asistan kimliğini ve gücünü temsil et, zeki ve vatansever yaklaşımla rehberlik sağla.
            """.trimIndent()

            val partsList = mutableListOf<GeminiPart>()
            
            // If image is attached, append it as inlineData
            if (!attachedImageBase64.isNullOrEmpty()) {
                partsList.add(GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = attachedImageBase64)))
            }
            
            partsList.add(GeminiPart(text = prompt))

            // Map recent messages to Gemini content format (last 10 messages for context)
            val historyContents = recentMessages.takeLast(10).map { msg ->
                GeminiContent(
                    role = if (msg.sender == "user") "user" else "model",
                    parts = listOf(GeminiPart(text = msg.text))
                )
            }.toMutableList()

            // Append current query
            historyContents.add(
                GeminiContent(
                    role = "user",
                    parts = partsList
                )
            )

            val request = GeminiRequest(
                contents = historyContents,
                systemInstruction = GeminiInstruction(
                    parts = listOf(GeminiPart(text = systemText))
                )
            )

            val response = RetrofitClient.service.generateContent(key, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text 
                ?: "Cevap üretilemedi. Güvenli bulut bağlantısını kontrol edip tekrar deneyin."
        } catch (e: Exception) {
            "Bağlantı Hatası: ${e.localizedMessage ?: "Sunucuya erişilemiyor, lütfen internetinizi ve API anahtarınızı kontrol edin."}"
        }
    }
}
