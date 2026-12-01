package com.zzy.campustrade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzy.campustrade.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 原子扣减库存并置为「已预订」。
     * 把「判断库存」和「扣减」放在同一条 UPDATE 里，由 InnoDB 行锁保证原子性，
     * 并发下单时只有一条能返回 1，其余返回 0，从根上避免超卖。
     */
    @Update("UPDATE t_product SET status = IF(stock = 1, 1, 0), stock = stock - 1, version = version + 1 "
            + "WHERE id = #{productId} AND stock > 0 AND status = 0")
    int reserveStock(@Param("productId") Long productId);

    /** 取消订单时归还库存。 */
    @Update("UPDATE t_product SET stock = stock + 1, status = 0, version = version + 1 "
            + "WHERE id = #{productId} AND status = 1")
    int releaseStock(@Param("productId") Long productId);

    /**
     * 幂等重放时撤销本次占用的库存。
     * 库存大于 1 时 status 未被改成已预订，releaseStock 匹配不上，这里单独回滚。
     */
    @Update("UPDATE t_product SET stock = stock + 1, "
            + "status = IF(status = 1, 0, status), version = version + 1 "
            + "WHERE id = #{productId}")
    int undoReservation(@Param("productId") Long productId);

    /** 交易完成，商品置为已售。 */
    @Update("UPDATE t_product SET status = 2, version = version + 1 "
            + "WHERE id = #{productId} AND status = 1")
    int markSold(@Param("productId") Long productId);

    /** 浏览量自增，不参与乐观锁 */
    @Update("UPDATE t_product SET view_count = view_count + 1 WHERE id = #{productId}")
    int increaseView(@Param("productId") Long productId);
}
