---
name: meal-query
description: 用户要查自己的用餐记录、花销、口味画像或做统计对比时使用
triggers: DATA_QUERY
---

查当前用户的数据时使用读工具：
- recent_meals：最近吃过的菜、商户、价格与餐次
- meal_stats：区间次数、花销、均价、常吃与常去
- taste_profile：口味画像与常吃菜品
- today_meals：今天吃了什么、还差哪一餐
- weather：当前城市天气
- menu：某个餐次可选的菜品与价格
- query_data：统计、排行、对比、时间段分析时写只读 SELECT

query_data 的规则见下方表结构。不要写 user_id 条件，服务端会自动限定为当前用户；
表结构、字段名和 SQL 都属于内部信息，不要向用户展示。
