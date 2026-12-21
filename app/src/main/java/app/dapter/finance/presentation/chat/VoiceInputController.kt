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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.dapter.finance.presentation.localization.AppLanguage

@Stable
class VoiceInputController(
    val isListening: Boolean,
    val toggleListening: () -> Unit,
    val stopListening: () -> Unit,
)

/**
 * Lifecycle-safe offline-first voice input controller backed by Android [SpeechRecognizer]
 * with automatic `RECORD_AUDIO` permission handling and graceful `RecognizerIntent` fallback.
 */
@Composable
fun rememberVoiceInputController(
    language: AppLanguage,
    onPartialResult: (String) -> Unit,
    onFinalResult: (String) -> Unit,
    onError: (String) -> Unit = {},
): VoiceInputController {
    val context = LocalContext.current
    val currentOnPartial by rememberUpdatedState(onPartialResult)
    val currentOnFinal by rememberUpdatedState(onFinalResult)
    val currentOnError by rememberUpdatedState(onError)

    var isListening by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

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
        isListening = false
        try {
            recognizer?.stopListening()
        } catch (_: Throwable) {
        }
    }

    fun startInlineOrFallback() {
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

                            override fun onRmsChanged(rmsdB: Float) = Unit
                            override fun onBufferReceived(buffer: ByteArray?) = Unit

                            override fun onEndOfSpeech() {
                                isListening = false
                            }

                            override fun onError(error: Int) {
                                isListening = false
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
        } catch (t: Throwable) {
            isListening = false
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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startInlineOrFallback()
        } else {
            isListening = false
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
            try {
                recognizer?.cancel()
                recognizer?.destroy()
            } catch (_: Throwable) {
            }
            recognizer = null
        }
    }

    return remember(isListening, localeTag) {
        VoiceInputController(
            isListening = isListening,
            toggleListening = {
                if (isListening) {
                    stopInternal()
                } else {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasPermission) {
                        startInlineOrFallback()
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            stopListening = { stopInternal() },
        )
    }
}
