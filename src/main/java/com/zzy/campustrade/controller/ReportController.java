package com.zzy.campustrade.controller;

import com.zzy.campustrade.common.ApiResult;
import com.zzy.campustrade.config.AuthInterceptor;
import com.zzy.campustrade.dto.CreateReportRequest;
import com.zzy.campustrade.entity.Report;
import com.zzy.campustrade.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public ApiResult<Report> create(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) Long userId,
                                    @Valid @RequestBody CreateReportRequest req) {
        return ApiResult.ok(reportService.create(userId, req));
    }
}
