package com.shiguang.agent.routing;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.domain.entity.IntentRoute;
import com.shiguang.mapper.IntentRouteMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 意图路由：数据库表 sg_intent_route 提前定义用户意图与处理动作。
 *
 * <p>先按优先级做关键词匹配（可预期、无成本），都没命中再交给通用聊天兜底。
 * 路由表可在线维护，新增意图不需要改代码。</p>
 */
@Service
@RequiredArgsConstructor
public class IntentRouter {

    private final IntentRouteMapper routeMapper;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Match {

        private IntentRoute route;
        private String matchedBy;
    }

    public Match match(String message) {
        List<IntentRoute> routes = routeMapper.selectList(Wrappers.<IntentRoute>lambdaQuery()
                .eq(IntentRoute::getEnabled, 1)
                .orderByDesc(IntentRoute::getPriority));
        String text = message == null ? "" : message.trim();
        for (IntentRoute route : routes) {
            if (!StringUtils.hasText(route.getKeywords())) {
                continue;
            }
            for (String keyword : route.getKeywords().split(",")) {
                String k = keyword.trim();
                // 单个汉字太容易误伤（“冷”会命中“烤冷面”），只认两个字符以上的关键词。
                if (k.length() >= 2 && text.contains(k)) {
                    return new Match(route, "KEYWORD");
                }
            }
        }
        IntentRoute fallback = routes.stream()
                .filter(r -> "SMALL_TALK".equals(r.getRouteCode()))
                .findFirst()
                .orElse(routes.isEmpty() ? null : routes.get(routes.size() - 1));
        return new Match(fallback, "FALLBACK");
    }
}
