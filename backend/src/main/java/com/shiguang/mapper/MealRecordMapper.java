package com.shiguang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.dto.StatsDtos;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用餐记录 Mapper：除了通用 CRUD，还承载统计聚合查询。
 * 所有自定义 SQL 都显式带 {@code deleted = 0}，不依赖逻辑删除插件拼接。
 */
@Mapper
public interface MealRecordMapper extends BaseMapper<MealRecord> {

    @Select("""
            SELECT COALESCE(SUM(amount), 0) FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            """)
    BigDecimal sumAmount(@Param("userId") Long userId,
                         @Param("start") LocalDateTime start,
                         @Param("end") LocalDateTime end);

    @Select("""
            SELECT COUNT(*) FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            """)
    long countMeals(@Param("userId") Long userId,
                    @Param("start") LocalDateTime start,
                    @Param("end") LocalDateTime end);

    @Select("""
            SELECT DATE(eaten_at) AS day, COUNT(*) AS meal_count, SUM(amount) AS amount
            FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            GROUP BY DATE(eaten_at)
            ORDER BY day
            """)
    List<StatsDtos.DailyRow> selectDaily(@Param("userId") Long userId,
                                         @Param("start") LocalDateTime start,
                                         @Param("end") LocalDateTime end);

    @Select("""
            SELECT merchant_name AS name, COUNT(*) AS meal_count, SUM(amount) AS amount
            FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            GROUP BY merchant_name
            ORDER BY meal_count DESC, amount DESC
            LIMIT #{limit}
            """)
    List<StatsDtos.RankRow> selectMerchantRank(@Param("userId") Long userId,
                                               @Param("start") LocalDateTime start,
                                               @Param("end") LocalDateTime end,
                                               @Param("limit") int limit);

    @Select("""
            SELECT meal_type AS type, COUNT(*) AS meal_count
            FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            GROUP BY meal_type
            ORDER BY meal_type
            """)
    List<StatsDtos.MealTypeRow> selectMealTypeDist(@Param("userId") Long userId,
                                                   @Param("start") LocalDateTime start,
                                                   @Param("end") LocalDateTime end);

    @Select("""
            SELECT food_name AS name, COUNT(*) AS meal_count, SUM(amount) AS amount
            FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            GROUP BY food_name
            ORDER BY meal_count DESC, amount DESC
            LIMIT #{limit}
            """)
    List<StatsDtos.RankRow> selectTopFoods(@Param("userId") Long userId,
                                           @Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end,
                                           @Param("limit") int limit);

    /** 最近一次吃某道菜的时间，用于推荐时提示“多久没吃”。 */
    @Select("""
            SELECT MAX(eaten_at) FROM sg_meal_record
            WHERE user_id = #{userId} AND food_id = #{foodId} AND deleted = 0
            """)
    LocalDateTime selectLastEaten(@Param("userId") Long userId,
                                 @Param("foodId") Long foodId);

    /** 指定餐次的最近记录，供“最近吃过”列表与聚类分析使用。 */
    @Select("""
            SELECT * FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0 AND meal_type = #{mealType}
            ORDER BY eaten_at DESC
            LIMIT #{limit}
            """)
    List<MealRecord> selectRecentByMealType(@Param("userId") Long userId,
                                            @Param("mealType") Integer mealType,
                                            @Param("limit") int limit);

    /** 按日期范围列出记录，用于导出与日报。 */
    @Select("""
            SELECT * FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
              AND eaten_at >= #{start} AND eaten_at < #{end}
            ORDER BY eaten_at DESC
            """)
    List<MealRecord> selectRange(@Param("userId") Long userId,
                                 @Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end);

    /** 全站本周记录次数榜，用于 Redis ZSET 重建。 */
    @Select("""
            SELECT user_id AS userId, COUNT(*) AS mealCount
            FROM sg_meal_record
            WHERE deleted = 0 AND eaten_at >= #{start} AND eaten_at < #{end}
            GROUP BY user_id
            ORDER BY mealCount DESC
            LIMIT #{limit}
            """)
    List<StatsDtos.RankUserRow> selectWeekRank(@Param("start") LocalDateTime start,
                                               @Param("end") LocalDateTime end,
                                               @Param("limit") int limit);

    /** 数据保留期的边界：返回该用户最早一条记录日期。 */
    @Select("""
            SELECT MIN(DATE(eaten_at)) FROM sg_meal_record
            WHERE user_id = #{userId} AND deleted = 0
            """)
    LocalDate selectEarliestDay(@Param("userId") Long userId);
}
