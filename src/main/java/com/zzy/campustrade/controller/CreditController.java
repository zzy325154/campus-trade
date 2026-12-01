package com.zzy.campustrade.controller;

import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.service.CreditScoreService;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/credit")
public class CreditController {

    private final CreditScoreService creditScoreService;

    public CreditController(CreditScoreService creditScoreService) {
        this.creditScoreService = creditScoreService;
    }

    @GetMapping("/me")
    public ApiResult<Map<String, Object>> me(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId) {
        return ApiResult.ok(detail(userId));
    }

    @GetMapping("/users/{id}")
    public ApiResult<Map<String, Object>> ofUser(@PathVariable Long id) {
        return ApiResult.ok(detail(id));
    }

    @GetMapping("/weights")
    public ApiResult<Map<String, Object>> weights() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ahp", creditScoreService.ahpWeights());
        m.put("combined", creditScoreService.combinedWeights());
        m.put("consistencyRatio", creditScoreService.consistencyRatio());
        return ApiResult.ok(m);
    }

    @GetMapping("/logs")
    public ApiResult<com.baomidou.mybatisplus.extension.plugins.pagination.Page<
            com.zzy.campustrade.entity.CreditLog>> logs(
            @RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(creditScoreService.logs(userId, page, size));
    }

    private Map<String, Object> detail(Long userId) {
        int score = creditScoreService.currentScore(userId);
        double[] x = creditScoreService.indicators(userId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("score", score);
        m.put("level", creditScoreService.level(score));
        Map<String, Object> ind = new LinkedHashMap<>();
        ind.put("completionRate", round(x[0]));
        ind.put("reviewScore", round(x[1]));
        ind.put("reportScore", round(x[2]));
        ind.put("activity", round(x[3]));
        m.put("indicators", ind);
        return m;
    }

    private double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }
}
