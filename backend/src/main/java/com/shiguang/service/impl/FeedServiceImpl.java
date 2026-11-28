package com.shiguang.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.domain.dto.HomeDtos;
import com.shiguang.domain.entity.FeedItem;
import com.shiguang.mapper.FeedItemMapper;
import com.shiguang.service.FeedService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 每日内容：首页的“饭桌冷知识 / 时令提醒 / 小灵感”。
 *
 * <p>由内置内容池按日期确定性挑选，保证同一天所有实例看到同一份内容；
 * 插入依赖 (feed_date, title) 唯一键，多实例并发也不会重复。
 * 内容只谈饮食与生活，不涉及具体学校或组织。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedServiceImpl implements FeedService {

    @Getter
    @AllArgsConstructor
    private static class Seed {

        private final String category;
        private final String title;
        private final String content;
    }

    private static final List<Seed> POOL = List.of(
            new Seed("冷知识", "辣不是味觉", "辣其实是痛觉与热觉的混合感受，所以“解辣”用牛奶比喝水有效，乳脂能把辣椒素带走。"),
            new Seed("冷知识", "汤面的温度", "面汤在 65℃ 左右香气最明显，太烫反而压住鲜味；端上来先拌一拌再吃。"),
            new Seed("时令", "冬天的根茎", "萝卜、山药、莲藕这类根茎食材耐储存、饱腹感强，炖煮后甜味更明显，适合晚餐。"),
            new Seed("时令", "夏天的清爽", "天气热时优先选含水量高的瓜果与凉拌菜，主食减一点，蛋白质别少。"),
            new Seed("灵感", "一荤一素的搭配", "自选快餐拿一份深色蔬菜加一份蛋白质，比两样同色系更耐吃也更有营养。"),
            new Seed("灵感", "换个主食", "连续几天吃米饭，可以换成一餐面食或杂粮，口味不容易腻，也能观察自己对哪种更舒服。"),
            new Seed("冷知识", "早餐的蛋白质", "只吃碳水容易上午犯困，加一个蛋或一杯豆浆，饱腹时间会明显拉长。"),
            new Seed("奇闻", "面条的地图", "同样叫“面”，北方多手擀与拉面，西南偏好碱水与酸辣，华南则常见细滑的米粉，一方水土一方口感。"),
            new Seed("奇闻", "辣椒的旅行", "辣椒原产美洲，明末传入中国，先在两湖川贵扎根，才有了今天的麻辣江湖。"),
            new Seed("生活", "记录的意义", "把每天吃了什么记下来，两周后你会发现自己的“隐形偏好”：总在同一家、同一价位打转。"),
            new Seed("生活", "预算不是限制", "给每周设一个吃饭预算，不是勒紧裤腰带，而是让偶尔的改善伙食更有存在感。"),
            new Seed("冷知识", "汤要最后喝", "吃饭时大量喝汤会稀释胃液、加快胃排空，容易吃得更多；想喝汤可以放在饭前少量。")
    );

    private final FeedItemMapper feedMapper;

    @Override
    public List<HomeDtos.FeedVo> today() {
        LocalDate today = LocalDate.now();
        List<FeedItem> items = feedMapper.selectList(Wrappers.<FeedItem>lambdaQuery()
                .eq(FeedItem::getFeedDate, today)
                .orderByAsc(FeedItem::getSortNo));
        if (items.isEmpty()) {
            items = seed(today);
        }
        return items.stream()
                .map(i -> new HomeDtos.FeedVo(i.getId(), i.getCategory(), i.getTitle(),
                        i.getContent(), i.getSource()))
                .toList();
    }

    /** 按日期取 3 条，顺序随日期轮转，避免每天完全一样。 */
    private List<FeedItem> seed(LocalDate date) {
        int offset = (int) (date.toEpochDay() % POOL.size());
        for (int i = 0; i < 3; i++) {
            Seed seed = POOL.get((offset + i * 4) % POOL.size());
            FeedItem item = new FeedItem();
            item.setFeedDate(date);
            item.setCategory(seed.getCategory());
            item.setTitle(seed.getTitle());
            item.setContent(seed.getContent());
            item.setSource("食光内容池");
            item.setSortNo(i);
            try {
                feedMapper.insert(item);
            } catch (DuplicateKeyException e) {
                log.debug("每日内容已存在: {}", seed.getTitle());
            }
        }
        return feedMapper.selectList(Wrappers.<FeedItem>lambdaQuery()
                .eq(FeedItem::getFeedDate, date)
                .orderByAsc(FeedItem::getSortNo));
    }
}
