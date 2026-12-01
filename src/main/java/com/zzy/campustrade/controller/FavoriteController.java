package com.zzy.campustrade.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.service.FavoriteService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @PostMapping("/{productId}")
    public ApiResult<Void> add(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                               @PathVariable Long productId) {
        favoriteService.add(userId, productId);
        return ApiResult.ok();
    }

    @DeleteMapping("/{productId}")
    public ApiResult<Void> remove(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                  @PathVariable Long productId) {
        favoriteService.remove(userId, productId);
        return ApiResult.ok();
    }

    @GetMapping
    public ApiResult<Page<Product>> list(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(favoriteService.page(userId, page, size));
    }
}
