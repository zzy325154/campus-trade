package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.dto.ProductCreateRequest;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.entity.ProductImage;
import com.zzy.campustrade.mapper.ProductImageMapper;
import com.zzy.campustrade.mapper.ProductMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String DETAIL_KEY = "product:detail:";
    private static final Duration DETAIL_TTL = Duration.ofMinutes(10);

    private final ProductMapper productMapper;
    private final ProductImageMapper productImageMapper;
    private final CreditScoreService creditScoreService;
    private final RedisTemplate<String, Object> redisTemplate;

    public ProductService(ProductMapper productMapper, ProductImageMapper productImageMapper,
                          CreditScoreService creditScoreService,
                          RedisTemplate<String, Object> redisTemplate) {
        this.productMapper = productMapper;
        this.productImageMapper = productImageMapper;
        this.creditScoreService = creditScoreService;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public Long create(Long sellerId, ProductCreateRequest req) {
        creditScoreService.assertCanPublish(sellerId);
        Product p = new Product();
        p.setSellerId(sellerId);
        p.setCategoryId(req.getCategoryId() == null ? 0 : req.getCategoryId());
        p.setTitle(req.getTitle());
        p.setDescription(req.getDescription());
        p.setPrice(req.getPrice());
        p.setOriginalPrice(req.getOriginalPrice());
        p.setConditionLevel(req.getConditionLevel());
        p.setCampus(req.getCampus());
        p.setTradeLocation(req.getTradeLocation());
        p.setStock(req.getStock() == null ? 1 : req.getStock());
        p.setStatus(0);
        p.setVersion(0);
        p.setViewCount(0);
        p.setFavoriteCount(0);
        productMapper.insert(p);
        if (req.getImages() != null && !req.getImages().isEmpty()) {
            int sort = 0;
            for (String url : req.getImages()) {
                if (!StringUtils.hasText(url)) {
                    continue;
                }
                ProductImage img = new ProductImage();
                img.setProductId(p.getId());
                img.setUrl(url);
                img.setSort(sort++);
                productImageMapper.insert(img);
            }
        }
        return p.getId();
    }

    public java.util.List<ProductImage> listImages(Long productId) {
        return productImageMapper.selectList(new LambdaQueryWrapper<ProductImage>()
                .eq(ProductImage::getProductId, productId)
                .orderByAsc(ProductImage::getSort));
    }

    public IPage<Product> page(int page, int size, Integer categoryId, String keyword,
                               BigDecimal minPrice, BigDecimal maxPrice, String campus, String sort,
                               Long sellerId) {
        LambdaQueryWrapper<Product> q = new LambdaQueryWrapper<Product>()
                .eq(Product::getStatus, 0);
        if (sellerId != null) {
            q.eq(Product::getSellerId, sellerId);
        }
        if (categoryId != null && categoryId > 0) {
            q.eq(Product::getCategoryId, categoryId);
        }
        if (StringUtils.hasText(keyword)) {
            q.like(Product::getTitle, keyword);
        }
        if (minPrice != null) {
            q.ge(Product::getPrice, minPrice);
        }
        if (maxPrice != null) {
            q.le(Product::getPrice, maxPrice);
        }
        if (StringUtils.hasText(campus)) {
            q.eq(Product::getCampus, campus);
        }
        if ("price_asc".equals(sort)) {
            q.orderByAsc(Product::getPrice);
        } else if ("price_desc".equals(sort)) {
            q.orderByDesc(Product::getPrice);
        } else {
            q.orderByDesc(Product::getCreatedAt);
        }
        IPage<Product> result = productMapper.selectPage(new Page<>(page, size), q);
        fillCovers(result.getRecords());
        return result;
    }

    public IPage<Product> myProducts(Long sellerId, int page, int size) {
        IPage<Product> result = productMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Product>()
                        .eq(Product::getSellerId, sellerId)
                        .orderByDesc(Product::getCreatedAt));
        fillCovers(result.getRecords());
        return result;
    }

    @Transactional
    public void offline(Long sellerId, Long productId) {
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new BusinessException(404, "商品不存在");
        }
        if (!p.getSellerId().equals(sellerId)) {
            throw new BusinessException(403, "只能下架自己发布的商品");
        }
        if (p.getStatus() != null && p.getStatus() == 1) {
            throw new BusinessException(409, "商品已被预订，无法下架");
        }
        p.setStatus(3);
        productMapper.updateById(p);
        evictDetail(productId);
    }

    @Transactional
    public void online(Long sellerId, Long productId) {
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new BusinessException(404, "商品不存在");
        }
        if (!p.getSellerId().equals(sellerId)) {
            throw new BusinessException(403, "只能上架自己发布的商品");
        }
        if (p.getStatus() == null || p.getStatus() != 3) {
            throw new BusinessException(409, "只有已下架的商品可以重新上架");
        }
        if (p.getStock() == null || p.getStock() <= 0) {
            throw new BusinessException(409, "库存不足，无法上架");
        }
        p.setStatus(0);
        productMapper.updateById(p);
        evictDetail(productId);
    }

    private void fillCovers(java.util.List<Product> products) {
        if (products.isEmpty()) {
            return;
        }
        java.util.List<Long> ids = products.stream().map(Product::getId).toList();
        java.util.List<ProductImage> images = productImageMapper.selectList(
                new LambdaQueryWrapper<ProductImage>()
                        .in(ProductImage::getProductId, ids)
                        .orderByAsc(ProductImage::getSort));
        java.util.Map<Long, String> first = new java.util.HashMap<>();
        for (ProductImage img : images) {
            first.putIfAbsent(img.getProductId(), img.getUrl());
        }
        for (Product p : products) {
            p.setCover(first.get(p.getId()));
        }
    }

    /**
     * 详情走 Redis 缓存，缓存不可用时自动降级直查数据库，不影响主流程。
     */
    public Product detail(Long id) {
        String key = DETAIL_KEY + id;
        try {
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached instanceof Product p) {
                productMapper.increaseView(id);
                p.setViewCount((p.getViewCount() == null ? 0 : p.getViewCount()) + 1);
                return p;
            }
        } catch (Exception e) {
            log.debug("redis unavailable, fallback to db: {}", e.getMessage());
        }

        Product p = productMapper.selectById(id);
        if (p == null) {
            throw new BusinessException(404, "商品不存在");
        }
        productMapper.increaseView(id);
        p.setViewCount((p.getViewCount() == null ? 0 : p.getViewCount()) + 1);
        try {
            redisTemplate.opsForValue().set(key, p, DETAIL_TTL);
        } catch (Exception e) {
            log.debug("redis set failed: {}", e.getMessage());
        }
        return p;
    }

    public void evictDetail(Long id) {
        try {
            redisTemplate.delete(DETAIL_KEY + id);
        } catch (Exception e) {
            log.debug("redis evict failed: {}", e.getMessage());
        }
    }
}
