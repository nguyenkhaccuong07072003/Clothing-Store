package vn.clothing.store.models

import vn.clothing.store.AI.ChatBot.AIResponseModel
import vn.clothing.store.AI.ChatBot.ProductModel

data class ChatMessage(
    val id: String,
    val text: String,
    val senderType: SenderType,
    val timestamp: Long = System.currentTimeMillis(),
    val avatarResId: Int? = null,
    val avatarUrl: String? = null,
    val isThinking: Boolean = false,
    val products: List<ProductModel>? = null
)

enum class SenderType {
    USER,
    BOT
}