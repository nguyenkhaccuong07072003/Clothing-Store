package vn.clothing.store.AI.ChatBot

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.clothing.store.R
import vn.clothing.store.activities.ProductDetailsActivity
import vn.clothing.store.models.ChatMessage
import vn.clothing.store.models.SenderType
import vn.clothing.store.networks.ApiService.Companion.APISERVICE
import vn.clothing.store.networks.IRequestService
import java.util.regex.Pattern
import vn.clothing.store.common.IntentData

class AIChatFragment : Fragment(R.layout.fragment_chat) {

    private lateinit var recyclerView: RecyclerView
    private lateinit var edtMessage: EditText
    private lateinit var btnSend: ImageButton
    private lateinit var btnBack: ImageButton
    private val messages = mutableListOf<ChatMessage>()
    private lateinit var adapter: ChatAdapter
    private lateinit var requestService: IRequestService

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initService()
        initViews(view)
        setupRecyclerView()
        setupClickListeners()
        addInitialMessages()
    }

    private fun initService() {
        requestService = APISERVICE.getService()
    }

    private fun initViews(view: View) {
        recyclerView = view.findViewById(R.id.recyclerViewChat)
        edtMessage = view.findViewById(R.id.edtMessage)
        btnSend = view.findViewById(R.id.btnSend)
        btnBack = view.findViewById(R.id.btnBack)
    }

    private fun setupRecyclerView() {
        adapter = ChatAdapter(messages) { product ->
            if (product.id == "N/A" || product.id.isBlank()) {
                Toast.makeText(requireContext(), "Không tìm thấy ID sản phẩm, không thể xem chi tiết.", Toast.LENGTH_SHORT).show()
                android.util.Log.e("AIChatFragment", "Click failed: Product ID is '${product.id}'")
                return@ChatAdapter
            }

            android.util.Log.d("AIChatFragment", "Product clicked. ID: ${product.id}, Name: ${product.name}")
            //Toast.makeText(requireContext(), "Đang mở chi tiết sản phẩm...", Toast.LENGTH_SHORT).show()

            val intent = Intent(requireActivity(), ProductDetailsActivity::class.java)

            val bundle = Bundle().apply {
                putString(IntentData.KEY_PRODUCT, product.id)
            }
            intent.putExtras(bundle)

            startActivity(intent)
        }

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
    }

    private fun setupClickListeners() {
        btnSend.setOnClickListener {
            val text = edtMessage.text.toString().trim()
            if (text.isNotEmpty()) {
                sendMessageToAI(text)
                edtMessage.text.clear()
            }
        }

        btnBack.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun sendMessageToAI(userMessage: String) {
        val userChatMessage = ChatMessage(
            id = com.android.identity.util.UUID.randomUUID().toString(),
            text = userMessage,
            senderType = SenderType.USER,
            avatarResId = R.drawable.avatar_nam
        )
        addMessage(userChatMessage)

        val typingMessage = ChatMessage(
            id = com.android.identity.util.UUID.randomUUID().toString(),
            text = "AI đang suy nghĩ...",
            senderType = SenderType.BOT,
            avatarResId = R.drawable.playstore_icon
        )
        addMessage(typingMessage)

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    val request = AIRequestModel(prompt = userMessage)
                    requestService.sendMessage(request)
                }

                val thinkingMessagePosition = messages.indexOfFirst { it.text == "AI đang suy nghĩ..." }
                if (thinkingMessagePosition != -1) {
                    messages.removeAt(thinkingMessagePosition)
                    adapter.notifyItemRemoved(thinkingMessagePosition)
                }

                if (response.success) {
                    val responseData = response.data
                    val replyText = responseData?.reply
                    val products = responseData?.products

                    if (!replyText.isNullOrEmpty()) {
                        // --- LOGIC MỚI, DUY NHẤT TẠI ĐÂY ---
                        // Lấy productId từ nguồn đáng tin cậy nhất (structured data)
                        val productIdFromApi = products?.firstOrNull()?.id
                        // Luôn gọi hàm parse, vì nó là nguồn hiển thị chính
                        parseAndDisplayAIReply(replyText, productIdFromApi)
                    } else {
                        throw Exception("Phản hồi từ AI không chứa 'reply'.")
                    }
                } else {
                    val errorFromServer = response.error ?: "Lỗi không xác định từ server."
                    throw Exception(errorFromServer as String)
                }
            } catch (e: Exception) {
                handleError(e)
            }
        }
    }


    private fun parseAndDisplayAIReply(aiReplyText: String, productIdFromApi: String? = null) {
        android.util.Log.d("AIChatFragment", "Raw Reply: $aiReplyText")
        val introText = aiReplyText.lines().firstOrNull { it.trim().isNotEmpty() && !it.startsWith("http") && !it.startsWith("[") && !it.startsWith("!") } ?: "Shop có mẫu này cho bạn:"

        val imageUrl = extractImageUrl(aiReplyText)
        var name = extractProductName(aiReplyText)

        // Làm sạch tên sản phẩm nếu nó chứa link markdown
        if (name.startsWith("[")) {
            name = name.substringAfter("[").substringBefore("]")
        }

        val productId = productIdFromApi ?: extractInfo(aiReplyText, listOf("ID sản phẩm", "Product ID", "Mã sản phẩm"))

        android.util.Log.d("AIChatFragment", "--- PARSING ATTEMPT ---")
        android.util.Log.d("AIChatFragment", "Parsed ID: '$productId'")
        android.util.Log.d("AIChatFragment", "Parsed Name: '$name'")
        android.util.Log.d("AIChatFragment", "Parsed Image URL: '$imageUrl'")

        if (name.isNotEmpty() && imageUrl.isNotEmpty()) {
            android.util.Log.i("AIChatFragment", "SUCCESS (UI Mode): Valid product found. Creating product message.")
            val productList = mutableListOf<ProductModel>()
            val color = extractInfo(aiReplyText, listOf("Màu sắc có sẵn", "Màu sắc"))
            val size = extractInfo(aiReplyText, listOf("Size có sẵn", "Size"))
            val price = extractInfo(aiReplyText, listOf("Giá", "Giá tiền"))
            val details = "Màu: $color\nSize: $size\nGiá: $price"

            productList.add(ProductModel(productId, name, imageUrl, color, size, price, details))

            val botChatMessage = ChatMessage(
                id = com.android.identity.util.UUID.randomUUID().toString(),
                text = introText.ifEmpty { "Shop có mẫu này cho bạn:" },
                senderType = SenderType.BOT,
                avatarResId = R.drawable.playstore_icon,
                products = productList
            )

            addMessage(botChatMessage)

        } else {
            android.util.Log.w("AIChatFragment", "PARSING FAILED: Missing essential info. Displaying as plain text.")
            val botChatMessage = ChatMessage(
                id = com.android.identity.util.UUID.randomUUID().toString(),
                text = aiReplyText,
                senderType = SenderType.BOT,
                avatarResId = R.drawable.playstore_icon
            )
            addMessage(botChatMessage)
        }
    }

    private fun extractImageUrl(text: String): String {
        // Regex này tìm cả link markdown và link trần+
        val pattern = Pattern.compile("!\\[.*?]\\((.*?)\\)|`(https?://[^`]+)`|\\b(https?://\\S+)")
        val matcher = pattern.matcher(text)
        return if (matcher.find()) {
            matcher.group(1) // Markdown link
                ?: matcher.group(2) // Backtick link
                ?: matcher.group(3) // Plain link
                ?: ""
        } else ""
    }

    private fun extractProductName(text: String): String {
        // Ưu tiên 1: Tìm theo mẫu "**[Tên]**" (in đậm)
        val pattern = Pattern.compile("\\*\\*(.*?)\\*\\*")
        val matcher = pattern.matcher(text)
        if (matcher.find()) {
            val result = matcher.group(1)?.trim()
            if (!result.isNullOrEmpty()) return result
        }

        // Ưu tiên 2: Tìm dòng text đầu tiên sau lời chào
        val lines = text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size > 1) {
            val potentialName = lines[1]
            if (!potentialName.startsWith("Hình ảnh:") &&
                !potentialName.startsWith("Giá:") &&
                !potentialName.startsWith("ID sản phẩm:") &&
                !potentialName.startsWith("Bạn có thể click") &&
                !potentialName.startsWith("![") // Bỏ qua dòng markdown ảnh
            ) {
                return potentialName
            }
        }
        return ""
    }

    private fun handleError(e: Exception) {
        val thinkingMessagePos = messages.indexOfFirst { it.text == "AI đang suy nghĩ..." }
        if (thinkingMessagePos != -1) {
            messages.removeAt(thinkingMessagePos)
            adapter.notifyItemRemoved(thinkingMessagePos)
        }
        val errorMessage = ChatMessage(
            id = com.android.identity.util.UUID.randomUUID().toString(),
            text = "Xin lỗi, đã có lỗi xảy ra. Vui lòng thử lại.",
            senderType = SenderType.BOT,
            avatarResId = R.drawable.playstore_icon
        )
        addMessage(errorMessage)
        Toast.makeText(requireContext(), "Lỗi: ${e.message}", Toast.LENGTH_LONG).show()
        android.util.Log.e("AIChatFragment", "API Error: ", e)
    }

    private fun addMessage(chatMessage: ChatMessage) {
        messages.add(chatMessage)
        adapter.notifyItemInserted(messages.size - 1)
        recyclerView.scrollToPosition(messages.size - 1)
    }

    private fun addInitialMessages() {
        if (messages.isEmpty()) {
            addMessage(
                ChatMessage(
                    id = com.android.identity.util.UUID.randomUUID().toString(),
                    text = "Xin chào! Tôi có thể giúp gì cho bạn?",
                    senderType = SenderType.BOT,
                    avatarResId = R.drawable.playstore_icon
                )
            )
        }
    }

    private fun extractInfo(text: String, keys: List<String>): String {
        for (key in keys) {
            // Regex này tìm key, theo sau là nội dung (có thể trên nhiều dòng)
            // Pattern.DOTALL cho phép `.` khớp cả ký tự xuống dòng
            val pattern = Pattern.compile("$key:?\\s*(.*?)(?=\\n\\*|\\n$|$)", Pattern.DOTALL)
            val matcher = pattern.matcher(text)

            if (matcher.find()) {
                // Lấy kết quả group 1, là nội dung sau key
                var result = matcher.group(1)
                    ?.trim()

                if (result != null) {
                    // Thay thế các ký tự xuống dòng và dấu * bằng dấu cách cho đẹp
                    result = result.replace(Regex("[\\n*]"), " ")
                        // Xóa các ký tự không mong muốn ở đầu
                        .replaceFirst(Regex("^[:\\s-]*"), "")
                        // Gộp nhiều khoảng trắng thành một
                        .replace(Regex("\\s+"), " ")
                        .trim()
                }

                if (!result.isNullOrEmpty()) {
                    // Nếu kết quả là một chuỗi dài (như giá), ta sẽ lấy nó
                    // Nếu chỉ là một chuỗi ngắn (như màu/size), ta sẽ lấy phần đầu tiên
                    // Ví dụ: "Size M: 32.000đ Size S: 3.464.363đ" -> "Size M: 32.000đ"
                    // Ví dụ: "Đỏ" -> "Đỏ"
                    val finalResult = result.split("\n").first().trim()
                    // Với trường hợp giá, chúng ta muốn cả chuỗi
                    if (key.contains("Giá")) {
                        return result
                    }
                    return finalResult
                }
            }
        }
        return "N/A"
    }
}

