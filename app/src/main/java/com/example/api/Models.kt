package com.example.api

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class Message(
    val role: String, // "user", "assistant", or "system"
    val content: String
)

@JsonClass(generateAdapter = true)
data class ChatRequest(
    val model: String = "meta/llama3-8b-instruct",
    val messages: List<Message>,
    val temperature: Double = 0.7,
    val max_tokens: Int = 1024
)

@JsonClass(generateAdapter = true)
data class ChatResponse(
    val choices: List<Choice>?
)

@JsonClass(generateAdapter = true)
data class Choice(
    val message: Message?
)
