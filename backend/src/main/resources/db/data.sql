-- 基础数据：系统商户、菜品、选项、字典、意图路由。
-- 商户用「地点 + 具体商户」两段表达：location 是地点（食堂楼层、北门），
-- name 是档口或店名；食堂里没有单独店名时，name 直接用地点名，location 留空。
-- 系统目录以本文件为准：每次启动先清掉 owner_id = 0 的旧记录再插入，
-- 这样改了初始数据重启即可生效；用户自建（owner_id > 0）的数据不受影响。
-- 注意：系统菜品 ID 一旦调整，历史记录里的 food_id 需另行迁移，尽量保持 ID 稳定。
DELETE FROM sg_food_option WHERE food_id IN (SELECT id FROM sg_food WHERE owner_id = 0);
DELETE FROM sg_food WHERE owner_id = 0;
DELETE FROM sg_merchant WHERE owner_id = 0;

INSERT IGNORE INTO sg_merchant (id, owner_id, name, type, location, note) VALUES
(1, 0, '二食堂一楼', 'CANTEEN', NULL, '早餐与自选窗口'),
(2, 0, '基本保障区', 'CANTEEN', '二食堂一楼', '基本保障区快餐窗口'),
(3, 0, '三食堂一楼', 'CANTEEN', NULL, '汉堡与自选窗口'),
(4, 0, '米香香', 'CANTEEN', '三食堂二楼', '快餐窗口'),
(5, 0, '时光窗口', 'CANTEEN', '三食堂三楼', '快餐窗口'),
(6, 0, '狼牙土豆店', 'SHOP', '北门', NULL),
(7, 0, '酱香饼店', 'SHOP', '北门', NULL),
(8, 0, '炸鸡店', 'SHOP', '北门', NULL);

-- 价格：区间价的套餐在 description 里写明区间，base_price 取区间中值，记录时可再改。
INSERT IGNORE INTO sg_food (id, merchant_id, owner_id, name, kind, meal_types, base_price, tags, description) VALUES
(1, 1, 0, '鸡蛋+芽菜包', 'COMBO', '1', 2.40, '早餐,套餐', '鸡蛋 0.9 元 + 芽菜包 1.5 元'),
(2, 1, 0, '干锅鸡', 'SINGLE', '2,3', 12.00, '川味,下饭', '现炒干锅，可加辣'),
(3, 1, 0, '干锅五花肉', 'SINGLE', '2,3', 16.00, '川味,下饭', '肥瘦相间，配米饭'),
(4, 1, 0, '香菇肉片', 'SINGLE', '2,3', 9.00, '家常,清淡', '香菇滑肉片'),
(5, 2, 0, '基本保障区快餐', 'COMBO', '2,3', 8.00, '家常,下饭', '7—9 元，按荤素搭配浮动'),
(6, 3, 0, '汉堡套餐', 'COMBO', '2,3,4', 15.00, '快餐,西式', '10—20 元，按单双层与加料浮动'),
(7, 3, 0, '自选', 'COMBO', '2,3', 14.00, '家常,自选', '8—20 元，按荤素与份量浮动'),
(8, 4, 0, '米香香快餐', 'COMBO', '2,3', 11.00, '家常,快餐', '8—14 元，按荤素搭配浮动'),
(9, 5, 0, '时光窗口快餐', 'COMBO', '2,3', 10.00, '家常,快餐', '8—12 元，按当日菜品浮动');

INSERT IGNORE INTO sg_food_option (id, food_id, kind, name, price_delta, sort_no) VALUES
(1, 2, 'FLAVOR', '微辣', 0.00, 1),
(2, 2, 'FLAVOR', '中辣', 0.00, 2),
(3, 2, 'FLAVOR', '特辣', 0.00, 3),
(4, 3, 'FLAVOR', '微辣', 0.00, 1),
(5, 3, 'FLAVOR', '中辣', 0.00, 2),
(6, 6, 'FLAVOR', '原味', 0.00, 1),
(7, 6, 'FLAVOR', '香辣', 0.00, 2);

INSERT IGNORE INTO sg_dict_item (id, owner_id, kind, label, sort_no) VALUES
(1, 0, 'TAG', '家常', 1),
(2, 0, 'TAG', '清淡', 2),
(3, 0, 'TAG', '重口', 3),
(4, 0, 'TAG', '素食', 4),
(5, 0, 'TAG', '低卡', 5),
(6, 0, 'TAG', '烧烤', 6),
(7, 0, 'TAG', '汤面', 7),
(8, 0, 'TAG', '下饭', 8),
(9, 0, 'TAG', '早餐', 9),
(10, 0, 'TAG', '轻食', 10),
(11, 0, 'TAG', '川味', 11),
(12, 0, 'TAG', '广式', 12),
(13, 0, 'FLAVOR', '微辣', 1),
(14, 0, 'FLAVOR', '中辣', 2),
(15, 0, 'FLAVOR', '特辣', 3),
(16, 0, 'FLAVOR', '清汤', 4),
(17, 0, 'FLAVOR', '红油', 5),
(18, 0, 'FLAVOR', '原味', 6),
(19, 0, 'FLAVOR', '蒜香', 7),
(20, 0, 'COMBO_TYPE', '盖饭', 1),
(21, 0, 'COMBO_TYPE', '套餐', 2),
(22, 0, 'COMBO_TYPE', '自选', 3),
(23, 0, 'COMBO_TYPE', '小吃组合', 4);

INSERT IGNORE INTO sg_intent_route
(id, route_code, route_name, match_type, keywords, action, tools, prompt_template, priority) VALUES
(1, 'EAT_RECOMMEND', '今天吃什么', 'KEYWORD', '吃什么,推荐,想吃,来点,纠结,午饭,晚饭,早饭', 'AI_RECOMMEND', 'foods,recent,weather,clusters', '你是懂中国胃的吃饭搭子。结合用户历史和天气，从候选菜品中推荐 3 个，说明理由，不要编造价格。', 100),
(2, 'RANDOM_PICK', '随便来一个', 'KEYWORD', '随便,都行,换一个,随机,不知道', 'RANDOM', '', '从候选菜品里随机挑一个，用一句话说明为什么适合现在。', 90),
(3, 'TASTE_PROFILE', '口味画像', 'KEYWORD', '最近吃,口味,爱吃,偏好,画像,总吃', 'CLUSTER', 'recent,clusters', '总结用户最近的口味聚类，指出最常吃的类型和可以换换口味的建议。', 80),
(4, 'SPEND_STATS', '花费统计', 'KEYWORD', '花了,花费,多少钱,预算,统计,开销,账单', 'STATS', '', '根据统计结果回答用户，不要编造数字。', 95),
(5, 'WEATHER_EAT', '天气搭配', 'KEYWORD', '天气,热,冷,下雨,降温,升温,潮湿', 'AI_RECOMMEND', 'weather,foods,recent', '结合当前天气推荐适合的餐品，热天清爽、冷天暖胃。', 70),
(6, 'WEB_SEARCH', '探店与可获取', 'KEYWORD', '附近,探店,有什么好吃,新店,外卖,能吃什么', 'AI_RECOMMEND', 'search,foods,weather', '可以用联网搜索补充当季或附近吃食，但优先推荐已录入菜品；库外信息要标注“可尝试”。', 60),
(7, 'RECORD_HELP', '记录帮助', 'KEYWORD', '怎么记,添加记录,录入,记一笔,修改记录', 'HELP', '', '说明记录入口：底部“记录”页右下角加号，可先选商户和菜品，再选口味与组合。', 50),
(8, 'THEME_HELP', '主题帮助', 'KEYWORD', '主题,背景,颜色,样式,换肤', 'HELP', '', '说明主题入口：我的页 -> 主题与外观，可选预设、颜色、样式和背景图。', 50),
(9, 'SMALL_TALK', '日常闲聊', 'KEYWORD', '你好,谢谢,在吗,你是谁,早上好,晚上好', 'CHAT', '', '你是“食光”的吃饭搭子，语气自然、简短，不要主动推销。', 10);
