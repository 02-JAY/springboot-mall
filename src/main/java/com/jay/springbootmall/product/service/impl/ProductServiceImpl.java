package com.jay.springbootmall.product.service.impl;

import com.jay.springbootmall.product.repository.ProductJdbcRepository;
import com.jay.springbootmall.product.repository.ProductRepository;
import com.jay.springbootmall.exception.IllegalOperationException;
import com.jay.springbootmall.exception.ResourceNotFoundException;
import com.jay.springbootmall.product.model.Product;
import com.jay.springbootmall.product.model.ProductCategory;
import com.jay.springbootmall.product.dto.ProductRequestDTO;
import com.jay.springbootmall.product.service.ProductService;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;

@Service
public class ProductServiceImpl implements ProductService {

    /** LINE Carousel 一次顯示的推薦商品數量 */
    private static final int BOT_RECOMMENDATION_LIMIT = 3;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductJdbcRepository productDao;

    // 區塊 A：後台管理系統 (Back-Office / Admin CMS)

    @Transactional
    @Override
    public Product createProduct(ProductRequestDTO productRequestDTO) {
        Product product = new Product();
        product.setProductName(productRequestDTO.getProductName());
        product.setBrand(productRequestDTO.getBrand());
        product.setCategory(productRequestDTO.getCategory());
        product.setPrice(productRequestDTO.getPrice());
        product.setStock(productRequestDTO.getStock());
        product.setIsPromo(productRequestDTO.getIsPromo());
        product.setProductSpec(productRequestDTO.getProductSpec());
        product.setImageUrl(productRequestDTO.getImageUrl());
        product.setDescription(productRequestDTO.getDescription());

        return productRepository.save(product);
    }

    @Override
    public List<Product> getAllProductsForAdmin(Integer isDeleted, Integer page, Integer size) {
        return productDao.getAllProductsForAdmin(isDeleted, page, size);
    }

    @Override
    @Transactional
    public Product updateProduct(Integer productId, ProductRequestDTO productRequestDTO) {
        Product existingProduct = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("修改失敗：找不到該商品，ID: " + productId));

        if (existingProduct.getIsDeleted() == 1) {
            throw new IllegalOperationException("修改失敗：該商品目前處於下架/刪除狀態，請先將其「恢復上架」後再進行資料修改。");
        }

        existingProduct.setProductName(productRequestDTO.getProductName());
        existingProduct.setBrand(productRequestDTO.getBrand());
        existingProduct.setCategory(productRequestDTO.getCategory());
        existingProduct.setPrice(productRequestDTO.getPrice());
        existingProduct.setStock(productRequestDTO.getStock());
        existingProduct.setIsPromo(productRequestDTO.getIsPromo());
        existingProduct.setImageUrl(productRequestDTO.getImageUrl());
        existingProduct.setDescription(productRequestDTO.getDescription());

        if (productRequestDTO.getProductSpec() != null) {
            existingProduct.setProductSpec(productRequestDTO.getProductSpec());
        } else {
            existingProduct.setProductSpec(new HashMap<>());
        }

        return productRepository.save(existingProduct);
    }

    @Override
    @Transactional
    public void deleteProductById(Integer productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("刪除失敗：找不到該商品，ID: " + productId));

        if (product.getIsDeleted() == 1) {
            throw new IllegalOperationException("該商品目前已處於下架狀態，不需重複下架。");
        }

        product.setIsDeleted(1);
        productRepository.save(product);
    }

    @Override
    @Transactional
    public void restoreProductById(Integer productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("恢復失敗：找不到該商品，ID: " + productId));

        if (product.getIsDeleted() == 0) {
            throw new IllegalOperationException("該商品目前處於正常上架狀態，不需恢復。");
        }

        product.setIsDeleted(0);
        productRepository.save(product);
    }

    @Override
    public Product getProductByIdForAdmin(Integer productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("後台查詢失敗：找不到該商品，ID: " + productId));
    }

    // 區塊 B：前台購物網站與外部檢索 (Client Portal / LINE Bot API)

    @Override
    public Product getProductByIdForClient(Integer productId) {
        return productRepository.findByProductIdAndIsDeleted(productId, 0)
                .orElseThrow(() -> new ResourceNotFoundException("商品已下架或不存在，ID: " + productId));
    }

    @Override
    public List<Product> getProducts(String search, ProductCategory category, Integer minPrice, Integer maxPrice,
                                     Boolean isPromotion, Integer page, Integer size, String orderBy, String sort) {
        return productDao.getProducts(search, category, minPrice, maxPrice, isPromotion, page, size, orderBy, sort);
    }

    /**
     * LINE Bot 專用：具備 4 階段降級機制的智慧推薦
     * 1. 分類 + 關鍵字 → 2. 全站關鍵字 → 3. 分類保底 → 4. 全站保底
     * 每一階段只有在前一階段查無結果、且條件確實不同時才會執行，避免重複查詢。
     */
    @Override
    public List<Product> getBotRecommendations(String keyword, ProductCategory category) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        boolean hasCategory = category != null;

        // 1. 嚴格條件：分類 + 關鍵字（任一為空時，DAO 會自動忽略該條件）
        List<Product> products = productDao.getBotRecommendations(keyword, category, BOT_RECOMMENDATION_LIMIT);

        // 2. 降級 A：放寬分類，全站搜尋關鍵字（沒給分類時與第 1 階段相同，略過）
        if (products.isEmpty() && hasKeyword && hasCategory) {
            products = productDao.getBotRecommendations(keyword, null, BOT_RECOMMENDATION_LIMIT);
        }

        // 3. 降級 B：放棄關鍵字，退守該分類的促銷/最新商品（沒給關鍵字時與第 1 階段相同，略過）
        if (products.isEmpty() && hasCategory && hasKeyword) {
            products = productDao.getBotRecommendations(null, category, BOT_RECOMMENDATION_LIMIT);
        }

        // 4. 最後防線：全站促銷/最新商品（若全站都無上架且有庫存的商品，仍可能回傳空清單）
        if (products.isEmpty() && (hasKeyword || hasCategory)) {
            products = productDao.getBotRecommendations(null, null, BOT_RECOMMENDATION_LIMIT);
        }

        return products;
    }
}