package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.dto.CreateReviewRequest;
import com.zzy.campustrade.entity.Review;
import com.zzy.campustrade.entity.TradeOrder;
import com.zzy.campustrade.mapper.OrderMapper;
import com.zzy.campustrade.mapper.ReviewMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class ReviewService {

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;

    public ReviewService(ReviewMapper reviewMapper, OrderMapper orderMapper) {
        this.reviewMapper = reviewMapper;
        this.orderMapper = orderMapper;
    }

    public Review create(Long orderId, Long reviewerId, CreateReviewRequest req) {
        TradeOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BusinessException(404, "订单不存在");
        }
        if (o.getStatus() == null || o.getStatus() != 1) {
            throw new BusinessException("订单完成后才能评价");
        }
        Long revieweeId;
        if (o.getBuyerId().equals(reviewerId)) {
            revieweeId = o.getSellerId();
        } else if (o.getSellerId().equals(reviewerId)) {
            revieweeId = o.getBuyerId();
        } else {
            throw new BusinessException(403, "无权评价该订单");
        }
        Review r = new Review();
        r.setOrderId(orderId);
        r.setReviewerId(reviewerId);
        r.setRevieweeId(revieweeId);
        r.setRating(req.getRating());
        r.setContent(req.getContent());
        try {
            reviewMapper.insert(r);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "该订单已评价");
        }
        return r;
    }

    public Page<Review> pageByUser(Long userId, int page, int size) {
        return reviewMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Review>().eq(Review::getRevieweeId, userId)
                        .orderByDesc(Review::getCreatedAt));
    }
}
