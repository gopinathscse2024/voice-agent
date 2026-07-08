package com.example.utils

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import java.util.*
import java.util.regex.Pattern

sealed class OfflineAction {
    data class Call(val contact: String) : OfflineAction()
    data class Sms(val contact: String, val message: String) : OfflineAction()
    data class OpenApp(val appLabel: String, val intent: Intent?) : OfflineAction()
    data class Search(val query: String, val isYouTube: Boolean) : OfflineAction()
    data class Alarm(val hour: Int, val minute: Int, val title: String) : OfflineAction()
    data class Reminder(val title: String, val timeInMillis: Long) : OfflineAction()
    data class TextResponse(val response: String) : OfflineAction()
}

object CommandProcessor {
    private const val TAG = "CommandProcessor"

    fun processCommand(text: String, context: Context): OfflineAction? {
        val input = text.lowercase(Locale.getDefault()).trim()

        // 1. CALL CONTACT: "call [Name]"
        if (input.startsWith("call ")) {
            val contact = text.substring(5).trim()
            return OfflineAction.Call(contact)
        }

        // 2. SEND SMS: "send sms to [Name] saying [Message]" or "text [Name] [Message]"
        if (input.startsWith("send sms to ") || input.startsWith("text ")) {
            val target = if (input.startsWith("send sms to ")) {
                text.substring(12).trim()
            } else {
                text.substring(5).trim()
            }
            
            var contact = target
            var message = "Hello"
            if (target.contains(" saying ", ignoreCase = true)) {
                val parts = target.split(Pattern.compile(" saying ", Pattern.CASE_INSENSITIVE), 2)
                contact = parts[0].trim()
                message = parts[1].trim()
            } else if (target.contains(" message ", ignoreCase = true)) {
                val parts = target.split(Pattern.compile(" message ", Pattern.CASE_INSENSITIVE), 2)
                contact = parts[0].trim()
                message = parts[1].trim()
            }
            return OfflineAction.Sms(contact, message)
        }

        // 3. SET ALARM: "set alarm at [time]" or "alarm at [time]" or "set alarm for [time]"
        if (input.contains("alarm")) {
            val timeMatch = parseTime(input)
            if (timeMatch != null) {
                return OfflineAction.Alarm(timeMatch.first, timeMatch.second, "Aura Offline Alarm")
            }
        }

        // 4. SET REMINDER: "remind me to [title] in [X] minutes" or "set reminder [title] at [time]"
        if (input.contains("remind") || input.contains("reminder")) {
            val delayMinutes = parseMinutesDelay(input)
            val title = parseReminderTitle(text)
            if (delayMinutes > 0) {
                val triggerTime = System.currentTimeMillis() + (delayMinutes * 60 * 1000L)
                return OfflineAction.Reminder(title, triggerTime)
            } else {
                // Default fallback: 5 minutes from now
                val triggerTime = System.currentTimeMillis() + (5 * 60 * 1000L)
                return OfflineAction.Reminder(title.ifEmpty { "Aura Reminder" }, triggerTime)
            }
        }

        // 5. SEARCH GOOGLE / YOUTUBE: "search google for [X]", "search youtube for [X]", "google [X]", "youtube [X]"
        if (input.startsWith("search google for ")) {
            return OfflineAction.Search(text.substring(18).trim(), isYouTube = false)
        }
        if (input.startsWith("google ")) {
            return OfflineAction.Search(text.substring(7).trim(), isYouTube = false)
        }
        if (input.startsWith("search youtube for ")) {
            return OfflineAction.Search(text.substring(19).trim(), isYouTube = true)
        }
        if (input.startsWith("youtube ")) {
            return OfflineAction.Search(text.substring(8).trim(), isYouTube = true)
        }

        // 6. OPEN APPLICATIONS: "open camera", "open chrome", "open youtube", "open settings", "open whatsapp"
        if (input.startsWith("open ")) {
            val appName = input.substring(5).trim()
            val intent = when (appName) {
                "camera" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                "chrome", "google chrome" -> {
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                        setPackage("com.android.chrome")
                    }
                }
                "youtube" -> {
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).apply {
                        setPackage("com.google.android.youtube")
                    }
                }
                "settings" -> Intent(android.provider.Settings.ACTION_SETTINGS)
                "whatsapp" -> {
                    context.packageManager.getLaunchIntentForPackage("com.whatsapp") ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://web.whatsapp.com"))
                }
                else -> {
                    // Search for any installed application matching the name
                    getLaunchIntentForAppName(context, appName)
                }
            }
            return OfflineAction.OpenApp(appName.capitalize(Locale.ROOT), intent)
        }

        // 7. OFFLINE QUESTION FALLBACK (e.g. "what is your name", "who are you", "help")
        if (input.contains("your name") || input.contains("who are you")) {
            return OfflineAction.TextResponse("I am Aura, your personal AI hybrid voice assistant.")
        }
        if (input.contains("help") || input.contains("what can you do")) {
            return OfflineAction.TextResponse("I can call contacts, send text messages, set alarms, remind you of tasks, open applications, search Google or YouTube, and answer questions!")
        }

        // Not an offline command
        return null
    }

    private fun getLaunchIntentForAppName(context: Context, name: String): Intent? {
        val pm = context.packageManager
        val apps = pm.getInstalledApplications(0)
        for (app in apps) {
            val label = pm.getApplicationLabel(app).toString().lowercase()
            if (label == name || label.contains(name)) {
                return pm.getLaunchIntentForPackage(app.packageName)
            }
        }
        return null
    }

    private fun parseTime(input: String): Pair<Int, Int>? {
        // Look for digit pairs like "7:30", "12:00", etc.
        val colonPattern = Pattern.compile("(\\d{1,2}):(\\d{2})")
        val colonMatcher = colonPattern.matcher(input)
        
        var hour = -1
        var minute = 0
        var found = false

        if (colonMatcher.find()) {
            hour = colonMatcher.group(1)?.toIntOrNull() ?: -1
            minute = colonMatcher.group(2)?.toIntOrNull() ?: 0
            found = true
        } else {
            // Check for single numbers like "at 7", "at 11"
            val singlePattern = Pattern.compile("at (\\d{1,2})")
            val singleMatcher = singlePattern.matcher(input)
            if (singleMatcher.find()) {
                hour = singleMatcher.group(1)?.toIntOrNull() ?: -1
                minute = 0
                found = true
            }
        }

        if (found && hour in 0..23) {
            // Check am/pm
            if (input.contains("pm") && hour < 12) {
                hour += 12
            } else if (input.contains("am") && hour == 12) {
                hour = 0
            }
            return Pair(hour, minute)
        }

        return null
    }

    private fun parseMinutesDelay(input: String): Int {
        val pattern = Pattern.compile("in (\\d+) minute")
        val matcher = pattern.matcher(input)
        if (matcher.find()) {
            return matcher.group(1)?.toIntOrNull() ?: 0
        }
        val hourPattern = Pattern.compile("in (\\d+) hour")
        val hourMatcher = hourPattern.matcher(input)
        if (hourMatcher.find()) {
            val hours = hourMatcher.group(1)?.toIntOrNull() ?: 0
            return hours * 60
        }
        return 0
    }

    private fun parseReminderTitle(originalText: String): String {
        val lower = originalText.lowercase(Locale.getDefault())
        val index = when {
            lower.contains("remind me to ") -> lower.indexOf("remind me to ") + 13
            lower.contains("remind ") -> lower.indexOf("remind ") + 7
            lower.contains("reminder ") -> lower.indexOf("reminder ") + 9
            else -> return originalText
        }
        
        var result = originalText.substring(index).trim()
        
        // Strip off endings like "in 5 minutes", "at 7"
        val endingIndex = result.lowercase(Locale.getDefault()).indexOf(" in ")
        if (endingIndex != -1) {
            result = result.substring(0, endingIndex).trim()
        }
        return result.capitalize(Locale.ROOT)
    }

    // Execute the resolved Action
    fun executeAction(context: Context, action: OfflineAction, tts: TextToSpeech?, callback: (String) -> Unit) {
        when (action) {
            is OfflineAction.Call -> {
                val intent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                // Try to search contact list and attach contact data if found
                try {
                    val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(action.contact))
                    val cursor = context.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)
                    cursor?.use {
                        if (it.moveToFirst()) {
                            val id = it.getString(it.getColumnIndexOrThrow(ContactsContract.Contacts._ID))
                            val detailsUri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, id)
                            intent.data = detailsUri
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to resolve contact", e)
                }

                try {
                    context.startActivity(intent)
                    val speakText = "Opening dialer for contact ${action.contact}"
                    speak(tts, speakText)
                    callback(speakText)
                } catch (e: Exception) {
                    val error = "Could not open dialer."
                    speak(tts, error)
                    callback(error)
                }
            }

            is OfflineAction.Sms -> {
                val uri = Uri.parse("smsto:")
                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                    putExtra("sms_body", action.message)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                try {
                    // Try to resolve contact number if permission allowed, otherwise standard dial/composer
                    context.startActivity(intent)
                    val speakText = "Composing SMS to ${action.contact} with your message"
                    speak(tts, speakText)
                    callback(speakText)
                } catch (e: Exception) {
                    val error = "Could not send SMS."
                    speak(tts, error)
                    callback(error)
                }
            }

            is OfflineAction.OpenApp -> {
                val intent = action.intent
                if (intent != null) {
                    try {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        val speakText = "Opening ${action.appLabel}"
                        speak(tts, speakText)
                        callback(speakText)
                    } catch (e: Exception) {
                        val error = "Could not open ${action.appLabel} application."
                        speak(tts, error)
                        callback(error)
                    }
                } else {
                    val error = "Application ${action.appLabel} is not installed or available."
                    speak(tts, error)
                    callback(error)
                }
            }

            is OfflineAction.Search -> {
                val intent = if (action.isYouTube) {
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(action.query)}"))
                } else {
                    Intent(Intent.ACTION_WEB_SEARCH).apply {
                        putExtra(SearchManager.QUERY, action.query)
                    }
                }
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    val speakText = "Searching for ${action.query} on " + (if (action.isYouTube) "YouTube" else "Google")
                    speak(tts, speakText)
                    callback(speakText)
                } catch (e: Exception) {
                    val error = "Could not perform search query."
                    speak(tts, error)
                    callback(error)
                }
            }

            is OfflineAction.Alarm -> {
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, action.title)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                try {
                    context.startActivity(intent)
                    val formattedTime = String.format("%02d:%02d", action.hour, action.minute)
                    val speakText = "Alarm scheduled successfully for $formattedTime"
                    speak(tts, speakText)
                    callback(speakText)
                } catch (e: Exception) {
                    // Fallback using direct schedule if alarm clock intent is not handled
                    val calendar = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, action.hour)
                        set(Calendar.MINUTE, action.minute)
                        set(Calendar.SECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) {
                            add(Calendar.DAY_OF_YEAR, 1) // Tomorrow
                        }
                    }
                    val notificationId = (calendar.timeInMillis % 100000).toInt()
                    AlarmHelper.scheduleAlarm(context, notificationId, action.title, calendar.timeInMillis, true)
                    
                    val formattedTime = String.format("%02d:%02d", action.hour, action.minute)
                    val speakText = "Scheduled offline system alarm for $formattedTime"
                    speak(tts, speakText)
                    callback(speakText)
                }
            }

            is OfflineAction.Reminder -> {
                val notificationId = (action.timeInMillis % 100000).toInt()
                AlarmHelper.scheduleAlarm(context, notificationId, action.title, action.timeInMillis, false)
                val speakText = "Reminder set for: ${action.title}"
                speak(tts, speakText)
                callback(speakText)
            }

            is OfflineAction.TextResponse -> {
                speak(tts, action.response)
                callback(action.response)
            }
        }
    }

    private fun speak(tts: TextToSpeech?, text: String) {
        if (tts != null) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aura_offline_exec")
        }
    }
}
