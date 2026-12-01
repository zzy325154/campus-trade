package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.dto.CreateOrderRequest;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.entity.TradeOrder;
import com.zzy.campustrade.mapper.OrderMapper;
import com.zzy.campustrade.mapper.ProductMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class OrderService {

    private final OrderMapper orderMapper;
    private final ProductMapper productMapper;
    private final ProductService productService;
    private final CreditScoreService creditScoreService;

    public OrderService(OrderMapper orderMapper, ProductMapper productMapper,
                        ProductService productService, CreditScoreService creditScoreService) {
        this.orderMapper = orderMapper;
        this.productMapper = productMapper;
        this.productService = productService;
        this.creditScoreService = creditScoreService;
    }

    /**
     * 下单：幂等令牌挡重复提交，原子 UPDATE 挡超卖。
     */
    @Transactional
    public TradeOrder create(Long buyerId, CreateOrderRequest req) {
        TradeOrder exist = orderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getIdempotentToken, req.getIdempotentToken()));
        if (exist != null) {
            return exist;
        }

        Product p = productMapper.selectById(req.getProductId());
        if (p == null) {
            throw new BusinessException(404, "商品不存在");
        }
        if (p.getSellerId().equals(buyerId)) {
            throw new BusinessException(400, "不能购买自己发布的商品");
        }
        if (p.getStatus() != 0) {
            throw new BusinessException(409, "商品已售出或已下架");
        }

        // 「库存是否足够」与「扣减」在同一条 UPDATE 中完成，并发下由行锁串行化
        int reserved = productMapper.reserveStock(p.getId());
        if (reserved == 0) {
            throw new BusinessException(409, "手慢了，商品已被他人下单");
        }

        TradeOrder o = new TradeOrder();
        o.setOrderNo(genOrderNo());
        o.setBuyerId(buyerId);
        o.setSellerId(p.getSellerId());
        o.setProductId(p.getId());
        o.setAmount(p.getPrice());
        o.setStatus(TradeOrder.STATUS_PENDING);
        o.setIdempotentToken(req.getIdempotentToken());
        try {
            orderMapper.insert(o);
        } catch (DuplicateKeyException e) {
            // 并发重放：撤销本次占用的库存，返回已存在的那一单
            productMapper.undoReservation(p.getId());
            TradeOrder dup = orderMapper.selectOne(new LambdaQueryWrapper<TradeOrder>()
                    .eq(TradeOrder::getIdempotentToken, req.getIdempotentToken()));
            if (dup != null) {
                return dup;
            }
            throw new BusinessException(409, "请勿重复提交");
        }

        productService.evictDetail(p.getId());
        return o;
    }

    @Transactional
    public TradeOrder finish(Long orderId, Long operatorId) {
        TradeOrder o = mustGet(orderId);
        if (o.getStatus() != TradeOrder.STATUS_PENDING) {
            throw new BusinessException(409, "订单状态不允许完成交易");
        }
        if (!o.getBuyerId().equals(operatorId) && !o.getSellerId().equals(operatorId)) {
            throw new BusinessException(403, "无权操作该订单");
        }

        o.setStatus(TradeOrder.STATUS_FINISHED);
        o.setFinishedAt(LocalDateTime.now());
        if (orderMapper.updateById(o) == 0) {
            throw new BusinessException(409, "订单状态已变化，请刷新后重试");
        }

        productMapper.markSold(o.getProductId());
        productService.evictDetail(o.getProductId());

        creditScoreService.recompute(o.getBuyerId(), "完成交易");
        creditScoreService.recompute(o.getSellerId(), "完成交易");
        return o;
    }

    @Transactional
    public TradeOrder cancel(Long orderId, Long operatorId, String reason) {
        TradeOrder o = mustGet(orderId);
        if (o.getStatus() != TradeOrder.STATUS_PENDING) {
            throw new BusinessException(409, "订单状态不允许取消");
        }
        if (!o.getBuyerId().equals(operatorId) && !o.getSellerId().equals(operatorId)) {
            throw new BusinessException(403, "无权操作该订单");
        }

        o.setStatus(TradeOrder.STATUS_CANCELED);
        o.setCanceledAt(LocalDateTime.now());
        o.setCancelReason(reason);
        if (orderMapper.updateById(o) == 0) {
            throw new BusinessException(409, "订单状态已变化，请刷新后重试");
        }

        productMapper.releaseStock(o.getProductId());
        productService.evictDetail(o.getProductId());

        if (o.getBuyerId().equals(operatorId)) {
            creditScoreService.recompute(o.getBuyerId(), "取消订单");
        }
        return o;
    }

    public List<TradeOrder> listByBuyer(Long buyerId) {
        List<TradeOrder> list = orderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getBuyerId, buyerId)
                .orderByDesc(TradeOrder::getCreatedAt));
        fillTitles(list);
        return list;
    }

    public List<TradeOrder> listBySeller(Long sellerId) {
        List<TradeOrder> list = orderMapper.selectList(new LambdaQueryWrapper<TradeOrder>()
                .eq(TradeOrder::getSellerId, sellerId)
                .orderByDesc(TradeOrder::getCreatedAt));
        fillTitles(list);
        return list;
    }

    private void fillTitles(List<TradeOrder> orders) {
        if (orders.isEmpty()) {
            return;
        }
        java.util.List<Long> ids = orders.stream().map(TradeOrder::getProductId).distinct().toList();
        java.util.Map<Long, String> titles = new java.util.HashMap<>();
        for (Product p : productMapper.selectBatchIds(ids)) {
            titles.put(p.getId(), p.getTitle());
        }
        orders.forEach(o -> o.setProductTitle(titles.get(o.getProductId())));
    }

    private TradeOrder mustGet(Long orderId) {
        TradeOrder o = orderMapper.selectById(orderId);
        if (o == null) {
            throw new BusinessException(404, "订单不存在");
        }
        return o;
    }

    private String genOrderNo() {
        long ts = System.currentTimeMillis();
        int rnd = ThreadLocalRandom.current().nextInt(10000, 99999);
        return "CT" + ts + rnd;
    }
}
