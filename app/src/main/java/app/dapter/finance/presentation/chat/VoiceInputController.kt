package app.dapter.finance.presentation.chat

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.dapter.finance.presentation.localization.AppLanguage

@Stable
class VoiceInputController(
    val isListening: Boolean,
    val rmsLevel: Float = 0f,
    val isOfflineLlmAudio: Boolean = false,
    val toggleListening: () -> Unit,
    val stopListening: () -> Unit,
)

/**
 * Lifecycle-safe voice input controller:
 * - When [preferOfflineLlmAudio] is true (Gemma 4 E2B / E4B installed in LOCAL mode), captures
 *   16 kHz mono WAV via [OfflineWavAudioRecorder] with live RMS amplitude and passes the WAV bytes
 *   to [onOfflineWavCaptured] for 100% offline Gemma 4 Audio transcription.
 * - Otherwise uses Android [SpeechRecognizer] with graceful `RecognizerIntent` fallback.
 */
@Composable
fun rememberVoiceInputController(
    language: AppLanguage,
    onPartialResult: (String) -> Unit,
    onFinalResult: (String) -> Unit,
    onError: (String) -> Unit = {},
    preferOfflineLlmAudio: Boolean = false,
    onOfflineWavCaptured: ((ByteArray) -> Unit)? = null,
): VoiceInputController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPartial by rememberUpdatedState(onPartialResult)
    val currentOnFinal by rememberUpdatedState(onFinalResult)
    val currentOnError by rememberUpdatedState(onError)
    val currentPreferOffline by rememberUpdatedState(preferOfflineLlmAudio)
    val currentOnOfflineWav by rememberUpdatedState(onOfflineWavCaptured)

    var isListening by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val wavRecorder = remember { OfflineWavAudioRecorder() }
    var activeOfflineCapture by remember { mutableStateOf(false) }

    val localeTag = when (language) {
        AppLanguage.KAZAKH -> "kk-KZ"
        AppLanguage.RUSSIAN -> "ru-RU"
        AppLanguage.ENGLISH -> "en-US"
    }

    fun buildRecognizerIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    val fallbackActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        isListening = false
        rmsLevel = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                currentOnFinal(spoken)
            }
        }
    }

    fun stopInternal() {
        val wasOffline = activeOfflineCapture
        activeOfflineCapture = false
        isListening = false
        rmsLevel = 0f
        if (wasOffline) {
            val wav = wavRecorder.stopAndBuildWav()
            if (wav.size > 44) {
                currentOnOfflineWav?.invoke(wav)
            }
        } else {
            try {
                recognizer?.stopListening()
            } catch (_: Throwable) {
            }
        }
    }

    fun startSpeechRecognizer() {
        try {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                val sr = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { created ->
                    created.setRecognitionListener(
                        object : RecognitionListener {
                            override fun onReadyForSpeech(params: Bundle?) {
                                isListening = true
                            }

                            override fun onBeginningOfSpeech() {
                                isListening = true
                            }

                            override fun onRmsChanged(rmsdB: Float) {
                                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            }

                            override fun onBufferReceived(buffer: ByteArray?) = Unit

                            override fun onEndOfSpeech() {
                                isListening = false
                                rmsLevel = 0f
                            }

                            override fun onError(error: Int) {
                                isListening = false
                                rmsLevel = 0f
                                if (error != SpeechRecognizer.ERROR_NO_MATCH &&
                                    error != SpeechRecognizer.ERROR_CLIENT &&
                                    error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                                ) {
                                    currentOnError(
                                        when (language) {
                                            AppLanguage.KAZAKH -> "Дауысты тану мүмкін болмады ($error)"
                                            AppLanguage.RUSSIAN -> "Не удалось распознать голос ($error)"
                                            AppLanguage.ENGLISH -> "Voice recognition failed ($error)"
                                        }
                                    )
                                }
                            }

                            override fun onResults(results: Bundle?) {
                                isListening = false
                                rmsLevel = 0f
                                val spoken = results
                                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                    ?.firstOrNull()
                                    ?.trim()
                                if (!spoken.isNullOrEmpty()) {
                                    currentOnFinal(spoken)
                                }
                            }

                            override fun onPartialResults(partialResults: Bundle?) {
                                val partial = partialResults
                                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                    ?.firstOrNull()
                                    ?.trim()
                                if (!partial.isNullOrEmpty()) {
                                    currentOnPartial(partial)
                                }
                            }

                            override fun onEvent(eventType: Int, params: Bundle?) = Unit
                        }
                    )
                    recognizer = created
                }
                isListening = true
                sr.startListening(buildRecognizerIntent())
            } else {
                isListening = true
                fallbackActivityLauncher.launch(buildRecognizerIntent())
            }
        } catch (_: Throwable) {
            isListening = false
            rmsLevel = 0f
            try {
                fallbackActivityLauncher.launch(buildRecognizerIntent())
            } catch (_: Throwable) {
                currentOnError(
                    when (language) {
                        AppLanguage.KAZAKH -> "Дауыспен енгізу бұл құрылғыда қолжетімсіз"
                        AppLanguage.RUSSIAN -> "Голосовой ввод недоступен на этом устройстве"
                        AppLanguage.ENGLISH -> "Voice input is unavailable on this device"
                    }
                )
            }
        }
    }

    fun startCapture() {
        val offlineCallback = currentOnOfflineWav
        if (currentPreferOffline && offlineCallback != null) {
            val started = wavRecorder.start(
                scope = scope,
                onAmplitude = { level -> rmsLevel = level },
                onAutoStopped = { wav ->
                    activeOfflineCapture = false
                    isListening = false
                    rmsLevel = 0f
                    if (wav.size > 44) {
                        offlineCallback(wav)
                    }
                },
                onError = { msg ->
                    activeOfflineCapture = false
                    isListening = false
                    rmsLevel = 0f
                    currentOnError(msg)
                },
            )
            if (started) {
                activeOfflineCapture = true
                isListening = true
                return
            }
        }
        activeOfflineCapture = false
        startSpeechRecognizer()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startCapture()
        } else {
            isListening = false
            rmsLevel = 0f
            currentOnError(
                when (language) {
                    AppLanguage.KAZAKH -> "Дауыспен енгізу үшін микрофон рұқсаты қажет"
                    AppLanguage.RUSSIAN -> "Для голосового ввода нужен доступ к микрофону"
                    AppLanguage.ENGLISH -> "Microphone permission is required for voice input"
                }
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            wavRecorder.release()
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Throwable) {
            }
            recognizer = null
        }
    }

    return remember(isListening, rmsLevel, preferOfflineLlmAudio, localeTag) {
        VoiceInputController(
            isListening = isListening,
            rmsLevel = rmsLevel,
            isOfflineLlmAudio = preferOfflineLlmAudio && onOfflineWavCaptured != null,
            toggleListening = {
                if (isListening) {
                    stopInternal()
                } else {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        startCapture()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            stopListening = { stopInternal() },
        )
    }
}
