package com.jay.springbootmall.product.repository;

import com.jay.springbootmall.product.model.Product;
import com.jay.springbootmall.product.model.ProductCategory;

import java.util.List;

public interface ProductJdbcRepository {

    List<Product> getProducts(String search, ProductCategory category, Integer minPrice, Integer maxPrice,
                              Boolean isPromotion, Integer page, Integer size, String orderBy, String sort);

    /**
     * LINE Bot 推薦查詢：只回傳上架且有庫存的商品，促銷優先、其次最新。
     *
     * @param keyword  以空白分隔的關鍵字（任一命中即可），null/空白代表不限
     * @param category 商品分類，null 代表不限
     * @param limit    最多回傳筆數
     */
    List<Product> getBotRecommendations(String keyword, ProductCategory category, int limit);

    List<Product> getAllProductsForAdmin(Integer isDeleted, Integer page, Integer size);
}