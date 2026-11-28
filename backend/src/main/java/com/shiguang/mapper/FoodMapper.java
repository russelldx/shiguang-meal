package com.shiguang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shiguang.domain.entity.Food;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface FoodMapper extends BaseMapper<Food> {

    @Select("SELECT * FROM sg_food WHERE deleted = 0 AND enabled = 1 "
            + "AND FIND_IN_SET(#{mealType}, meal_types) ORDER BY id")
    List<Food> selectByMealType(@Param("mealType") int mealType);
}
