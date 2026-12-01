package com.zzy.campustrade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zzy.campustrade.entity.Favorite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface FavoriteMapper extends BaseMapper<Favorite> {

    @Update("UPDATE t_product SET favorite_count = favorite_count + 1 WHERE id = #{productId}")
    int increaseCount(@Param("productId") Long productId);

    @Update("UPDATE t_product SET favorite_count = GREATEST(favorite_count - 1, 0) WHERE id = #{productId}")
    int decreaseCount(@Param("productId") Long productId);
}
