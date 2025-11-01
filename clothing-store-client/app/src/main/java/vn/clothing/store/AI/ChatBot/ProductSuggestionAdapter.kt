package vn.clothing.store.AI.ChatBot

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import vn.clothing.store.R

// BƯỚC 1: Thêm một tham số lambda vào constructor
class ProductSuggestionAdapter(
    private val products: List<ProductModel>,
    private val onItemClicked: (ProductModel) -> Unit // Hàm sẽ được gọi khi click
) : RecyclerView.Adapter<ProductSuggestionAdapter.ProductViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product_suggestion, parent, false)
        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = products[position]
        // BƯỚC 2: Truyền product và hàm click vào ViewHolder
        holder.bind(product, onItemClicked)
    }

    override fun getItemCount(): Int = products.size

    class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivProductImage: ImageView = itemView.findViewById(R.id.ivProductImage)
        private val tvProductName: TextView = itemView.findViewById(R.id.tvProductName)
        private val tvProductColor: TextView = itemView.findViewById(R.id.tvProductColor)
        private val tvProductSize: TextView = itemView.findViewById(R.id.tvProductSize)
        private val tvProductPrice: TextView = itemView.findViewById(R.id.tvProductPrice)

        // BƯỚC 3: Cập nhật hàm bind để nhận và xử lý click
        fun bind(product: ProductModel, onItemClicked: (ProductModel) -> Unit) {
            tvProductName.text = product.name
            tvProductColor.text = "Màu: ${product.color}"
            // Giả sử product.size và product.price đã được định dạng đúng
            tvProductSize.text = "Size: ${product.size}"
            tvProductPrice.text = product.price

            Glide.with(itemView.context)
                .load(product.imageUrl)
                .placeholder(R.drawable.placeholder_background)
                .error(R.drawable.placeholder_background)
                .into(ivProductImage)

            // BƯỚC 4: Thêm OnClickListener cho toàn bộ item
            itemView.setOnClickListener {
                onItemClicked(product) // Gọi hàm lambda và truyền product ra ngoài
            }
        }
    }
}
