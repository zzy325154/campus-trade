package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.dto.CreateReportRequest;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.entity.Report;
import com.zzy.campustrade.entity.User;
import com.zzy.campustrade.mapper.ProductMapper;
import com.zzy.campustrade.mapper.ReportMapper;
import com.zzy.campustrade.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {

    private final ReportMapper reportMapper;
    private final ProductMapper productMapper;
    private final UserMapper userMapper;
    private final CreditScoreService creditScoreService;

    public ReportService(ReportMapper reportMapper, ProductMapper productMapper,
                         UserMapper userMapper, CreditScoreService creditScoreService) {
        this.reportMapper = reportMapper;
        this.productMapper = productMapper;
        this.userMapper = userMapper;
        this.creditScoreService = creditScoreService;
    }

    public Report create(Long reporterId, CreateReportRequest req) {
        if (req.getTargetType() != 1 && req.getTargetType() != 2) {
            throw new BusinessException("举报对象类型只能是 1 商品或 2 用户");
        }
        if (req.getTargetType() == 1) {
            Product p = productMapper.selectById(req.getTargetId());
            if (p == null) {
                throw new BusinessException(404, "商品不存在");
            }
            if (p.getSellerId().equals(reporterId)) {
                throw new BusinessException("不能举报自己发布的商品");
            }
        } else {
            if (userMapper.selectById(req.getTargetId()) == null) {
                throw new BusinessException(404, "用户不存在");
            }
            if (req.getTargetId().equals(reporterId)) {
                throw new BusinessException("不能举报自己");
            }
        }
        Report r = new Report();
        r.setReporterId(reporterId);
        r.setTargetType(req.getTargetType());
        r.setTargetId(req.getTargetId());
        r.setReason(req.getReason());
        r.setStatus(0);
        reportMapper.insert(r);
        return r;
    }

    public Page<Report> page(Integer status, int page, int size) {
        LambdaQueryWrapper<Report> q = new LambdaQueryWrapper<>();
        if (status != null) {
            q.eq(Report::getStatus, status);
        }
        q.orderByDesc(Report::getCreatedAt);
        Page<Report> result = reportMapper.selectPage(new Page<>(page, size), q);
        fillTargetLabels(result.getRecords());
        return result;
    }

    private void fillTargetLabels(java.util.List<Report> reports) {
        if (reports.isEmpty()) {
            return;
        }
        java.util.List<Long> productIds = reports.stream()
                .filter(r -> r.getTargetType() == 1).map(Report::getTargetId).distinct().toList();
        java.util.List<Long> userIds = reports.stream()
                .filter(r -> r.getTargetType() == 2).map(Report::getTargetId).distinct().toList();
        java.util.Map<Long, String> names = new java.util.HashMap<>();
        if (!productIds.isEmpty()) {
            for (Product p : productMapper.selectBatchIds(productIds)) {
                names.put(p.getId(), p.getTitle());
            }
        }
        if (!userIds.isEmpty()) {
            for (User u : userMapper.selectBatchIds(userIds)) {
                names.put(u.getId(), u.getNickname());
            }
        }
        for (Report r : reports) {
            r.setTargetLabel(names.getOrDefault(r.getTargetId(), "已删除"));
        }
    }

    /**
     * 处理举报：1 成立、2 驳回。成立时对商品下架或对用户扣分。
     */
    @Transactional
    public Report handle(Long reportId, int result) {
        if (result != 1 && result != 2) {
            throw new BusinessException("处理结果只能是 1 成立或 2 驳回");
        }
        Report r = reportMapper.selectById(reportId);
        if (r == null) {
            throw new BusinessException(404, "举报不存在");
        }
        if (r.getStatus() != 0) {
            throw new BusinessException("该举报已处理");
        }
        r.setStatus(result);
        reportMapper.updateById(r);
        if (result == 1) {
            if (r.getTargetType() == 1) {
                Product p = productMapper.selectById(r.getTargetId());
                if (p != null) {
                    p.setStatus(3);
                    productMapper.updateById(p);
                    creditScoreService.recompute(p.getSellerId(), "商品被举报成立");
                }
            } else if (r.getTargetType() == 2) {
                User u = userMapper.selectById(r.getTargetId());
                if (u != null) {
                    creditScoreService.recompute(u.getId(), "举报核实成立");
                }
            }
        }
        return r;
    }
}
