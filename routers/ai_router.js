import express from "express";
import { GoogleGenerativeAI } from "@google/generative-ai";
import Models from "../models/response/ResponseModel.js";
import fs from "fs";

const router = express.Router();

router.use(express.json());

// Khởi tạo Gemini client với API version mới
const genAI = new GoogleGenerativeAI(process.env.GEMINI_API_KEY);
const model = genAI.getGenerativeModel({ 
    model: "gemini-2.5-flash"
});
const imgTableData = JSON.parse(fs.readFileSync("./static/image_table.json", "utf-8"));
const productData = JSON.parse(fs.readFileSync("./static/products.json", "utf-8"));
const productDetailData = JSON.parse(fs.readFileSync("./static/product_details.json", "utf-8"));

// Kết hợp thông tin sản phẩm, chi tiết và hình ảnh
const productsWithDetails = productData.map(product => {
    const details = productDetailData.filter(detail => detail.product_id === product.id);
    const images = imgTableData.filter(img => img.model_id === product.id && img.model_name === "PRODUCT");
    
    return {
        id: product.id,
        name: product.name,
        img: images.length > 0 ? images[0].path : product.img_preview, 
        details: details.map(d => ({
            color: d.color,
            size: d.size,
            price: d.price
        }))
    };
});

router.post("/chat", async (req, res) => {
    try {
        const { prompt } = req.body;

        const lowerPrompt = prompt.toLowerCase();
        let relevantProducts = [];
        
        // Tìm kiếm sản phẩm phù hợp với từ khóa
        const keywords = ['jean', 'quần', 'áo', 'hoodie', 'váy', 'đầm', 'nam', 'nữ', 'đen', 'trắng', 'xanh', 'hồng'];
        const matchedKeywords = keywords.filter(keyword => lowerPrompt.includes(keyword));
        
        if (matchedKeywords.length > 0) {
            relevantProducts = productsWithDetails.filter(p => {
                const productName = p.name.toLowerCase();
                return matchedKeywords.some(keyword => productName.includes(keyword));
            });
        }
        

        
        relevantProducts = relevantProducts.slice(0, 3);
        
        // Tạo thông tin chi tiết sản phẩm cho AI
        const productInfo = relevantProducts.map(product => {
            const details = product.details.map(d => 
                `- Màu: ${d.color}, Size: ${d.size}, Giá: ${d.price}đ`
            ).join('\n');
            return `[ID: ${product.id}] ${product.name} \n${product.img}\n${details}`;
        }).join('\n\n');

        // Tạo danh sách ID sản phẩm để AI tham chiếu chính xác
        const productIds = relevantProducts.map(p => p.id).join(', ');
        
        const context = `
            Bạn là AI tư vấn bán hàng. Trả lời ngắn gọn, thân thiện và CHỈ gợi ý sản phẩm có trong danh sách dưới đây.
            
            DANH SÁCH SẢN PHẨM CÓ SẴN (CHỈ ĐƯỢC GỢI Ý NHỮNG SẢN PHẨM NÀY):
            ${productInfo}
            
            Câu hỏi khách hàng: "${prompt}"
            
            QUY TẮC QUAN TRỌNG:
            1. CHỈ ĐƯỢC gợi ý sản phẩm có ID trong danh sách: [${productIds}]
            2. KHÔNG ĐƯỢC gợi ý sản phẩm không có trong danh sách trên
            3. CHỈ GỢI Ý 1 SẢN PHẨM PHÙ HỢP NHẤT - không gợi ý nhiều sản phẩm
            4. Khi gợi ý sản phẩm, hãy nói "Bạn có thể click vào tên sản phẩm để xem chi tiết"
            5. ID sản phẩm (trong dấu []) chỉ để tham chiếu nội bộ, KHÔNG hiển thị cho khách hàng
            6. CUỐI CÂU TRẢ LỜI, hãy thêm dòng: "RECOMMENDED_PRODUCTS: [ID]" với chỉ 1 ID sản phẩm bạn đã gợi ý
            
            Khi gợi ý sản phẩm, hãy cung cấp:
            - Tên sản phẩm (có thể click để xem chi tiết)
            - Hình ảnh (URL)
            - Giá tiền
            - Size có sẵn
            - Màu sắc có sẵn
            
            Nếu không tìm thấy sản phẩm phù hợp trong danh sách trên, hãy nói "Rất tiếc, shop chưa có sản phẩm phù hợp với yêu cầu của bạn" và thêm "RECOMMENDED_PRODUCTS: []".
            
            LƯU Ý: CHỈ GỢI Ý 1 SẢN PHẨM DUY NHẤT - sản phẩm phù hợp nhất với yêu cầu của khách hàng.
            `;


        const reply = await callGeminiWithRetry(context);
        
        // Phân tích AI response để tìm sản phẩm được gợi ý
        let mentionedProducts = [];
        
        // Tìm dòng RECOMMENDED_PRODUCTS trong response
        const recommendedMatch = reply.match(/RECOMMENDED_PRODUCTS:\s*\[([^\]]*)\]/);
        if (recommendedMatch) {
            const recommendedIds = recommendedMatch[1].split(',').map(id => id.trim()).filter(id => id);
            mentionedProducts = relevantProducts.filter(product => recommendedIds.includes(product.id));
        } else {
            // Fallback: tìm kiếm theo tên sản phẩm nếu không có format mới
            relevantProducts.forEach(product => {
                const productNameInReply = reply.toLowerCase().includes(product.name.toLowerCase());
                if (productNameInReply) {
                    mentionedProducts.push(product);
                }
            });
        }
        
        // Đảm bảo chỉ trả về 1 sản phẩm duy nhất
        let finalProducts;
        if (mentionedProducts.length > 0) {
            // Lấy sản phẩm đầu tiên được AI gợi ý
            finalProducts = [mentionedProducts[0]];
        } else {
            // Lấy sản phẩm đầu tiên trong danh sách relevant
            finalProducts = [relevantProducts[0]];
        }
        
        // Tạo clickableProducts từ finalProducts
        const finalClickableProducts = finalProducts.map(product => ({
            id: product.id,
            name: product.name,
            img: product.img,
            details: product.details
        }));
        
        // Loại bỏ dòng RECOMMENDED_PRODUCTS khỏi response cuối cùng
        const cleanReply = reply.replace(/RECOMMENDED_PRODUCTS:\s*\[[^\]]*\]/g, '').trim();
        
        return res.status(200).json(new Models.ResponseModel(true, null, { 
            reply: cleanReply,
            products: finalClickableProducts
        }));
    } catch (err) {
        return res.status(500).json(new Models.ResponseModel(false, err.message, null));
    }
});

async function callGeminiWithRetry(context, retries = 2, delay = 1000) {
    for (let i = 0; i < retries; i++) {
        try {
            // Thêm timeout cho Gemini API
            const timeoutPromise = new Promise((_, reject) => 
                setTimeout(() => reject(new Error('Gemini API timeout')), 70000)
            );
            
            const resultPromise = model.generateContent(context);
            const result = await Promise.race([resultPromise, timeoutPromise]);
            
            return result.response.text();
        } catch (err) {
            if (i === retries - 1) throw err;
            await new Promise(res => setTimeout(res, delay));
        }
    }
}

export default router;