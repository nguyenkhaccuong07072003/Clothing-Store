package vn.clothing.store.AI.ChatBot

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import vn.clothing.store.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import vn.clothing.store.models.ChatMessage
import vn.clothing.store.models.SenderType

class ChatAdapter(
    private val messages: List<ChatMessage>,
    private val onProductClicked: (ProductModel) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val VIEW_TYPE_TEXT_MESSAGE = 1
    private val VIEW_TYPE_PRODUCT_MESSAGE = 2

    // --- ViewHolder cho tin nhắn văn bản (Không thay đổi) ---
    class TextViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val messageRoot: LinearLayout = itemView.findViewById(R.id.message_root)
        private val imgAvatar: ImageView = itemView.findViewById(R.id.imgAvatar)
        private val messageBubble: LinearLayout = itemView.findViewById(R.id.message_bubble)
        private val txtMessage: TextView = itemView.findViewById(R.id.txtMessage)
        private val txtTimestamp: TextView = itemView.findViewById(R.id.txtTimestamp)

        fun bind(message: ChatMessage) {
            txtMessage.text = message.text
            val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
            txtTimestamp.text = sdf.format(Date(message.timestamp))

            val avatar = message.avatarUrl ?: message.avatarResId ?: R.mipmap.ic_launcher_round
            Glide.with(itemView.context)
                .load(avatar)
                .circleCrop()
                .into(imgAvatar)

            val context = itemView.context
            if (message.senderType == SenderType.USER) {
                messageRoot.layoutDirection = View.LAYOUT_DIRECTION_RTL
                messageBubble.background = ContextCompat.getDrawable(context, R.drawable.message_bubble_user_background)
            } else {
                messageRoot.layoutDirection = View.LAYOUT_DIRECTION_LTR
                messageBubble.background = ContextCompat.getDrawable(context, R.drawable.message_bubble_bot_background)
            }
        }
    }

    // --- ViewHolder cho tin nhắn có sản phẩm (SỬA LẠI HÀM BIND) ---
    class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imgAvatar: ImageView = itemView.findViewById(R.id.imgAvatar)
        private val txtMessage: TextView = itemView.findViewById(R.id.txtMessage)
        private val txtTimestamp: TextView = itemView.findViewById(R.id.txtTimestamp)
        private val rvProducts: RecyclerView = itemView.findViewById(R.id.rvProductSuggestions)

        // SỬA LỖI: Thêm onProductClicked vào tham số của hàm bind
        fun bind(message: ChatMessage, onProductClicked: (ProductModel) -> Unit) {
            txtMessage.text = message.text
            val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
            txtTimestamp.text = sdf.format(Date(message.timestamp))

            val avatar = message.avatarResId ?: R.mipmap.ic_launcher_round
            Glide.with(itemView.context)
                .load(avatar)
                .circleCrop()
                .into(imgAvatar)

            message.products?.let { products ->
                rvProducts.visibility = View.VISIBLE
                rvProducts.layoutManager = LinearLayoutManager(itemView.context, LinearLayoutManager.HORIZONTAL, false)
                // SỬA LỖI: Truyền cả products và onProductClicked vào ProductSuggestionAdapter
                rvProducts.adapter = ProductSuggestionAdapter(products, onProductClicked)
            } ?: run {
                rvProducts.visibility = View.GONE
            }
        }
    }

    override fun getItemViewType(position: Int): Int {
        val message = messages[position]
        return if (!message.products.isNullOrEmpty()) {
            VIEW_TYPE_PRODUCT_MESSAGE
        } else {
            VIEW_TYPE_TEXT_MESSAGE
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        // Sử dụng layout item_message_with_products cho loại có sản phẩm
        // và item_message cho loại chỉ có text
        return if (viewType == VIEW_TYPE_PRODUCT_MESSAGE) {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_message, parent, false)
            ProductViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_message, parent, false)
            TextViewHolder(view)
        }
    }

    // SỬA LỖI: Cấu trúc lại toàn bộ hàm onBindViewHolder
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val message = messages[position]
        when (holder.itemViewType) {
            VIEW_TYPE_PRODUCT_MESSAGE -> {
                // Ép kiểu an toàn về ProductViewHolder
                val productViewHolder = holder as ProductViewHolder
                // Gọi hàm bind và truyền cả message và onProductClicked vào
                productViewHolder.bind(message, onProductClicked)
            }
            VIEW_TYPE_TEXT_MESSAGE -> {
                // Ép kiểu an toàn về TextViewHolder
                val textViewHolder = holder as TextViewHolder
                // Gọi hàm bind của TextViewHolder
                textViewHolder.bind(message)
            }
        }
    }

    override fun getItemCount(): Int = messages.size
}
