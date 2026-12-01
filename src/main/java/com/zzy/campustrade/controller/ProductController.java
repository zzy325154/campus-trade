package com.zzy.campustrade.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.dto.ProductCreateRequest;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.entity.ProductImage;
import com.zzy.campustrade.mapper.CategoryMapper;
import com.zzy.campustrade.service.ProductService;
import com.zzy.campustrade.service.RecognitionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ProductController {

    private final ProductService productService;
    private final CategoryMapper categoryMapper;
    private final RecognitionService recognitionService;

    public ProductController(ProductService productService, CategoryMapper categoryMapper,
                             RecognitionService recognitionService) {
        this.productService = productService;
        this.categoryMapper = categoryMapper;
        this.recognitionService = recognitionService;
    }

    @PostMapping("/products")
    public ApiResult<Long> create(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                  @Valid @RequestBody ProductCreateRequest req) {
        return ApiResult.ok(productService.create(userId, req));
    }

    @GetMapping("/products")
    public ApiResult<IPage<Product>> list(@RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size,
                                          @RequestParam(required = false) Integer categoryId,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) BigDecimal minPrice,
                                          @RequestParam(required = false) BigDecimal maxPrice,
                                          @RequestParam(required = false) String campus,
                                          @RequestParam(required = false) String sort,
                                          @RequestParam(required = false) Long sellerId) {
        return ApiResult.ok(productService.page(page, size, categoryId, keyword,
                minPrice, maxPrice, campus, sort, sellerId));
    }

    @GetMapping("/products/{id}")
    public ApiResult<Product> detail(@PathVariable Long id) {
        return ApiResult.ok(productService.detail(id));
    }

    @GetMapping("/products/mine")
    public ApiResult<IPage<Product>> mine(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(productService.myProducts(userId, page, size));
    }

    @PostMapping("/products/{id}/offline")
    public ApiResult<Void> offline(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                   @PathVariable Long id) {
        productService.offline(userId, id);
        return ApiResult.ok();
    }

    @PostMapping("/products/{id}/online")
    public ApiResult<Void> online(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                  @PathVariable Long id) {
        productService.online(userId, id);
        return ApiResult.ok();
    }

    @GetMapping("/products/{id}/images")
    public ApiResult<List<ProductImage>> images(@PathVariable Long id) {
        return ApiResult.ok(productService.listImages(id));
    }

    /** 发布前预览分类：不绑定商品，只返回 Top-3 推荐。 */
    @PostMapping("/recognize")
    public ApiResult<List<Map<String, Object>>> recognizePreview(@RequestParam String imageUrl) {
        return ApiResult.ok(recognitionService.recognize(null, imageUrl));
    }

    /** 图片分类推荐，模型未接通时返回空列表，前端回退为手动选择。 */
    @PostMapping("/products/{id}/recognize")
    public ApiResult<List<Map<String, Object>>> recognize(@PathVariable Long id,
                                                          @RequestParam String imageUrl) {
        return ApiResult.ok(recognitionService.recognize(id, imageUrl));
    }

    @GetMapping("/categories")
    public ApiResult<List<com.zzy.campustrade.entity.Category>> categories() {
        return ApiResult.ok(categoryMapper.selectList(null));
    }
}
