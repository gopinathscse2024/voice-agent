package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AuraApplication
import com.example.BuildConfig
import com.example.database.ChatHistoryEntity
import com.example.database.CommandHistoryEntity
import com.example.database.ReminderEntity
import com.example.database.UserEntity
import com.example.repository.AppRepository
import com.example.utils.CommandProcessor
import com.example.utils.OfflineAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.*

class AssistantViewModel(
    application: Application,
    private val repository: AppRepository
) : AndroidViewModel(application) {

    private val TAG = "AssistantViewModel"

    // TTS & STT instances
    private var textToSpeech: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    // UI States
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _speechText = MutableStateFlow("")
    val speechText: StateFlow<String> = _speechText.asStateFlow()

    private val _audioRmsDb = MutableStateFlow(0f)
    val audioRmsDb: StateFlow<Float> = _audioRmsDb.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorState = MutableStateFlow<String?>(null)
    val errorState: StateFlow<String?> = _errorState.asStateFlow()

    private val _userSession = MutableStateFlow<UserEntity?>(null)
    val userSession: StateFlow<UserEntity?> = _userSession.asStateFlow()

    private val _isContinuousListening = MutableStateFlow(false)
    val isContinuousListening: StateFlow<Boolean> = _isContinuousListening.asStateFlow()

    // Config states
    private val _nvidiaApiKey = MutableStateFlow(BuildConfig.NVIDIA_NIM_API_KEY)
    val nvidiaApiKey: StateFlow<String> = _nvidiaApiKey.asStateFlow()

    private val _selectedModel = MutableStateFlow("meta/llama-3.1-8b-instruct")
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    // Flows collected from DB
    private val _chatHistory = MutableStateFlow<List<ChatHistoryEntity>>(emptyList())
    val chatHistory: StateFlow<List<ChatHistoryEntity>> = _chatHistory.asStateFlow()

    private val _reminders = MutableStateFlow<List<ReminderEntity>>(emptyList())
    val reminders: StateFlow<List<ReminderEntity>> = _reminders.asStateFlow()

    private val _commandHistory = MutableStateFlow<List<CommandHistoryEntity>>(emptyList())
    val commandHistory: StateFlow<List<CommandHistoryEntity>> = _commandHistory.asStateFlow()

    init {
        // Collect local Room database updates reactively
        viewModelScope.launch {
            repository.allChatHistory.collectLatest {
                _chatHistory.value = it
            }
        }
        viewModelScope.launch {
            repository.allReminders.collectLatest {
                _reminders.value = it
            }
        }
        viewModelScope.launch {
            repository.allCommandHistory.collectLatest {
                _commandHistory.value = it
            }
        }

        // Initialize TTS
        initTextToSpeech()
    }

    // ------------------ Settings Management ------------------
    fun updateApiKey(newKey: String) {
        _nvidiaApiKey.value = newKey
    }

    fun updateModel(model: String) {
        _selectedModel.value = model
    }

    fun toggleContinuousListening() {
        _isContinuousListening.value = !_isContinuousListening.value
    }

    // ------------------ Local Login & Register Auth ------------------
    fun loginUser(email: String, name: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorState.value = null
            try {
                var user = repository.getUserByEmail(email)
                if (user == null) {
                    // Create user locally on first login (customizable and offline-friendly)
                    repository.insertUser(email, name.ifEmpty { "Aura User" })
                    user = repository.getUserByEmail(email)
                }
                _userSession.value = user
                onComplete(user != null)
            } catch (e: Exception) {
                _errorState.value = "Login error: ${e.message}"
                onComplete(false)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun registerUser(email: String, fullName: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorState.value = null
            try {
                val existing = repository.getUserByEmail(email)
                if (existing != null) {
                    _errorState.value = "User with this email already exists."
                    onComplete(false)
                    return@launch
                }
                repository.insertUser(email, fullName)
                val user = repository.getUserByEmail(email)
                _userSession.value = user
                onComplete(user != null)
            } catch (e: Exception) {
                _errorState.value = "Registration failed: ${e.message}"
                onComplete(false)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun logoutUser() {
        _userSession.value = null
    }

    // ------------------ Text to Speech (TTS) ------------------
    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(getApplication()) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.language = Locale.getDefault()
                Log.d(TAG, "TTS Initialized successfully")
            } else {
                Log.e(TAG, "TTS Initialization failed")
            }
        }
    }

    fun speak(text: String) {
        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aura_tts_id")
    }

    // ------------------ Speech To Text (STT) ------------------
    fun startVoiceListening(context: Context) {
        if (speechRecognizer != null) {
            speechRecognizer?.destroy()
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _speechText.value = "Listening..."
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    // Collect rms audio levels for real-time equalizer visualizer
                    _audioRmsDb.value = rmsdB
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    val errorMsg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again!"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input timeout"
                        else -> "Speech recognition error"
                    }
                    _speechText.value = ""
                    _audioRmsDb.value = 0f
                    _errorState.value = errorMsg
                    Log.e(TAG, "Speech Recognizer error: $errorMsg ($error)")
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _audioRmsDb.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val command = matches[0]
                        _speechText.value = command
                        // Process command
                        sendAssistantMessage(context, command)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        _speechText.value = matches[0]
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }

        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _errorState.value = "Could not start speech listening: ${e.message}"
            Log.e(TAG, "Error starting voice input", e)
        }
    }

    fun stopVoiceListening() {
        speechRecognizer?.stopListening()
        _isListening.value = false
        _audioRmsDb.value = 0f
    }

    // ------------------ Command Execution / Core Flow ------------------
    fun sendAssistantMessage(context: Context, text: String) {
        if (text.trim().isEmpty()) return

        viewModelScope.launch {
            _isLoading.value = true
            _errorState.value = null

            // 1. Save user query in chat history database
            repository.insertChat(sender = "user", message = text)

            // 2. Process query: Check for offline task matches first
            val offlineAction = CommandProcessor.processCommand(text, context)
            if (offlineAction != null) {
                // Yes → Execute Offline Task
                CommandProcessor.executeAction(context, offlineAction, textToSpeech) { responseMessage ->
                    viewModelScope.launch {
                        // Log offline command execution to DB
                        val matchedIntent = offlineAction.javaClass.simpleName
                        repository.insertCommand(
                            commandText = text,
                            matchedIntent = matchedIntent,
                            executedTask = responseMessage,
                            success = !responseMessage.contains("Could not", ignoreCase = true)
                        )

                        // Save AI assistant voice response
                        repository.insertChat(sender = "assistant", message = responseMessage, isVoice = true)
                        _isLoading.value = false

                        // If continuous listening mode is enabled, trigger listening again after speech completes
                        if (_isContinuousListening.value) {
                            startVoiceListening(context)
                        }
                    }
                }
            } else {
                // No → Route to Cloud NVIDIA NIM API
                val apiKey = _nvidiaApiKey.value
                if (apiKey.isEmpty() || apiKey == "MY_NVIDIA_NIM_API_KEY") {
                    val fallbackMessage = "No custom NVIDIA NIM API Key has been configured. Please go to Settings to add your key. In the meantime, I can execute offline commands like 'call Mom', 'open settings', or 'open camera'."
                    repository.insertChat(sender = "assistant", message = fallbackMessage, isVoice = true)
                    speak(fallbackMessage)
                    _isLoading.value = false
                    return@launch
                }

                val result = repository.getAIResponse(
                    apiKey = apiKey,
                    model = _selectedModel.value,
                    userMessage = text,
                    conversationHistory = _chatHistory.value
                )

                if (result.isSuccess) {
                    val reply = result.getOrThrow()
                    // Save response in database
                    repository.insertChat(sender = "assistant", message = reply, isVoice = true)
                    // Synthesize voice
                    speak(reply)
                } else {
                    val errorMsg = result.exceptionOrNull()?.message ?: "NVIDIA NIM Connection Error"
                    _errorState.value = errorMsg
                    
                    val failReply = "I encountered an error connecting to my cloud brain: $errorMsg. However, your offline commands are fully functional!"
                    repository.insertChat(sender = "assistant", message = failReply)
                    speak(failReply)
                }
                _isLoading.value = false
            }
        }
    }

    // ------------------ Reminders Management ------------------
    fun addReminder(title: String, timeInMillis: Long, isAlarm: Boolean) {
        viewModelScope.launch {
            repository.insertReminder(title, timeInMillis, isAlarm)
        }
    }

    fun deleteReminder(id: Int) {
        viewModelScope.launch {
            repository.deleteReminder(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
            repository.clearCommandHistory()
        }
    }

    override fun onCleared() {
        super.onCleared()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        speechRecognizer?.destroy()
    }
}

// Custom ViewModel Factory
class AssistantViewModelFactory(
    private val application: Application,
    private val repository: AppRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AssistantViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AssistantViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
