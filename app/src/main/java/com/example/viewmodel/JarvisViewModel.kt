package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ConnectionHealth
import com.example.ai.JarvisGeminiService
import com.example.ai.JarvisIntentType
import com.example.data.local.ActionStatus
import com.example.data.local.ConversationSummary
import com.example.data.local.JarvisDatabase
import com.example.data.local.JarvisRepository
import com.example.data.local.JarvisSettings
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserGender
import com.example.system.AndroidActionExecutor
import com.example.system.InstalledAppInfo
import com.example.system.PhoneActionResult
import com.example.system.ScreenCaptureEvent
import com.example.system.ScreenCaptureManager
import com.example.system.ScreenProjectionService
import com.example.system.VoiceManager
import com.example.system.VoiceRuntimeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class JarvisCoreState(val labelTr: String) {
    IDLE("Beklemede"),
    LISTENING("Dinliyor"),
    THINKING("Düşünüyor"),
    SPEAKING("Konuşuyor"),
    PROCESSING_COMMAND("Komut İşleniyor"),
    ERROR("Sistem Hatası")
}

data class PendingAttachment(
    val uri: Uri?,
    val bitmap: Bitmap,
    val label: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "JarvisViewModel"
    }

    private val appContext = application.applicationContext
    private val repository = JarvisRepository(
        dao = JarvisDatabase.getInstance(appContext).jarvisDao(),
        settingsDataStore = SettingsDataStore(appContext)
    )
    private val geminiService = JarvisGeminiService()
    val actionExecutor = AndroidActionExecutor(appContext)

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _connectionHealth = MutableStateFlow<ConnectionHealth>(ConnectionHealth.Checking)
    val connectionHealth: StateFlow<ConnectionHealth> = _connectionHealth.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isProcessingCommand = MutableStateFlow(false)

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _uiNotice = MutableStateFlow<String?>(null)
    val uiNotice: StateFlow<String?> = _uiNotice.asStateFlow()

    private val _requestScreenCaptureConsent = MutableStateFlow(false)
    val requestScreenCaptureConsent: StateFlow<Boolean> = _requestScreenCaptureConsent.asStateFlow()

    private val _showGenderPrompt = MutableStateFlow(true)
    val showGenderPrompt: StateFlow<Boolean> = _showGenderPrompt.asStateFlow()

    val settings: StateFlow<JarvisSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = JarvisSettings()
    )

    val conversations: StateFlow<List<ConversationSummary>> = _searchQuery
        .flatMapLatest { q -> repository.observeConversations(q) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val messages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val memories: StateFlow<List<MemoryEntity>> = repository.observeMemories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val voiceManager: VoiceManager = VoiceManager(
        context = appContext,
        onFinalSpeechResult = { transcript ->
            viewModelScope.launch {
                if (transcript.isNotBlank()) {
                    sendMessage(transcript)
                }
            }
        },
        onWakeWordDetected = {
            viewModelScope.launch {
                _uiNotice.value = "JARVIS uyandırıldı, sizi dinliyorum."
            }
        },
        onSpeechFinishedForContinuousMode = {
            viewModelScope.launch {
                val s = settings.value
                if (s.continuousVoiceMode && !_isGenerating.value) {
                    delay(450L)
                    if (voiceManager.hasRecordAudioPermission() && !voiceManager.state.value.isSpeaking) {
                        voiceManager.startListening(wakeWordMode = false)
                    }
                } else if (s.wakeWordEnabled && !_isGenerating.value && voiceManager.hasRecordAudioPermission()) {
                    delay(500L)
                    voiceManager.startListening(wakeWordMode = true)
                }
            }
        }
    )

    val voiceState: StateFlow<VoiceRuntimeState> = voiceManager.state

    val coreState: StateFlow<JarvisCoreState> = combine(
        voiceManager.state,
        _isGenerating,
        _isProcessingCommand,
        _connectionHealth
    ) { voice, generating, processingCmd, health ->
        when {
            processingCmd -> JarvisCoreState.PROCESSING_COMMAND
            voice.isListening -> JarvisCoreState.LISTENING
            generating -> JarvisCoreState.THINKING
            voice.isSpeaking -> JarvisCoreState.SPEAKING
            health is ConnectionHealth.Error || health is ConnectionHealth.Offline -> JarvisCoreState.ERROR
            else -> JarvisCoreState.IDLE
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JarvisCoreState.IDLE
    )

    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            _activeConversationId.value = repository.getOrCreateActiveConversation()
        }
        viewModelScope.launch {
            settings.collectLatest { s ->
                voiceManager.updateSpeechSettings(
                    voiceName = s.selectedVoiceName,
                    rate = s.speechRate,
                    pitch = s.speechPitch,
                    volume = s.speechVolume,
                    muted = s.isMuted
                )
            }
        }
        viewModelScope.launch {
            ScreenProjectionService.events.collect { event ->
                when (event) {
                    is ScreenCaptureEvent.Captured -> {
                        val uri = withContext(Dispatchers.IO) {
                            ScreenCaptureManager.cacheBitmapToUri(appContext, event.bitmap)
                        }
                        _pendingAttachment.value = PendingAttachment(
                            uri = uri,
                            bitmap = event.bitmap,
                            label = "Yakalanan Ekran"
                        )
                        _uiNotice.value = "Ekran karesi yakalandı. Sorunuzu yazabilir veya doğrudan analiz için gönderebilirsiniz."
                    }
                    is ScreenCaptureEvent.Failed -> {
                        _uiNotice.value = event.messageTr
                    }
                }
            }
        }
        refreshInstalledApps()
        checkGeminiConnection()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = actionExecutor.getInstalledLaunchableApps()
            _installedApps.value = apps
        }
    }

    fun checkGeminiConnection() {
        viewModelScope.launch {
            _connectionHealth.value = ConnectionHealth.Checking
            val isOnline = actionExecutor.isNetworkConnected()
            val health = geminiService.verifyConnection(
                isNetworkAvailable = isOnline,
                activeModelId = settings.value.selectedModelId
            )
            _connectionHealth.value = health
        }
    }

    fun startNewConversation() {
        stopGeneration()
        viewModelScope.launch {
            val newId = repository.createNewConversation()
            _activeConversationId.value = newId
            _pendingAttachment.value = null
            _uiNotice.value = "Yeni sohbet başlatıldı."
        }
    }

    fun selectConversation(conversationId: Long) {
        stopGeneration()
        _activeConversationId.value = conversationId
        _pendingAttachment.value = null
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = repository.getOrCreateActiveConversation()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun attachImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                ScreenCaptureManager.loadScaledBitmap(appContext, uri)
            }
            if (bitmap != null) {
                _pendingAttachment.value = PendingAttachment(
                    uri = uri,
                    bitmap = bitmap,
                    label = "Seçilen Görsel"
                )
            } else {
                _uiNotice.value = "Görsel yüklenemedi. Lütfen başka bir görsel seçin."
            }
        }
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    fun requestScreenCaptureConsent(show: Boolean) {
        _requestScreenCaptureConsent.value = show
    }

    fun showNotice(message: String) {
        _uiNotice.value = message
    }

    fun clearNotice() {
        _uiNotice.value = null
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        val attachment = _pendingAttachment.value
        if (text.isBlank() && attachment == null) return

        if (_isGenerating.value) {
            stopGeneration()
        }

        _pendingAttachment.value = null
        voiceManager.stopSpeaking()

        generationJob = viewModelScope.launch {
            val convId = _activeConversationId.value ?: repository.getOrCreateActiveConversation().also {
                _activeConversationId.value = it
            }

            val displayText = text.ifBlank { "Bu ekran görüntüsünü / görseli analiz et." }
            val userMsgId = repository.insertMessage(
                MessageEntity(
                    conversationId = convId,
                    role = MessageRole.USER,
                    content = displayText,
                    imageUriString = attachment?.uri?.toString()
                )
            )
            repository.updateConversationTitleIfDefault(convId, displayText)

            if (!actionExecutor.isNetworkConnected()) {
                _connectionHealth.value = ConnectionHealth.Offline
                val offlineMsg = "İnternet bağlantısı bulunamadı. Gemini yapay zeka motoruna ulaşmak için ağ bağlantınızı kontrol edin."
                repository.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = offlineMsg,
                        isError = true
                    )
                )
                return@launch
            }

            _isGenerating.value = true
            _streamingText.value = ""

            try {
                val historyBeforeCurrent = repository.getMessagesOnce(convId)
                    .filter { it.id != userMsgId }

                if (attachment != null) {
                    streamGeminiAnswer(
                        convId = convId,
                        history = historyBeforeCurrent,
                        userPrompt = displayText,
                        bitmap = attachment.bitmap
                    )
                    return@launch
                }

                // Analyze intent & memory using fast Gemini structured router
                val analysis = geminiService.analyzeIntentAndMemory(displayText, historyBeforeCurrent)
                val currentSettings = settings.value

                when (analysis.intentType) {
                    JarvisIntentType.OPEN_APP -> {
                        _isProcessingCommand.value = true
                        val res = actionExecutor.openApp(analysis.appName.ifBlank { displayText })
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "OPEN_APP", analysis.appName, res)
                    }

                    JarvisIntentType.YOUTUBE_SEARCH -> {
                        _isProcessingCommand.value = true
                        val q = analysis.query.ifBlank { displayText }
                        val res = actionExecutor.searchYouTube(q)
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "YOUTUBE_SEARCH", q, res)
                    }

                    JarvisIntentType.YOUTUBE_CHANNEL -> {
                        _isProcessingCommand.value = true
                        val ch = analysis.query.ifBlank { analysis.appName }
                        val res = actionExecutor.openYouTubeChannel(ch)
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "YOUTUBE_CHANNEL", ch, res)
                    }

                    JarvisIntentType.SPOTIFY_SEARCH -> {
                        _isProcessingCommand.value = true
                        val song = analysis.query.ifBlank { displayText }
                        val res = actionExecutor.searchSpotify(song)
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "SPOTIFY_SEARCH", song, res)
                    }

                    JarvisIntentType.OPEN_CAMERA -> {
                        _isProcessingCommand.value = true
                        val res = actionExecutor.openCamera()
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "OPEN_CAMERA", "Kamera", res)
                    }

                    JarvisIntentType.MAPS_SEARCH -> {
                        _isProcessingCommand.value = true
                        val place = analysis.query.ifBlank { displayText }
                        val res = actionExecutor.searchMaps(place)
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "MAPS_SEARCH", place, res)
                    }

                    JarvisIntentType.OPEN_SETTINGS -> {
                        _isProcessingCommand.value = true
                        val sec = analysis.query.ifBlank { "general" }
                        val res = actionExecutor.openSettings(sec)
                        _isProcessingCommand.value = false
                        saveAndSpeakCommandOutcome(convId, "OPEN_SETTINGS", sec, res)
                    }

                    JarvisIntentType.LIST_APPS -> {
                        _isProcessingCommand.value = true
                        val apps = withContext(Dispatchers.IO) {
                            actionExecutor.getInstalledLaunchableApps()
                        }
                        _installedApps.value = apps
                        _isProcessingCommand.value = false
                        val reply = if (apps.isEmpty()) {
                            "Cihazda başlatılabilir harici uygulama listelenemedi."
                        } else {
                            val listText = apps.take(25).joinToString("\n") { "- **${it.label}** (`${it.packageName}`)" }
                            val more = if (apps.size > 25) "\n\n...ve toplam **${apps.size}** uygulama bulundu." else ""
                            "Cihazınızda tespit ettiğim yüklü uygulamalardan bazıları:\n\n$listText$more\n\nHerhangi birini açmamı isterseniz adını söylemeniz yeterli."
                        }
                        emitDirectAssistantReply(convId, reply)
                    }

                    JarvisIntentType.WHATSAPP_MESSAGE -> {
                        prepareWhatsAppConfirmation(
                            convId = convId,
                            recipientName = analysis.recipient,
                            messageText = analysis.messageText
                        )
                    }

                    JarvisIntentType.SAVE_MEMORY -> {
                        if (!currentSettings.memoryEnabled) {
                            emitDirectAssistantReply(
                                convId,
                                "Hafıza sistemi şu anda Ayarlar bölümünden devre dışı bırakılmış durumda. Kaydetmemi isterseniz önce hafıza özelliğini etkinleştirebilirsiniz."
                            )
                        } else if (analysis.isSensitiveData) {
                            emitDirectAssistantReply(
                                convId,
                                "Güvenliğiniz ve gizliliğiniz için şifre, PIN, kart numarası veya kimlik bilgileri gibi hassas verileri hafızaya kaydetmiyorum."
                            )
                        } else {
                            val memText = analysis.memoryContent.ifBlank { displayText }
                            repository.addMemory(memText, analysis.memoryCategory)
                            if (analysis.shouldContinueChat) {
                                _uiNotice.value = "Hafızaya kaydedildi: $memText"
                                streamGeminiAnswer(convId, historyBeforeCurrent, displayText, null)
                            } else {
                                val confirm = analysis.assistantReply.ifBlank {
                                    "Anlaşıldı, bunu hafızama kaydettim: \"$memText\"."
                                }
                                emitDirectAssistantReply(convId, confirm)
                            }
                        }
                    }

                    JarvisIntentType.ANALYZE_SCREEN -> {
                        repository.insertMessage(
                            MessageEntity(
                                conversationId = convId,
                                role = MessageRole.ASSISTANT,
                                content = "Ekran analizi için açık onayınız gerekiyor. Aşağıdaki seçenekten cihaz ekranının tek bir karesini yakalayabilir veya analiz etmem için bir ekran görüntüsü seçebilirsiniz.",
                                actionType = "SCREEN_ANALYSIS_PROMPT",
                                actionTitle = "Ekran Analizi Seçenekleri",
                                actionStatus = ActionStatus.PENDING_CONFIRMATION
                            )
                        )
                    }

                    JarvisIntentType.NONE -> {
                        streamGeminiAnswer(
                            convId = convId,
                            history = historyBeforeCurrent,
                            userPrompt = displayText,
                            bitmap = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during sendMessage", e)
                val errorMsg = geminiService.mapExceptionToTurkish(e)
                _connectionHealth.value = ConnectionHealth.Error(errorMsg)
                repository.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = errorMsg,
                        isError = true
                    )
                )
            } finally {
                _streamingText.value = null
                _isGenerating.value = false
                _isProcessingCommand.value = false
            }
        }
    }

    private suspend fun streamGeminiAnswer(
        convId: Long,
        history: List<MessageEntity>,
        userPrompt: String,
        bitmap: Bitmap?
    ) {
        val s = settings.value
        val memoriesList = if (s.memoryEnabled) repository.getMemoriesOnce() else emptyList()
        var latestText = ""
        try {
            geminiService.streamChatResponse(
                modelId = s.selectedModelId,
                historyMessages = history,
                userPrompt = userPrompt,
                attachedBitmap = bitmap,
                memories = memoriesList,
                memoryEnabled = s.memoryEnabled,
                userGender = s.userGender
            ).collect { accumulated ->
                latestText = accumulated
                _streamingText.value = accumulated
            }
            _connectionHealth.value = ConnectionHealth.Connected(s.selectedModelId)
            _streamingText.value = null
            repository.insertMessage(
                MessageEntity(
                    conversationId = convId,
                    role = MessageRole.ASSISTANT,
                    content = latestText
                )
            )
            if (s.autoSpeakResponses && !s.isMuted) {
                voiceManager.speak(latestText)
            }
        } catch (e: CancellationException) {
            if (latestText.isNotBlank()) {
                repository.insertMessage(
                    MessageEntity(
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = "$latestText\n\n*(Yanıt kullanıcı tarafından durduruldu.)*"
                    )
                )
            }
            throw e
        }
    }

    private suspend fun saveAndSpeakCommandOutcome(
        convId: Long,
        actionType: String,
        actionTarget: String,
        result: PhoneActionResult
    ) {
        val (status, messageTr) = when (result) {
            is PhoneActionResult.Launched -> ActionStatus.EXECUTED to result.messageTr
            is PhoneActionResult.AppNotInstalled -> ActionStatus.FAILED to result.messageTr
            is PhoneActionResult.NeedsPermission -> ActionStatus.FAILED to result.messageTr
            is PhoneActionResult.Failed -> ActionStatus.FAILED to result.messageTr
        }
        repository.insertMessage(
            MessageEntity(
                conversationId = convId,
                role = MessageRole.ASSISTANT,
                content = messageTr,
                actionType = actionType,
                actionTitle = actionTarget,
                actionStatus = status,
                isError = status == ActionStatus.FAILED
            )
        )
        val s = settings.value
        if (s.autoSpeakResponses && !s.isMuted) {
            voiceManager.speak(messageTr)
        }
    }

    private suspend fun emitDirectAssistantReply(convId: Long, reply: String) {
        repository.insertMessage(
            MessageEntity(
                conversationId = convId,
                role = MessageRole.ASSISTANT,
                content = reply
            )
        )
        val s = settings.value
        if (s.autoSpeakResponses && !s.isMuted) {
            voiceManager.speak(reply)
        }
    }

    private suspend fun prepareWhatsAppConfirmation(
        convId: Long,
        recipientName: String,
        messageText: String
    ) {
        if (!actionExecutor.isPackageInstalled("com.whatsapp") &&
            !actionExecutor.isPackageInstalled("com.whatsapp.w4b")
        ) {
            emitDirectAssistantReply(
                convId,
                "WhatsApp cihazınızda yüklü görünmüyor. Bu nedenle mesaj hazırlanamadı."
            )
            return
        }

        val contact = withContext(Dispatchers.IO) {
            actionExecutor.findContactPhone(recipientName)
        }
        val hasContactsPerm = actionExecutor.hasContactsPermission()
        val resolvedName = contact?.displayName ?: recipientName.ifBlank { "Seçilecek Kişi" }
        val resolvedPhone = contact?.phoneNumber ?: ""
        val resolvedMsg = messageText.ifBlank { "Merhaba!" }

        val payloadJson = JSONObject().apply {
            put("recipient", resolvedName)
            put("phone", resolvedPhone)
            put("message", resolvedMsg)
            put("hasContactsPerm", hasContactsPerm)
        }.toString()

        val contactNote = when {
            contact != null -> "Rehberde **${contact.displayName}** (${contact.phoneNumber}) bulundu."
            !hasContactsPerm -> "Rehber izni verilmediği için numara otomatik aranamadı; onaylarsanız WhatsApp paylaşım ekranından kişiyi seçebilirsiniz."
            recipientName.isNotBlank() -> "\"$recipientName\" rehberde bulunamadı; onaylarsanız WhatsApp üzerinden kişiyi seçebilirsiniz."
            else -> "Onayınızdan sonra WhatsApp açılacaktır."
        }

        val reply = "Mesaj göndermeden önce onayınızı istiyorum. $contactNote\n\nAlıcı ve mesajı aşağıdan doğrulayıp düzenleyebilirsiniz:"
        repository.insertMessage(
            MessageEntity(
                conversationId = convId,
                role = MessageRole.ASSISTANT,
                content = reply,
                actionType = "WHATSAPP_MESSAGE",
                actionTitle = "WhatsApp Mesaj Onayı",
                actionTarget = resolvedName,
                actionPayload = payloadJson,
                actionStatus = ActionStatus.PENDING_CONFIRMATION
            )
        )
        val s = settings.value
        if (s.autoSpeakResponses && !s.isMuted) {
            voiceManager.speak("WhatsApp mesajını göndermeden önce onayınızı bekliyorum.")
        }
    }

    fun confirmWhatsAppAction(messageId: Long, recipient: String, phone: String, messageText: String) {
        viewModelScope.launch {
            val result = actionExecutor.openWhatsAppWithPreparedMessage(
                phoneNumber = phone.ifBlank { null },
                message = messageText
            )
            val (status, statusText) = when (result) {
                is PhoneActionResult.Launched -> ActionStatus.EXECUTED to
                    "**Onaylandı:** $recipient kişisine yönelik mesaj WhatsApp'ta açıldı:\n> $messageText\n\n*${result.messageTr}*"
                is PhoneActionResult.AppNotInstalled -> ActionStatus.FAILED to result.messageTr
                is PhoneActionResult.NeedsPermission -> ActionStatus.FAILED to result.messageTr
                is PhoneActionResult.Failed -> ActionStatus.FAILED to result.messageTr
            }
            repository.updateMessageActionStatus(messageId, status, statusText)
        }
    }

    fun cancelPendingAction(messageId: Long) {
        viewModelScope.launch {
            repository.updateMessageActionStatus(
                messageId,
                ActionStatus.CANCELLED,
                "İşlem kullanıcı tarafından iptal edildi."
            )
        }
    }

    fun dismissScreenAnalysisPrompt(messageId: Long) {
        viewModelScope.launch {
            repository.updateMessageActionStatus(
                messageId,
                ActionStatus.EXECUTED,
                "Ekran analizi seçeneği kullanıldı."
            )
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        _isGenerating.value = false
        _isProcessingCommand.value = false
        _streamingText.value = null
    }

    fun regenerateResponse(assistantMessageId: Long) {
        val convId = _activeConversationId.value ?: return
        viewModelScope.launch {
            val allMsgs = repository.getMessagesOnce(convId)
            val idx = allMsgs.indexOfFirst { it.id == assistantMessageId }
            if (idx <= 0) return@launch
            val prevUserMsg = allMsgs.subList(0, idx).lastOrNull { it.role == MessageRole.USER }
                ?: return@launch
            repository.deleteMessagesFromId(convId, assistantMessageId)
            sendMessage(prevUserMsg.content)
        }
    }

    fun toggleListening() {
        val current = voiceManager.state.value
        if (current.isListening || current.isWakeListening) {
            voiceManager.stopListening()
        } else {
            voiceManager.startListening(wakeWordMode = false)
        }
    }

    fun startWakeWordListenerIfEnabled() {
        if (settings.value.wakeWordEnabled && voiceManager.hasRecordAudioPermission() &&
            !voiceManager.state.value.isListening && !voiceManager.state.value.isSpeaking
        ) {
            voiceManager.startListening(wakeWordMode = true)
        }
    }

    fun stopSpeaking() {
        voiceManager.stopSpeaking()
    }

    fun speakMessage(text: String) {
        voiceManager.speak(text)
    }

    fun addManualMemory(content: String, category: MemoryCategory) {
        val trimmed = content.trim()
        if (trimmed.isBlank()) return
        val lower = trimmed.lowercase()
        val sensitiveKeywords = listOf("şifre", "parola", "pin", "kart no", "cvv", "iban", "tc kimlik")
        if (sensitiveKeywords.any { lower.contains(it) }) {
            _uiNotice.value = "Güvenlik nedeniyle şifre, PIN veya finansal bilgiler hafızaya kaydedilmez."
            return
        }
        viewModelScope.launch {
            repository.addMemory(trimmed, category)
            _uiNotice.value = "Bilgi hafızaya eklendi."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            repository.deleteMemory(id)
        }
    }

    fun deleteAllMemories() {
        viewModelScope.launch {
            repository.deleteAllMemories()
            _uiNotice.value = "Tüm hafıza kayıtları temizlendi."
        }
    }

    fun deleteAllConversations() {
        viewModelScope.launch {
            repository.deleteAllConversations()
            _activeConversationId.value = repository.createNewConversation()
            _uiNotice.value = "Tüm sohbet geçmişi silindi."
        }
    }

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        viewModelScope.launch {
            val previous = settings.value
            repository.updateSettings(transform)
            val updated = transform(previous)
            if (updated.selectedModelId != previous.selectedModelId) {
                checkGeminiConnection()
            }
            if (!updated.wakeWordEnabled && voiceManager.state.value.isWakeListening) {
                voiceManager.stopListening()
            } else if (updated.wakeWordEnabled && !previous.wakeWordEnabled &&
                voiceManager.hasRecordAudioPermission()
            ) {
                voiceManager.startListening(wakeWordMode = true)
            }
        }
    }

    fun selectUserGender(gender: UserGender) {
        _showGenderPrompt.value = false
        val maleVoice = voiceManager.findPreferredMaleTurkishVoiceName()
        viewModelScope.launch {
            repository.updateSettings { current ->
                current.copy(
                    userGender = gender,
                    selectedVoiceName = maleVoice.ifBlank { current.selectedVoiceName },
                    speechPitch = 0.82f
                )
            }
            val msg = when (gender) {
                UserGender.MALE -> "Hoş geldiniz. JARVIS erkek sesiyle emrinize hazır."
                UserGender.FEMALE -> "Hoş geldiniz. JARVIS erkek sesiyle emrinize hazır."
                UserGender.UNSET -> "JARVIS hazır."
            }
            _uiNotice.value = "${gender.labelTr} seçildi — JARVIS sesi: Erkek"
            if (settings.value.autoSpeakResponses && !settings.value.isMuted) {
                voiceManager.speak(msg)
            }
        }
    }

    fun reopenGenderPrompt() {
        _showGenderPrompt.value = true
    }

    fun resetApplication() {
        stopGeneration()
        voiceManager.stopSpeaking()
        voiceManager.stopListening()
        viewModelScope.launch {
            repository.resetApplication()
            _activeConversationId.value = repository.createNewConversation()
            _showGenderPrompt.value = true
            _uiNotice.value = "Uygulama fabrika ayarlarına sıfırlandı."
            checkGeminiConnection()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }
}
