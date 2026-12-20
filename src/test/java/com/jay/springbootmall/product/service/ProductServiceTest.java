package com.jay.springbootmall.product.service;

import com.jay.springbootmall.product.repository.ProductRepository;
import com.jay.springbootmall.product.model.Product;
import com.jay.springbootmall.product.model.ProductCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
public class ProductServiceTest {

    // 使用不太可能與既有資料撞名的關鍵字，讓測試結果可預期
    private static final String UNIQUE_KEYWORD = "UT除濕機X9";

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    private Product saveProduct(String name, ProductCategory category, int stock, boolean promo, int isDeleted) {
        Product product = new Product();
        product.setProductName(name);
        product.setBrand("TestBrand");
        product.setCategory(category);
        product.setPrice(10000);
        product.setStock(stock);
        product.setIsPromo(promo);
        product.setIsDeleted(isDeleted);
        product.setProductSpec(new HashMap<>());
        product.setImageUrl("https://example.com/test.png");
        return productRepository.saveAndFlush(product);
    }

    @Test
    @DisplayName("LINE Bot推薦 - 過濾下架/無庫存商品、促銷優先、最多 3 筆")
    void getBotRecommendations_shouldFilterDeletedAndOutOfStock_andPutPromoFirst() {
        saveProduct("【限時特惠】" + UNIQUE_KEYWORD, ProductCategory.DEHUMIDIFIER, 5, true, 0);
        saveProduct("一般款 " + UNIQUE_KEYWORD, ProductCategory.DEHUMIDIFIER, 10, false, 0);
        saveProduct("已下架 " + UNIQUE_KEYWORD, ProductCategory.DEHUMIDIFIER, 3, true, 1);
        saveProduct("缺貨中 " + UNIQUE_KEYWORD, ProductCategory.DEHUMIDIFIER, 0, true, 0);

        List<Product> result = productService.getBotRecommendations(UNIQUE_KEYWORD, ProductCategory.DEHUMIDIFIER);

        assertNotNull(result);
        assertEquals(2, result.size(), "只有上架且有庫存的 2 筆應被推薦");
        assertEquals("【限時特惠】" + UNIQUE_KEYWORD, result.get(0).getProductName(), "促銷商品應排在最前面");
        assertTrue(result.stream().allMatch(p -> p.getIsDeleted() == 0), "不得推薦已下架商品");
        assertTrue(result.stream().allMatch(p -> p.getStock() > 0), "不得推薦無庫存商品");
    }

    @Test
    @DisplayName("LINE Bot推薦 - 多個關鍵字以空白分隔，任一命中即可")
    void getBotRecommendations_shouldMatchAnyToken() {
        saveProduct(UNIQUE_KEYWORD + " 甲款", ProductCategory.DEHUMIDIFIER, 5, false, 0);

        List<Product> result = productService.getBotRecommendations("查無此字ZZZ " + UNIQUE_KEYWORD, ProductCategory.DEHUMIDIFIER);

        assertEquals(1, result.size());
        assertEquals(UNIQUE_KEYWORD + " 甲款", result.get(0).getProductName());
    }

    @Test
    @DisplayName("LINE Bot推薦 - 分類內查無關鍵字時，降級為全站關鍵字搜尋")
    void getBotRecommendations_shouldFallbackToKeywordAcrossCategories() {
        // 商品在 DEHUMIDIFIER，但 AI 猜錯分類傳了 FRAGRANCE_PACK
        saveProduct(UNIQUE_KEYWORD + " 跨分類", ProductCategory.DEHUMIDIFIER, 5, false, 0);

        List<Product> result = productService.getBotRecommendations(UNIQUE_KEYWORD, ProductCategory.FRAGRANCE_PACK);

        assertEquals(1, result.size());
        assertEquals(UNIQUE_KEYWORD + " 跨分類", result.get(0).getProductName());
    }

    @Test
    @DisplayName("LINE Bot推薦 - 關鍵字完全查無時，降級為該分類的保底推薦")
    void getBotRecommendations_shouldFallbackToCategory() {
        saveProduct("分類保底商品", ProductCategory.DEHUMIDIFIER, 5, true, 0);

        List<Product> result = productService.getBotRecommendations("完全不存在的關鍵字QQ", ProductCategory.DEHUMIDIFIER);

        assertFalse(result.isEmpty());
        assertTrue(result.size() <= 3);
        assertTrue(result.stream().allMatch(p -> p.getCategory() == ProductCategory.DEHUMIDIFIER),
                "應退守為同分類商品");
    }
}
