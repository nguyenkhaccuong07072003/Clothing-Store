package vn.clothing.store.AI.ChatBot

import com.google.gson.annotations.SerializedName

data class AIRequestModel(
    @SerializedName("prompt")
    val prompt: String
)