package com.zzy.campustrade.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.dto.CreateReviewRequest;
import com.zzy.campustrade.entity.Review;
import com.zzy.campustrade.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/orders/{orderId}/reviews")
    public ApiResult<Review> create(@PathVariable Long orderId,
                                    @RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                    @Valid @RequestBody CreateReviewRequest req) {
        return ApiResult.ok(reviewService.create(orderId, userId, req));
    }

    @GetMapping("/users/{userId}/reviews")
    public ApiResult<Page<Review>> list(@PathVariable Long userId,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        return ApiResult.ok(reviewService.pageByUser(userId, page, size));
    }
}
