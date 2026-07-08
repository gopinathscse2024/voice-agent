package com.example.repository

import com.example.api.ApiClient
import com.example.api.ChatRequest
import com.example.api.Message
import com.example.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class AppRepository(private val db: AppDatabase) {

    // DAOs
    private val userDao = db.userDao()
    private val chatHistoryDao = db.chatHistoryDao()
    private val reminderDao = db.reminderDao()
    private val commandHistoryDao = db.commandHistoryDao()

    // ------------------ Chat History ------------------
    val allChatHistory: Flow<List<ChatHistoryEntity>> = chatHistoryDao.getAllChatHistory()

    suspend fun insertChat(sender: String, message: String, isVoice: Boolean = false) {
        withContext(Dispatchers.IO) {
            chatHistoryDao.insertChat(
                ChatHistoryEntity(sender = sender, message = message, isVoiceResponse = isVoice)
            )
        }
    }

    suspend fun clearChatHistory() {
        withContext(Dispatchers.IO) {
            chatHistoryDao.clearHistory()
        }
    }

    // ------------------ Reminders ------------------
    val allReminders: Flow<List<ReminderEntity>> = reminderDao.getAllReminders()
    val activeReminders: Flow<List<ReminderEntity>> = reminderDao.getActiveReminders()

    suspend fun insertReminder(title: String, dateTime: Long, isAlarm: Boolean): Int {
        return withContext(Dispatchers.IO) {
            reminderDao.insertReminder(
                ReminderEntity(title = title, dateTime = dateTime, isAlarm = isAlarm)
            ).toInt()
        }
    }

    suspend fun updateReminder(reminder: ReminderEntity) {
        withContext(Dispatchers.IO) {
            reminderDao.updateReminder(reminder)
        }
    }

    suspend fun deleteReminder(id: Int) {
        withContext(Dispatchers.IO) {
            reminderDao.deleteReminderById(id)
        }
    }

    // ------------------ Command History ------------------
    val allCommandHistory: Flow<List<CommandHistoryEntity>> = commandHistoryDao.getAllCommandHistory()

    suspend fun insertCommand(commandText: String, matchedIntent: String, executedTask: String, success: Boolean) {
        withContext(Dispatchers.IO) {
            commandHistoryDao.insertCommand(
                CommandHistoryEntity(
                    commandText = commandText,
                    matchedIntent = matchedIntent,
                    executedTask = executedTask,
                    success = success
                )
            )
        }
    }

    suspend fun clearCommandHistory() {
        withContext(Dispatchers.IO) {
            commandHistoryDao.clearHistory()
        }
    }

    // ------------------ Users / Authentication ------------------
    suspend fun getUserByEmail(email: String): UserEntity? {
        return withContext(Dispatchers.IO) {
            userDao.getUserByEmail(email)
        }
    }

    suspend fun insertUser(email: String, fullName: String) {
        withContext(Dispatchers.IO) {
            userDao.insertUser(UserEntity(email = email, fullName = fullName))
        }
    }

    // ------------------ NVIDIA NIM API Integration ------------------
    suspend fun getAIResponse(apiKey: String, model: String, userMessage: String, conversationHistory: List<ChatHistoryEntity>): Result<String> {
        return withContext(Dispatchers.IO) {
            var attempt = 1
            val maxAttempts = 3
            var lastException: Throwable? = null

            // Construct conversation history payload
            val messages = mutableListOf<Message>()
            // System prompt to maintain persona
            messages.add(
                Message(
                    role = "system",
                    content = "You are Aura, an offline-capable, private, customizable, and friendly hybrid AI voice assistant for Android. Answer concisely and helpful. The user can talk to you directly."
                )
            )
            
            // Limit message history to last 10 messages to keep request payload light
            val historyLimit = conversationHistory.takeLast(10)
            for (chat in historyLimit) {
                val role = if (chat.sender == "user") "user" else "assistant"
                messages.add(Message(role = role, content = chat.message))
            }
            // Add latest user input
            messages.add(Message(role = "user", content = userMessage))

            val request = ChatRequest(
                model = model.ifEmpty { "meta/llama-3.1-8b-instruct" },
                messages = messages,
                temperature = 0.7,
                max_tokens = 512
            )

            val bearerToken = "Bearer ${apiKey.trim()}"

            while (attempt <= maxAttempts) {
                try {
                    val response = ApiClient.apiService.getChatCompletion(bearerToken, request)
                    val reply = response.choices?.firstOrNull()?.message?.content
                    if (!reply.isNullOrEmpty()) {
                        return@withContext Result.success(reply)
                    } else {
                        return@withContext Result.failure(Exception("NVIDIA NIM API returned empty choices or null message."))
                    }
                } catch (e: Exception) {
                    lastException = e
                    attempt++
                    if (attempt <= maxAttempts) {
                        delay(1000L * attempt) // Linear backoff
                    }
                }
            }
            Result.failure(lastException ?: Exception("Failed to contact NVIDIA NIM API after $maxAttempts attempts."))
        }
    }
}
