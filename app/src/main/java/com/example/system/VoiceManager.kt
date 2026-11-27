package com.example.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceOption(
    val name: String,
    val labelTr: String
)

data class VoiceRuntimeState(
    val isListening: Boolean = false,
    val isWakeListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val rmsAmplitude: Float = 0f,
    val ttsReady: Boolean = false,
    val speechRecognitionAvailable: Boolean = false,
    val availableTurkishVoices: List<VoiceOption> = emptyList(),
    val lastVoiceError: String? = null
)

class VoiceManager(
    private val context: Context,
    private val onFinalSpeechResult: (String) -> Unit,
    private val onWakeWordDetected: () -> Unit,
    private val onSpeechFinishedForContinuousMode: () -> Unit
) {
    companion object {
        private const val TAG = "VoiceManager"
    }

    private val _state = MutableStateFlow(
        VoiceRuntimeState(
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceRuntimeState> = _state.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var currentWakeMode = false

    private var currentSpeechRate = 1.02f
    private var currentSpeechPitch = 0.96f
    private var currentSpeechVolume = 1.0f
    private var currentMuted = false
    private var selectedVoiceName = ""

    init {
        initTextToSpeech()
    }

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun initTextToSpeech() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val trLocale = Locale.forLanguageTag("tr-TR")
                val langResult = tts?.setLanguage(trLocale) ?: TextToSpeech.LANG_MISSING_DATA
                val isSupported = langResult != TextToSpeech.LANG_MISSING_DATA &&
                    langResult != TextToSpeech.LANG_NOT_SUPPORTED

                val voices = tts?.voices
                    ?.filter { it.locale.language.equals("tr", ignoreCase = true) }
                    ?.sortedBy { it.name }
                    ?.mapIndexed { idx, voice ->
                        val networkTag = if (voice.isNetworkConnectionRequired) "Çevrimiçi" else "Yerel"
                        VoiceOption(
                            name = voice.name,
                            labelTr = "Türkçe Ses ${idx + 1} ($networkTag)"
                        )
                    }
                    ?: emptyList()

                if (selectedVoiceName.isNotBlank()) {
                    applyVoiceByName(selectedVoiceName)
                }

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                        onSpeechFinishedForContinuousMode()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _state.value = _state.value.copy(isSpeaking = false)
                    }
                })

                _state.value = _state.value.copy(
                    ttsReady = isSupported,
                    availableTurkishVoices = voices
                )
            } else {
                Log.e(TAG, "TextToSpeech initialization failed with status $status")
                _state.value = _state.value.copy(
                    ttsReady = false,
                    lastVoiceError = "Türkçe ses sentezleyici başlatılamadı."
                )
            }
        }
    }

    fun updateSpeechSettings(
        voiceName: String,
        rate: Float,
        pitch: Float,
        volume: Float,
        muted: Boolean
    ) {
        currentSpeechRate = rate.coerceIn(0.5f, 2.0f)
        currentSpeechPitch = pitch.coerceIn(0.6f, 1.5f)
        currentSpeechVolume = volume.coerceIn(0.0f, 1.0f)
        currentMuted = muted
        selectedVoiceName = voiceName
        tts?.setSpeechRate(currentSpeechRate)
        tts?.setPitch(currentSpeechPitch)
        if (voiceName.isNotBlank()) {
            applyVoiceByName(voiceName)
        }
        if (muted) {
            stopSpeaking()
        }
    }

    private fun applyVoiceByName(voiceName: String) {
        val target = tts?.voices?.firstOrNull { it.name == voiceName }
        if (target != null) {
            tts?.voice = target
        }
    }

    fun findPreferredMaleTurkishVoiceName(): String {
        val trVoices = tts?.voices
            ?.filter { it.locale.language.equals("tr", ignoreCase = true) }
            .orEmpty()
        if (trVoices.isEmpty()) return ""

        val maleHints = listOf("tmc", "mfm", "male", "erkek", "tr-tr-x-t", "tr-tr-x-m")
        val matched = trVoices.firstOrNull { voice ->
            val lower = voice.name.lowercase()
            maleHints.any { hint -> lower.contains(hint) }
        }
        return matched?.name ?: trVoices.first().name
    }

    fun speak(rawText: String) {
        if (currentMuted || !_state.value.ttsReady) return
        val cleanText = cleanMarkdownForSpeech(rawText)
        if (cleanText.isBlank()) return

        stopListening()
        tts?.setSpeechRate(currentSpeechRate)
        tts?.setPitch(currentSpeechPitch)

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentSpeechVolume)
        }
        val utteranceId = UUID.randomUUID().toString()
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun stopSpeaking() {
        tts?.stop()
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun startListening(wakeWordMode: Boolean = false) {
        if (!hasRecordAudioPermission()) {
            _state.value = _state.value.copy(
                lastVoiceError = "Sesli komut için mikrofon izni verilmedi."
            )
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                speechRecognitionAvailable = false,
                lastVoiceError = "Bu cihazda konuşma tanıma servisi kullanılamıyor."
            )
            return
        }

        stopSpeaking()
        currentWakeMode = wakeWordMode

        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(createListener())
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }

            _state.value = _state.value.copy(
                isListening = !wakeWordMode,
                isWakeListening = wakeWordMode,
                partialTranscript = "",
                rmsAmplitude = 0.08f,
                lastVoiceError = null
            )
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            _state.value = _state.value.copy(
                isListening = false,
                isWakeListening = false,
                rmsAmplitude = 0f,
                lastVoiceError = "Mikrofon dinlemesi başlatılamadı."
            )
        }
    }

    fun stopListening() {
        currentWakeMode = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(
            isListening = false,
            isWakeListening = false,
            rmsAmplitude = 0f,
            partialTranscript = ""
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(lastVoiceError = null)
    }

    fun release() {
        stopListening()
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = _state.value.copy(lastVoiceError = null)
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1.0f)
            _state.value = _state.value.copy(rmsAmplitude = normalized)
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(rmsAmplitude = 0.05f)
        }

        override fun onError(error: Int) {
            val errorMsg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı sırasında hata oluştu."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni eksik."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Konuşma tanıma için ağ bağlantısı gerekiyor."
                SpeechRecognizer.ERROR_NO_MATCH ->
                    if (currentWakeMode) null else "Ses algılanamadı, tekrar deneyebilirsiniz."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    if (currentWakeMode) null else "Konuşma süresi doldu."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Konuşma servisi şu anda meşgul."
                else -> "Mikrofon hatası oluştu (Kod: $error)."
            }
            val wasWake = currentWakeMode
            _state.value = _state.value.copy(
                isListening = false,
                isWakeListening = false,
                rmsAmplitude = 0f,
                lastVoiceError = errorMsg
            )
            if (wasWake && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                startListening(wakeWordMode = true)
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val text = matches.firstOrNull()?.trim().orEmpty()
            val wasWake = currentWakeMode

            _state.value = _state.value.copy(
                isListening = false,
                isWakeListening = false,
                rmsAmplitude = 0f,
                partialTranscript = ""
            )

            if (wasWake) {
                if (containsWakeWord(text)) {
                    val stripped = stripWakeWord(text)
                    onWakeWordDetected()
                    if (stripped.length > 2) {
                        onFinalSpeechResult(stripped)
                    } else {
                        startListening(wakeWordMode = false)
                    }
                } else {
                    startListening(wakeWordMode = true)
                }
            } else if (text.isNotBlank()) {
                onFinalSpeechResult(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotBlank()) {
                _state.value = _state.value.copy(partialTranscript = partial)
                if (currentWakeMode && containsWakeWord(partial)) {
                    onWakeWordDetected()
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun containsWakeWord(text: String): Boolean {
        val lower = text.lowercase(Locale.forLanguageTag("tr-TR"))
        return lower.contains("jarvis") || lower.contains("carvis") || lower.contains("cervis")
    }

    private fun stripWakeWord(text: String): String {
        return text.replace(Regex("(?i)(jarvis|carvis|cervis)[,\\s:]*"), "").trim()
    }

    private fun cleanMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " Kod bloğu ekranda gösteriliyor. ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("[*_#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
