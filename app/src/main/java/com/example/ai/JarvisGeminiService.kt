package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.UserGender
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class JarvisIntentType {
    NONE,
    OPEN_APP,
    YOUTUBE_SEARCH,
    YOUTUBE_CHANNEL,
    SPOTIFY_SEARCH,
    WHATSAPP_MESSAGE,
    OPEN_CAMERA,
    MAPS_SEARCH,
    OPEN_SETTINGS,
    LIST_APPS,
    SAVE_MEMORY,
    ANALYZE_SCREEN;

    companion object {
        fun fromRaw(raw: String?): JarvisIntentType {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
        }
    }
}

data class IntentAnalysisResult(
    val intentType: JarvisIntentType = JarvisIntentType.NONE,
    val appName: String = "",
    val query: String = "",
    val recipient: String = "",
    val messageText: String = "",
    val memoryContent: String = "",
    val memoryCategory: MemoryCategory = MemoryCategory.FACT,
    val isSensitiveData: Boolean = false,
    val shouldContinueChat: Boolean = false,
    val assistantReply: String = ""
)

sealed interface ConnectionHealth {
    data object Checking : ConnectionHealth
    data class Connected(val modelId: String) : ConnectionHealth
    data object Offline : ConnectionHealth
    data class Error(val messageTr: String) : ConnectionHealth
}

class JarvisGeminiService {

    companion object {
        private const val TAG = "JarvisGeminiService"
        private const val ROUTER_MODEL = "gemini-3.5-flash-lite"
    }

    private val intentSchema = Schema.obj(
        properties = mapOf(
            "intentType" to Schema.enumeration(
                values = JarvisIntentType.entries.map { it.name },
                description = "Kullanıcının doğal Türkçe mesajındaki ana niyet"
            ),
            "appName" to Schema.string(
                description = "Açılacak uygulamanın adı (ör: YouTube, Spotify, WhatsApp, Instagram, Hesap Makinesi)",
                nullable = true
            ),
            "query" to Schema.string(
                description = "Arama sorgusu, kanal adı, şarkı adı, konum veya ayar bölümü (wifi/bluetooth/sound/display/general)",
                nullable = true
            ),
            "recipient" to Schema.string(
                description = "WhatsApp mesajı gönderilecek kişi adı",
                nullable = true
            ),
            "messageText" to Schema.string(
                description = "WhatsApp için hazırlanacak mesaj içeriği (eğer kullanıcı belirttiyse)",
                nullable = true
            ),
            "memoryContent" to Schema.string(
                description = "Hatırlanması istenen veya faydalı kalıcı kullanıcı tercihi/bilgisi",
                nullable = true
            ),
            "memoryCategory" to Schema.enumeration(
                values = listOf("PREFERENCE", "FACT", "TASK", "HABIT"),
                description = "Hafıza kategorisi"
            ),
            "isSensitiveData" to Schema.boolean(
                description = "Şifre, PIN, kredi kartı, banka bilgisi, TC kimlik gibi hassas veri içeriyorsa true"
            ),
            "shouldContinueChat" to Schema.boolean(
                description = "Hafıza kaydedildikten sonra normal sohbet yanıtına da devam edilmesi gerekiyorsa true"
            ),
            "assistantReply" to Schema.string(
                description = "Doğrudan komutlar veya onay istekleri için JARVIS'in doğal, akıllı, kısa Türkçe yanıtı",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "appName",
            "query",
            "recipient",
            "messageText",
            "memoryContent",
            "assistantReply"
        )
    )

    private val routerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = ROUTER_MODEL,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = intentSchema
                temperature = 0.1f
            },
            systemInstruction = content {
                text(
                    """
                    Sen JARVIS'in niyet ve komut yönlendirme modülüsün. Kullanıcının doğal Türkçe mesajını (günlük konuşma, devrik cümle veya dolaylı ifadeler dahil) analiz et ve JSON döndür.
                    
                    Kurallar:
                    1. "YouTube'u aç", "YouTube'a gir", "YouTube'u başlat", "YouTube'a bakacağım" -> intentType="OPEN_APP", appName="YouTube".
                    2. "YouTube'da X kanalını aç", "YouTube'da Sesegel'e gir" -> intentType="YOUTUBE_CHANNEL", query="Sesegel".
                    3. "YouTube'da X ara", "YouTube'da Minecraft videoları bul" -> intentType="YOUTUBE_SEARCH", query="Minecraft".
                    4. "Spotify'ı aç", "Spotify'a gir" -> intentType="OPEN_APP", appName="Spotify".
                    5. "Spotify'da X şarkısını bul/çal" -> intentType="SPOTIFY_SEARCH", query="X".
                    6. "WhatsApp'ı aç" -> intentType="OPEN_APP", appName="WhatsApp".
                    7. "WhatsApp'ta Ali'ye mesaj yaz", "Ali'ye WhatsApp'tan yarın görüşelim de" -> intentType="WHATSAPP_MESSAGE", recipient="Ali", messageText="Yarın görüşelim" (mesaj metni yoksa messageText boş bırak).
                    8. "Kamerayı aç", "Fotoğraf çekeceğim" -> intentType="OPEN_CAMERA".
                    9. "Google Maps'te İstanbul'u ara", "Haritalarda Taksim'e bak" -> intentType="MAPS_SEARCH", query="İstanbul".
                    10. "Ayarları aç" -> OPEN_SETTINGS (query: "general"), "Wi-Fi ayarlarını aç" -> query="wifi", "Bluetooth ayarları" -> query="bluetooth", "Ses ayarları" -> query="sound", "Ekran ayarları" -> query="display".
                    11. "Hangi uygulamalar yüklü", "Telefonda neler var" -> intentType="LIST_APPS".
                    12. "Bunu hatırla...", "Aklında tut...", "Unutma..." gibi açık hafıza kayıtlarında -> intentType="SAVE_MEMORY", memoryContent="...", isSensitiveData kontrolü yap (şifre/PIN/kart/TC ise isSensitiveData=true). Eğer kullanıcı aynı anda başka bir soru da soruyorsa shouldContinueChat=true yap.
                    13. "Ekranımı analiz et", "Ekranda ne var" (görsel eklenmemişse) -> intentType="ANALYZE_SCREEN".
                    14. Normal sohbet, soru-cevap, kodlama, özetleme, tavsiye, açıklama gibi durumlarda -> intentType="NONE".
                    15. assistantReply: JARVIS gibi sakin, zeki, dostça ve doğal Türkçe bir yanıt cümlesi yaz (ör: "YouTube'da Minecraft videolarını arıyorum.").
                    """.trimIndent()
                )
            }
        )
    }

    private val healthCheckModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = ROUTER_MODEL,
            generationConfig = generationConfig {
                maxOutputTokens = 12
                temperature = 0.0f
            }
        )
    }

    private fun buildChatModel(
        modelId: String,
        memories: List<MemoryEntity>,
        memoryEnabled: Boolean,
        userGender: UserGender
    ): GenerativeModel {
        val trLocale = Locale.forLanguageTag("tr-TR")
        val nowFormatted = SimpleDateFormat("d MMMM yyyy EEEE, HH:mm", trLocale).format(Date())
        val memorySection = if (memoryEnabled && memories.isNotEmpty()) {
            val formatted = memories.take(25).joinToString("\n") { "- [${it.category}] ${it.content}" }
            "\n\nKullanıcı Hakkında Hatırlanan Bilgiler:\n$formatted\nBu bilgileri doğal şekilde bağlamda kullan; robot gibi tekrar etme."
        } else {
            ""
        }
        val genderLine = if (userGender != UserGender.UNSET) {
            "\n- Kullanıcının seçtiği profil: ${userGender.labelTr}. Hitabını buna uygun, saygılı ve doğal tut."
        } else ""

        val systemText = """
            Sen JARVIS'sin: son derece zeki, sakin, sofistike, dost canlısı, gerektiğinde ince esprili ve proaktif bir Türkçe kişisel yapay zeka işletim sistemi asistanısın.
            
            Temel Kuralların:
            - Daima doğal, akıcı ve özenli Türkçe konuş (kullanıcı özellikle başka bir dil istemedikçe).
            - Robotik, kalıplaşmış veya sıkıcı yanıtlardan kaçın; gerçek ve güvenilir bir kişisel asistan gibi davran.
            - Geçmiş konuşma bağlamını ve önceki mesajlara yapılan göndermeleri ("bunu özetle", "az önceki kod", "ona ekle") tam olarak anla.
            - Karmaşık konuları net, yapılandırılmış ve anlaşılır anlat; kod ve teknik konularda temiz Markdown kod blokları (```kotlin vb.) kullan.
            - Yapmadığın veya teknik olarak gerçekleşmemiş bir telefon işlemini asla yapılmış gibi iddia etme.
            - Hassas bilgileri (şifre, kart numarası, kimlik no) izinsiz kaydetmeyi reddet ve kullanıcıyı nazikçe uyar.$genderLine
            - Şu anki tarih ve saat: $nowFormatted$memorySection
        """.trimIndent()

        return Firebase.ai.generativeModel(
            modelName = modelId,
            generationConfig = generationConfig {
                temperature = 0.72f
                topP = 0.92f
            },
            systemInstruction = content { text(systemText) }
        )
    }

    suspend fun verifyConnection(isNetworkAvailable: Boolean, activeModelId: String): ConnectionHealth {
        if (!isNetworkAvailable) {
            return ConnectionHealth.Offline
        }
        return try {
            withTimeout(20_000L) {
                val response = healthCheckModel.generateContent("Bağlantı testi: sadece 'Hazır' yaz.")
                if (!response.text.isNullOrBlank()) {
                    ConnectionHealth.Connected(activeModelId)
                } else {
                    ConnectionHealth.Error("Gemini yanıtı boş döndü.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Connection verification timed out", e)
            ConnectionHealth.Error("Bağlantı doğrulaması zaman aşımına uğradı.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Connection verification failed", e)
            ConnectionHealth.Error(mapExceptionToTurkish(e))
        }
    }

    suspend fun analyzeIntentAndMemory(
        userMessage: String,
        recentMessages: List<MessageEntity>
    ): IntentAnalysisResult {
        val contextSnippet = recentMessages.takeLast(4).joinToString("\n") { msg ->
            val who = if (msg.role == MessageRole.USER) "Kullanıcı" else "JARVIS"
            "$who: ${msg.content.take(180)}"
        }
        val prompt = if (contextSnippet.isNotBlank()) {
            "Son Bağlam:\n$contextSnippet\n\nYeni Kullanıcı Mesajı:\n$userMessage"
        } else {
            userMessage
        }

        return try {
            withTimeout(20_000L) {
                val response = routerModel.generateContent(prompt)
                val raw = response.text ?: return@withTimeout IntentAnalysisResult()
                val json = JSONObject(raw)
                IntentAnalysisResult(
                    intentType = JarvisIntentType.fromRaw(json.optString("intentType", "NONE")),
                    appName = json.optString("appName", "").takeUnless { it == "null" } ?: "",
                    query = json.optString("query", "").takeUnless { it == "null" } ?: "",
                    recipient = json.optString("recipient", "").takeUnless { it == "null" } ?: "",
                    messageText = json.optString("messageText", "").takeUnless { it == "null" } ?: "",
                    memoryContent = json.optString("memoryContent", "").takeUnless { it == "null" } ?: "",
                    memoryCategory = MemoryCategory.fromRaw(json.optString("memoryCategory", "FACT")),
                    isSensitiveData = json.optBoolean("isSensitiveData", false),
                    shouldContinueChat = json.optBoolean("shouldContinueChat", false),
                    assistantReply = json.optString("assistantReply", "").takeUnless { it == "null" } ?: ""
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Intent routing failed, falling back to direct chat", e)
            IntentAnalysisResult(intentType = JarvisIntentType.NONE)
        }
    }

    fun streamChatResponse(
        modelId: String,
        historyMessages: List<MessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        memories: List<MemoryEntity>,
        memoryEnabled: Boolean,
        userGender: UserGender = UserGender.UNSET
    ): Flow<String> = flow {
        val model = buildChatModel(modelId, memories, memoryEnabled, userGender)

        // Convert recent messages to Gemini Content history (excluding error messages and current prompt)
        val validHistory = historyMessages
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(18)
            .map { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                content(role) { text(msg.content) }
            }

        val chat = model.startChat(history = validHistory)

        val requestContent: Content = if (attachedBitmap != null) {
            val effectivePrompt = userPrompt.ifBlank {
                "Bu görseli veya ekran görüntüsünü detaylıca Türkçe analiz et. Ekranda ne göründüğünü, önemli metinleri ve kullanıcıya nasıl yardımcı olabileceğini açıkla."
            }
            content("user") {
                image(attachedBitmap)
                text(effectivePrompt)
            }
        } else {
            content("user") {
                text(userPrompt)
            }
        }

        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            chat.sendMessageStream(requestContent).collect { chunk ->
                val part = chunk.text.orEmpty()
                if (part.isNotEmpty()) {
                    accumulated.append(part)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Yapay zeka boş bir yanıt döndürdü.")
        }
    }

    fun mapExceptionToTurkish(throwable: Throwable): String {
        val msg = throwable.message.orEmpty()
        return when {
            throwable is TimeoutCancellationException ->
                "İstek 60 saniye içinde yanıtlanamadı. İnternet bağlantınızı kontrol edip tekrar deneyin."
            msg.contains("403", ignoreCase = true) || msg.contains("AppCheck", ignoreCase = true) ->
                "Güvenlik doğrulaması (App Check) başarısız oldu. Uygulama yapılandırmasını veya internet erişimini kontrol edin."
            msg.contains("quota", ignoreCase = true) || msg.contains("429", ignoreCase = true) ->
                "Gemini kullanım kotasına ulaşıldı. Lütfen kısa bir süre sonra tekrar deneyin."
            msg.contains("network", ignoreCase = true) ||
                msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("timeout", ignoreCase = true) ->
                "Ağ bağlantısı kurulamadı. İnternet erişiminizi kontrol edip yeniden deneyin."
            msg.contains("billing", ignoreCase = true) ->
                "Seçili model için faturalandırma etkinleştirilmemiş olabilir. Ayarlardan Gemini 3.8 Flash modelini seçebilirsiniz."
            else ->
                "Gemini bağlantısında beklenmeyen bir sorun oluştu: ${throwable.localizedMessage ?: "Bilinmeyen hata"}"
        }
    }
}
