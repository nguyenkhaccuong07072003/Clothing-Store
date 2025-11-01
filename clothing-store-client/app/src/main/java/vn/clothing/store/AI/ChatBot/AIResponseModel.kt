package vn.clothing.store.AI.ChatBot

import com.google.gson.annotations.SerializedName
import vn.clothing.store.models.Product
data class AIResponseModel(
    @SerializedName("reply")
    val reply: String?,

    @SerializedName("products")
    val products: List<Product>?,

    @SerializedName("suggestions")
    val suggestions: List<String>? = null
)