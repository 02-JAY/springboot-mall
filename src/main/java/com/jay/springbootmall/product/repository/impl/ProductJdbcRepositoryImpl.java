package com.jay.springbootmall.product.repository.impl;

import com.jay.springbootmall.product.repository.ProductJdbcRepository;
import com.jay.springbootmall.product.model.Product;
import com.jay.springbootmall.product.model.ProductCategory;
import com.jay.springbootmall.product.repository.ProductRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ProductJdbcRepositoryImpl implements ProductJdbcRepository {

    private static final int MAX_KEYWORD_TOKENS = 5;

    private final NamedParameterJdbcOperations namedParameterJdbcOperations;
    private final ProductRowMapper productRowMapper;

    public ProductJdbcRepositoryImpl(NamedParameterJdbcOperations namedParameterJdbcOperations,
                          ProductRowMapper productRowMapper) {
        this.namedParameterJdbcOperations = namedParameterJdbcOperations;
        this.productRowMapper = productRowMapper;
    }

    @Override
    public List<Product> getProducts(String search, ProductCategory category, Integer minPrice, Integer maxPrice,
                                     Boolean isPromotion, Integer page, Integer size, String orderBy, String sort) {

        StringBuilder sql = new StringBuilder(
                "SELECT product_id, product_name, brand, category, price, stock, " +
                        "version, is_promo, product_spec, image_url, description, is_deleted, " +
                        "created_date, last_modified_date " +
                        "FROM product " +
                        "WHERE 1=1 "
        );

        Map<String, Object> map = new HashMap<>();

        sql.append("AND is_deleted = 0 ");

        if (search != null && !search.trim().isEmpty()) {
            sql.append("AND (product_name LIKE :search OR brand LIKE :search) ");
            map.put("search", "%" + search + "%");
        }

        if (category != null) {
            sql.append("AND category = :category ");
            map.put("category", category.name());
        }

        if (minPrice != null) {
            sql.append("AND price >= :minPrice ");
            map.put("minPrice", minPrice);
        }

        if (maxPrice != null) {
            sql.append("AND price <= :maxPrice ");
            map.put("maxPrice", maxPrice);
        }

        if (isPromotion != null && isPromotion) {
            sql.append("AND is_promo = 1 ");
        }

        String validOrderBy = "created_date";
        if ("price".equalsIgnoreCase(orderBy) || "product_id".equalsIgnoreCase(orderBy) || "last_modified_date".equalsIgnoreCase(orderBy)) {
            validOrderBy = orderBy;
        }

        String validSort = "DESC";
        if ("asc".equalsIgnoreCase(sort)) {
            validSort = "ASC";
        }

        sql.append("ORDER BY ").append(validOrderBy).append(" ").append(validSort).append(" ");

        sql.append("LIMIT :size OFFSET :offset ");
        map.put("size", size);
        map.put("offset", page * size);

        return namedParameterJdbcOperations.query(sql.toString(), map, productRowMapper);
    }

    @Override
    public List<Product> getBotRecommendations(String keyword, ProductCategory category, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT product_id, product_name, brand, category, price, stock, " +
                        "version, is_promo, product_spec, image_url, description, is_deleted, " +
                        "created_date, last_modified_date " +
                        "FROM product " +
                        "WHERE is_deleted = 0 AND stock > 0 "
        );

        Map<String, Object> map = new HashMap<>();

        if (category != null) {
            sql.append("AND category = :category ");
            map.put("category", category.name());
        }

        if (keyword != null && !keyword.isBlank()) {
            // 以空白切詞並去重，限制最多 MAX_KEYWORD_TOKENS 個，避免動態 SQL 無限膨脹
            List<String> tokens = Arrays.stream(keyword.trim().split("\\s+"))
                    .distinct()
                    .limit(MAX_KEYWORD_TOKENS)
                    .toList();

            sql.append("AND ( ");
            for (int i = 0; i < tokens.size(); i++) {
                if (i > 0) {
                    sql.append("OR ");
                }
                String param = "token" + i;
                sql.append("(product_name LIKE :").append(param)
                        .append(" OR description LIKE :").append(param)
                        .append(" OR brand LIKE :").append(param).append(") ");
                map.put(param, "%" + escapeLike(tokens.get(i)) + "%");
            }
            sql.append(") ");
        }

        sql.append("ORDER BY is_promo DESC, created_date DESC ");
        sql.append("LIMIT :limit");
        map.put("limit", limit);

        return namedParameterJdbcOperations.query(sql.toString(), map, productRowMapper);
    }

    /**
     * 跳脫 LIKE 的萬用字元（\ % _），避免使用者輸入的 % 或 _ 被當成萬用字元。
     */
    private static String escapeLike(String raw) {
        return raw.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    @Override
    public List<Product> getAllProductsForAdmin(Integer isDeleted, Integer page, Integer size) {
        StringBuilder sql = new StringBuilder(
                "SELECT product_id, product_name, brand, category, price, stock, " +
                        "version, is_promo, product_spec, image_url, description, is_deleted, " +
                        "created_date, last_modified_date " +
                        "FROM product " +
                        "WHERE 1=1 "
        );

        Map<String, Object> map = new HashMap<>();

        if (isDeleted != null) {
            sql.append("AND is_deleted = :isDeleted ");
            map.put("isDeleted", isDeleted);
        }

        sql.append("ORDER BY last_modified_date DESC, product_id DESC ");
        sql.append("LIMIT :size OFFSET :offset ");
        map.put("size", size);
        map.put("offset", page * size);

        return namedParameterJdbcOperations.query(sql.toString(), map, productRowMapper);
    }
}