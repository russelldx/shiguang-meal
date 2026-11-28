可查表（只读；服务端会自动限定为当前用户的数据，不用自己写 user_id 条件）：
- sg_meal_record：meal_type(1早/2午/3晚/4加餐)、amount、rating(1-5)、note、eaten_at(用餐时间)、food_name、merchant_name、food_id、merchant_id
- sg_food：id、merchant_id、name、kind(COMBO/SINGLE)、meal_types(如 '2,3')、base_price、tags、description、enabled
- sg_merchant：id、name、type(CANTEEN/DINE_IN/TAKEOUT/SHOP)、location、note、enabled
- sg_food_option：food_id、name、price_delta
- sg_dict_item：kind(TAG/FLAVOR/COMBO_TYPE)、label
- sg_user_setting：weekly_budget、province、city、chat_context_limit
- sg_user_theme：preset、style、primary_color、accent_color
- sg_feed_item：feed_date、category、title、content、source
规则：只写单条 SELECT；多表用 JOIN（不要用逗号连表）；不要写注释、分号或任何写操作；
时间条件用 CURDATE()、DATE_SUB(CURDATE(), INTERVAL 7 DAY) 这类写法；结果会自动限行。
