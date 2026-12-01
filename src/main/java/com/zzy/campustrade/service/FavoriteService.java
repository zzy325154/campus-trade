package com.zzy.campustrade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zzy.campustrade.common.BusinessException;
import com.zzy.campustrade.entity.Favorite;
import com.zzy.campustrade.entity.Product;
import com.zzy.campustrade.mapper.FavoriteMapper;
import com.zzy.campustrade.mapper.ProductMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FavoriteService {

    private final FavoriteMapper favoriteMapper;
    private final ProductMapper productMapper;

    public FavoriteService(FavoriteMapper favoriteMapper, ProductMapper productMapper) {
        this.favoriteMapper = favoriteMapper;
        this.productMapper = productMapper;
    }

    @Transactional
    public void add(Long userId, Long productId) {
        Product p = productMapper.selectById(productId);
        if (p == null) {
            throw new BusinessException(404, "商品不存在");
        }
        Favorite f = new Favorite();
        f.setUserId(userId);
        f.setProductId(productId);
        try {
            favoriteMapper.insert(f);
        } catch (DuplicateKeyException e) {
            return;
        }
        favoriteMapper.increaseCount(productId);
    }

    @Transactional
    public void remove(Long userId, Long productId) {
        int rows = favoriteMapper.delete(new LambdaQueryWrapper<Favorite>()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getProductId, productId));
        if (rows > 0) {
            favoriteMapper.decreaseCount(productId);
        }
    }

    public Page<Product> page(Long userId, int page, int size) {
        Page<Favorite> fp = favoriteMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<Favorite>().eq(Favorite::getUserId, userId)
                        .orderByDesc(Favorite::getCreatedAt));
        List<Long> ids = fp.getRecords().stream().map(Favorite::getProductId).toList();
        Page<Product> result = new Page<>(page, size, fp.getTotal());
        if (!ids.isEmpty()) {
            result.setRecords(productMapper.selectList(
                    new LambdaQueryWrapper<Product>().in(Product::getId, ids)));
        }
        return result;
    }
}
