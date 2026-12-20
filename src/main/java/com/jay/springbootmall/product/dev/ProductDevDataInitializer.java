package com.jay.springbootmall.product.dev;

import com.jay.springbootmall.product.model.Product;
import com.jay.springbootmall.product.model.ProductCategory;
import com.jay.springbootmall.product.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * 開發環境專用：啟動時若商品表是空的，自動塞入範例商品，方便直接用 Swagger 測試。
 * <p>
 * - 只在 {@code dev} profile 啟用（本機 config/application.properties 設定 spring.profiles.active=dev），
 *   正式環境不會載入這個 Bean。
 * - 商品表已有任何資料時完全不動作，不會重複新增或覆蓋。
 * - 範例刻意涵蓋促銷、缺貨、已下架等狀態，可直接驗證推薦排序與上下架卡控。
 */
@Component
@Profile("dev")
public class ProductDevDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductDevDataInitializer.class);
    private static final String SAMPLE_IMAGE = "https://placehold.co/600x400?text=Product";

    private final ProductRepository productRepository;

    public ProductDevDataInitializer(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (productRepository.count() > 0) {
            log.info("[dev] 商品表已有資料，略過範例商品初始化");
            return;
        }

        List<Product> samples = List.of(
                sample("【限時特惠】薰衣草香氛防潮包", "Aroma", ProductCategory.FRAGRANCE_PACK, 199, 50, true, 0,
                        "放鬆舒眠的薰衣草香，衣櫃除濕兩用", Map.of("香味", "薰衣草", "重量", "100g")),
                sample("無香料活性碳防潮包", "Aroma", ProductCategory.FRAGRANCE_PACK, 149, 80, false, 0,
                        "無香味配方，適合鞋櫃與書櫃", Map.of("香味", "無", "重量", "120g")),
                sample("【限時特惠】一級節能除濕機 16L", "Panasonic", ProductCategory.DEHUMIDIFIER, 12900, 8, true, 0,
                        "一級能效，適合梅雨季大坪數空間", Map.of("容量", "16L", "能源效率", "一級")),
                sample("小坪數靜音除濕機 6L", "Muji", ProductCategory.DEHUMIDIFIER, 5990, 0, false, 0,
                        "目前缺貨，用來驗證推薦會過濾無庫存商品", Map.of("容量", "6L")),
                sample("相機專用電子防潮箱 50L", "Eureka", ProductCategory.DRY_BOX, 3990, 15, false, 0,
                        "精準控濕，保護相機與鏡頭", Map.of("容量", "50L", "濕度範圍", "35-60%")),
                sample("舊款電子防潮箱 30L（已下架）", "Eureka", ProductCategory.DRY_BOX, 2490, 5, false, 1,
                        "已下架商品，用來驗證前台與推薦都不會顯示", Map.of("容量", "30L"))
        );

        productRepository.saveAll(samples);
        log.info("[dev] 已建立 {} 筆範例商品", samples.size());
    }

    private static Product sample(String name, String brand, ProductCategory category, int price, int stock,
                                  boolean promo, int isDeleted, String description, Map<String, Object> spec) {
        Product product = new Product();
        product.setProductName(name);
        product.setBrand(brand);
        product.setCategory(category);
        product.setPrice(price);
        product.setStock(stock);
        product.setIsPromo(promo);
        product.setIsDeleted(isDeleted);
        product.setDescription(description);
        product.setProductSpec(new java.util.HashMap<>(spec));
        product.setImageUrl(SAMPLE_IMAGE);
        return product;
    }
}
