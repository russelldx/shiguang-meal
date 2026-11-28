package com.shiguang.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.agent.config.AgentProperties;
import com.shiguang.agent.guard.ChatGuard;
import com.shiguang.agent.llm.AiClient;
import com.shiguang.agent.memory.DbChatMemory;
import com.shiguang.agent.policy.AgentWritePermission;
import com.shiguang.agent.prompt.PromptCatalog;
import com.shiguang.agent.response.ChatChoices;
import com.shiguang.agent.routing.IntentRouter;
import com.shiguang.agent.skill.SkillRegistry;
import com.shiguang.agent.tool.AgentToolCatalog;
import com.shiguang.agent.tool.ToolBudget;
import com.shiguang.agent.tool.ToolContextKeys;
import com.shiguang.common.BizException;
import com.shiguang.common.CurrentUser;
import com.shiguang.common.ErrorCode;
import com.shiguang.domain.dto.ChatDtos;
import com.shiguang.domain.dto.RecommendDtos;
import com.shiguang.domain.entity.AgentRun;
import com.shiguang.domain.entity.ChatConversation;
import com.shiguang.domain.entity.ChatMessage;
import com.shiguang.mapper.AgentRunMapper;
import com.shiguang.mapper.ChatConversationMapper;
import com.shiguang.mapper.ChatMessageMapper;
import com.shiguang.service.AgentToolService;
import com.shiguang.service.ChatContextService;
import com.shiguang.service.ChatService;
import com.shiguang.service.RecommendService;
import com.shiguang.service.SearchService;
import com.shiguang.service.SettingService;
import com.shiguang.service.StatsService;
import com.shiguang.service.TasteAnalyst;
import com.shiguang.service.rule.MealTimeResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 聊天式推荐：意图路由 -> 工具/规则/大模型 -> 结构化回复。
 *
 * <p>每次运行都写入 sg_agent_run，记录命中的意图、匹配方式与耗时，
 * 方便以后按真实请求做路由调优。外部服务失败时给出可执行的兜底话术，
 * 不让用户面对一个空白气泡。</p>
 *
 * <p>会话按天分割：不带 conversationId 时优先复用今天的会话，没有才新建；
 * 历史会话保留 30 天，超过后不再续聊。上下文只带最近几轮原文和更早的摘要，
 * 避免长对话把提示词撑爆。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private static final int KEEP_DAYS = 30;
    private static final DateTimeFormatter NOW_TEXT = DateTimeFormatter.ofPattern("M月d日 HH:mm");
    /** 命中敏感信息的会话用一个中性标题，避免把原文写进会话列表。 */
    private static final String BLOCKED_TITLE = "敏感消息已拦截";
    /** 统计、排行、跨时间段对比这类问题，走会自己写只读 SQL 的通用聊天，而不是固定的周统计。 */
    private static final Pattern ANALYTIC_QUESTION = Pattern.compile(
            "平均|最贵|最便宜|排名|排行|对比|比较|上个月|上月|上周|去年|今年|哪天|哪一餐|哪家"
                    + "|多少种|几次|频率|趋势|分布|分别|统计");

    private final ChatConversationMapper conversationMapper;
    private final ChatMessageMapper messageMapper;
    private final AgentRunMapper runMapper;
    private final IntentRouter router;
    private final RecommendService recommendService;
    private final TasteAnalyst tasteAnalyst;
    private final StatsService statsService;
    private final SearchService searchService;
    private final AiClient aiClient;
    private final MealTimeResolver mealTimeResolver;
    private final DbChatMemory chatMemory;
    private final AgentToolCatalog toolCatalog;
    private final SettingService settingService;
    private final PromptCatalog promptCatalog;
    private final SkillRegistry skillRegistry;
    private final AgentProperties agentProperties;
    private final ChatGuard guard;

    @Override
    public ChatDtos.ChatReply chat(ChatDtos.ChatReq req) {
        return chat(req, null);
    }

    /**
     * @param blockedVerdict 过滤器判定的拦截类型；为空时服务层再自查一次，
     *                       保证绕过 Web 层直接调用也不会把危险输入交给模型
     */
    @Override
    public ChatDtos.ChatReply chat(ChatDtos.ChatReq req, String blockedVerdict) {
        long userId = CurrentUser.id();
        long started = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now();
        ChatGuard.Verdict verdict = guard.verdictOf(blockedVerdict);
        if (!verdict.blocked()) {
            verdict = guard.inspect(req.getMessage());
        }
        boolean sensitive = verdict == ChatGuard.Verdict.SENSITIVE;
        String userText = sensitive ? null : req.getMessage();
        MealTimeResolver.Decision meal = mealTimeResolver.resolve(userId, userText);
        if (req.getMealType() != null && req.getMealType() >= 1 && req.getMealType() <= 4) {
            meal = new MealTimeResolver.Decision(req.getMealType(),
                    "你手动选了" + RecommendService.mealTypeName(req.getMealType()));
        }
        ChatConversation conversation = resolveConversation(req.getConversationId(), userId,
                userText, now, Boolean.TRUE.equals(req.getNewSession()));
        ChatContextService.Context context = chatMemory.prepare(conversation.getId(),
                settingService.load(userId).getChatContextLimit());
        if (!sensitive) {
            saveMessage(conversation.getId(), "user", req.getMessage());
        }
        try {
            IntentRouter.Match match = router.match(userText);
            ChatDtos.ChatReply base;
            boolean success = true;
            String error = null;
            if (verdict.blocked()) {
                match = new IntentRouter.Match(null, "BLOCKED");
                base = new ChatDtos.ChatReply(conversation.getId(), "SAFE_REFUSAL", "边界说明",
                        guard.refusalFor(verdict), List.of(),
                        List.of("今天吃什么", "看看我的口味", "本周花了多少"), true, null);
            } else {
                match = preferToolPathForWrite(match, req.getMessage());
                try {
                    base = dispatch(match, req.getMessage(), userId, conversation.getId(), context, meal);
                } catch (BizException e) {
                    if (e.getCode() == ErrorCode.TOO_MANY_REQUESTS) {
                        throw e;
                    }
                    success = false;
                    error = e.getMessage();
                    base = fallbackReply(conversation.getId(), match, e.getMessage(),
                            RecommendService.mealTypeName(meal.getMealType()));
                } catch (Exception e) {
                    log.warn("聊天处理失败", e);
                    success = false;
                    error = e.getMessage();
                    base = fallbackReply(conversation.getId(), match, "服务开小差了",
                            RecommendService.mealTypeName(meal.getMealType()));
                }
            }
            ChatDtos.ChatReply reply = new ChatDtos.ChatReply(conversation.getId(),
                    base.getRouteCode(), base.getRouteName(), base.getAnswer(), base.getFoods(),
                    base.getSuggestions(), base.isFallback(),
                    RecommendService.mealTypeName(meal.getMealType()), context.note(), meal.getMealType());
            String safeAnswer = guard.sanitize(reply.getAnswer());
            if (!safeAnswer.equals(reply.getAnswer())) {
                log.warn("聊天回答命中安全护栏，已替换 user={}", userId);
                reply = new ChatDtos.ChatReply(reply.getConversationId(), "SAFE_REFUSAL", "边界说明",
                        safeAnswer, List.of(),
                        List.of("今天吃什么", "看看我的口味", "本周花了多少"), true,
                        reply.getMealLabel(), reply.getContextNote(), reply.getMealType());
            }
            ChatChoices.Result parsed = ChatChoices.parse(reply.getAnswer());
            if (!parsed.getChoices().isEmpty() || !parsed.getAnswer().equals(reply.getAnswer())) {
                reply = new ChatDtos.ChatReply(reply.getConversationId(), reply.getRouteCode(),
                        reply.getRouteName(), parsed.getAnswer(), reply.getFoods(),
                        parsed.getChoices().isEmpty() ? reply.getSuggestions() : parsed.getChoices(),
                        reply.isFallback(), reply.getMealLabel(), reply.getContextNote(), reply.getMealType());
            }

            saveMessage(conversation.getId(), "assistant", reply.getAnswer());
            String currentTitle = conversation.getTitle();
            boolean untitled = "新的对话".equals(currentTitle)
                    || !StringUtils.hasText(currentTitle);
            // 只被拦截过的会话保留中性标题；之后来了正常消息再补成真实标题。
            boolean retitle = sensitive ? untitled : untitled || BLOCKED_TITLE.equals(currentTitle);
            String title = sensitive ? BLOCKED_TITLE : shortTitle(req.getMessage());
            conversationMapper.update(null, Wrappers.<ChatConversation>lambdaUpdate()
                    .eq(ChatConversation::getId, conversation.getId())
                    .set(ChatConversation::getUpdatedAt, LocalDateTime.now())
                    .set(retitle, ChatConversation::getTitle, title));
            if (retitle) {
                conversation.setTitle(title);
            }
            recordRun(userId, conversation.getId(), match, userText,
                    System.currentTimeMillis() - started, success, error);
            return reply;
        } finally {
            chatMemory.release(conversation.getId());
        }
    }

    /** 只列最近 30 天的会话；更早的留在库里，但不再出现在续聊入口。 */
    @Override
    public List<ChatDtos.ConversationVo> conversations() {
        long userId = CurrentUser.id();
        LocalDateTime from = LocalDateTime.now().minusDays(KEEP_DAYS);
        return conversationMapper.selectList(Wrappers.<ChatConversation>lambdaQuery()
                        .eq(ChatConversation::getUserId, userId)
                        .ge(ChatConversation::getCreatedAt, from)
                        .orderByDesc(ChatConversation::getUpdatedAt)
                        .last("LIMIT 50"))
                .stream()
                .map(c -> new ChatDtos.ConversationVo(c.getId(), c.getTitle(),
                        c.getCreatedAt(), c.getUpdatedAt()))
                .toList();
    }

    @Override
    public List<ChatDtos.MessageVo> messages(Long conversationId) {
        ChatConversation conversation = requireOwned(conversationId);
        return messageMapper.selectList(Wrappers.<ChatMessage>lambdaQuery()
                        .eq(ChatMessage::getConversationId, conversation.getId())
                        .orderByAsc(ChatMessage::getId))
                .stream()
                .map(m -> new ChatDtos.MessageVo(m.getId(), m.getRole(), m.getContent(), m.getCreatedAt()))
                .toList();
    }

    // ---------- 分发 ----------

    /**
     * 关键词路由容易把写库请求带到推荐或帮助页（例如“烤冷面”里的“冷”命中天气）。
     * 这句话只要在要求新增、修改或删除，就改走带写工具的通用聊天。
     */
    private IntentRouter.Match preferToolPathForWrite(IntentRouter.Match match, String message) {
        if (!AgentToolService.hasAnyWriteIntent(message)) {
            return match;
        }
        if (match.getRoute() == null || "CHAT".equals(match.getRoute().getAction())) {
            return match;
        }
        return new IntentRouter.Match(null, "WRITE_INTENT");
    }

    private ChatDtos.ChatReply dispatch(IntentRouter.Match match, String message, long userId,
                                        long conversationId,
                                        ChatContextService.Context context,
                                        MealTimeResolver.Decision meal) {
        String code = match.getRoute() == null ? "SMALL_TALK" : match.getRoute().getRouteCode();
        String name = match.getRoute() == null ? "日常闲聊" : match.getRoute().getRouteName();
        String prompt = match.getRoute() == null
                ? promptCatalog.get("chat-default") : match.getRoute().getPromptTemplate();
        if (aiClient.available() && ANALYTIC_QUESTION.matcher(message).find()) {
            return chatReply("DATA_QUERY", "数据助手",
                    promptCatalog.get("chat-data"), message, userId, conversationId, context, meal);
        }
        return switch (code) {
            case "EAT_RECOMMEND" -> aiRecommendReply(code, name, message, meal);
            case "RANDOM_PICK" -> randomReply(code, name, meal);
            case "TASTE_PROFILE" -> tasteReply(code, name);
            case "SPEND_STATS" -> statsReply(code, name);
            case "WEATHER_EAT" -> weatherReply(code, name, message, meal);
            case "WEB_SEARCH" -> searchReply(code, name, prompt, message);
            case "RECORD_HELP", "THEME_HELP" -> helpReply(code, name, prompt);
            default -> chatReply(code, name, prompt, message, userId, conversationId, context, meal);
        };
    }

    private ChatDtos.ChatReply aiRecommendReply(String code, String name, String message,
                                                MealTimeResolver.Decision meal) {
        RecommendDtos.AiRecommendVo result = recommendService.aiRecommend(
                new RecommendDtos.AiRecommendReq(meal.getMealType(), message, null));
        StringBuilder answer = new StringBuilder(result.getSummary());
        for (RecommendDtos.FoodCard card : result.getItems()) {
            answer.append("\n· ").append(card.getName());
            if (StringUtils.hasText(card.getMerchantName())) {
                answer.append("（").append(card.getMerchantName()).append("）");
            }
            if (card.getPrice() != null) {
                answer.append(" 约 ").append(recommendService.priceText(card.getPrice()));
            }
            answer.append("，").append(card.getReason());
        }
        return new ChatDtos.ChatReply(null, code, name, answer.toString(), result.getItems(),
                List.of("换一个", "看看我的口味", "本周花了多少"), result.isFallback(), null);
    }

    private ChatDtos.ChatReply randomReply(String code, String name, MealTimeResolver.Decision meal) {
        RecommendDtos.RandomVo result = recommendService.random(meal.getMealType());
        if (result.getPick() == null) {
            return new ChatDtos.ChatReply(null, code, name, result.getTip(), List.of(),
                    List.of("怎么添加菜品"), false, null);
        }
        RecommendDtos.FoodCard pick = result.getPick();
        String answer = "就吃「" + pick.getName() + "」吧"
                + (StringUtils.hasText(pick.getMerchantName()) ? "，在" + pick.getMerchantName() : "")
                + (pick.getPrice() != null ? "，" + recommendService.priceText(pick.getPrice()) : "")
                + "。" + pick.getReason();
        List<RecommendDtos.FoodCard> cards = new ArrayList<>();
        cards.add(pick);
        cards.addAll(result.getAlternatives());
        return new ChatDtos.ChatReply(null, code, name, answer, cards,
                List.of("再换一个", "推荐点别的", "本周花了多少"), false, null);
    }

    private ChatDtos.ChatReply tasteReply(String code, String name) {
        RecommendDtos.TasteProfileVo profile = tasteAnalyst.profile(CurrentUser.id());
        return new ChatDtos.ChatReply(null, code, name, profile.getSummary(), List.of(),
                List.of("推荐点不一样的", "本周花了多少"), false, null);
    }

    private ChatDtos.ChatReply statsReply(String code, String name) {
        var stats = statsService.stats("week", null, null);
        var overview = stats.getOverview();
        StringBuilder answer = new StringBuilder();
        answer.append("本周（").append(overview.getFrom()).append(" 至 ").append(overview.getTo())
                .append("）记录了 ").append(overview.getMealCount()).append(" 次，共花 ")
                .append(overview.getAmount()).append(" 元");
        if (overview.getWeeklyBudget() != null && overview.getBudgetPercent() != null) {
            answer.append("，预算 ").append(overview.getWeeklyBudget()).append(" 元，已用 ")
                    .append(overview.getBudgetPercent()).append("%");
        }
        answer.append("。");
        if (!stats.getMerchants().isEmpty()) {
            answer.append("最常去 ").append(stats.getMerchants().get(0).getName()).append("。");
        }
        return new ChatDtos.ChatReply(null, code, name, answer.toString(), List.of(),
                List.of("推荐点省钱的", "看看每日数据"), false, null);
    }

    private ChatDtos.ChatReply weatherReply(String code, String name, String message,
                                            MealTimeResolver.Decision meal) {
        RecommendDtos.AiRecommendVo result = recommendService.aiRecommend(
                new RecommendDtos.AiRecommendReq(meal.getMealType(), message, null));
        StringBuilder answer = new StringBuilder(result.getSummary());
        for (RecommendDtos.FoodCard card : result.getItems()) {
            answer.append("\n· ").append(card.getName()).append("，").append(card.getReason());
        }
        return new ChatDtos.ChatReply(null, code, name, answer.toString(), result.getItems(),
                List.of("换一个", "看看天气", "本周花了多少"), result.isFallback(), null);
    }

    private ChatDtos.ChatReply searchReply(String code, String name, String prompt, String message) {
        List<SearchService.Hit> hits = searchService.search(message);
        List<String> lines = hits.stream()
                .limit(3)
                .map(h -> "· " + h.getTitle() + (StringUtils.hasText(h.getDescription())
                        ? "：" + trim(h.getDescription(), 60) : ""))
                .toList();
        if (lines.isEmpty()) {
            RecommendDtos.RandomVo random = recommendService.random(recommendService.currentMealType());
            String answer = "暂时没搜到合适的库外结果，不如从你记录过的里面挑一个。"
                    + (random.getPick() == null ? "" : "推荐「" + random.getPick().getName() + "」。");
            return new ChatDtos.ChatReply(null, code, name, answer,
                    random.getPick() == null ? List.of() : List.of(random.getPick()),
                    List.of("看看最近吃的", "本周花了多少"), true, null);
        }
        String context = String.join("\n", lines);
        if (!aiClient.available()) {
            return new ChatDtos.ChatReply(null, code, name,
                    "搜到这些，供你参考：\n" + context, List.of(),
                    List.of("推荐点库内的", "本周花了多少"), false, null);
        }
        String system = prompt + "\n" + promptCatalog.get("chat-search")
                + "\n\n" + skillRegistry.compose();
        String answer = aiClient.ask(CurrentUser.id(), system,
                "用户问题：" + message + "\n搜索结果：\n" + context);
        return new ChatDtos.ChatReply(null, code, name, answer, List.of(),
                List.of("看看最近吃的", "本周花了多少"), false, null);
    }

    private ChatDtos.ChatReply helpReply(String code, String name, String prompt) {
        return new ChatDtos.ChatReply(null, code, name,
                StringUtils.hasText(prompt) ? prompt : "可以在底部“记录”页添加一餐。",
                List.of(), List.of("今天吃什么", "看看我的口味"), false, null);
    }

    /**
     * 通用聊天：工具交给 Spring AI 的工具循环，历史消息交给记忆顾问，模型按需调用。
     *
     * <p>工具清单按写权限裁剪；模型通过原生函数调用发起请求，结果由框架回填并继续推理，
     * 不需要自己解析模型输出。预算用完时工具返回固定说明，模型据此收尾。</p>
     */
    private ChatDtos.ChatReply chatReply(String code, String name, String prompt,
                                         String message, long userId, long conversationId,
                                         ChatContextService.Context context,
                                         MealTimeResolver.Decision meal) {
        if (!aiClient.available()) {
            return new ChatDtos.ChatReply(null, code, name,
                    "我在。可以问我“今天吃什么”“最近口味怎么样”“本周花了多少”。",
                    List.of(), List.of("今天吃什么", "看看我的口味", "本周花了多少"), true, null);
        }
        RecommendDtos.TasteProfileVo profile = tasteAnalyst.profile(userId);
        String system = chatSystem(prompt, code, message, meal, profile, context.getBrief());
        String user = "用户说：" + message;
        AgentWritePermission permission = AgentWritePermission.of(settingService.load(userId));
        List<ToolCallback> tools = toolCatalog.forPermission(permission);
        Map<String, Object> toolContext = new HashMap<>();
        toolContext.put(ToolContextKeys.USER_ID, userId);
        toolContext.put(ToolContextKeys.USER_MESSAGE, message == null ? "" : message);
        toolContext.put(ToolContextKeys.BUDGET, new ToolBudget(agentProperties.getMaxToolCalls()));
        String answer = aiClient.ask(userId, system, user, tools, toolContext, conversationId);
        return new ChatDtos.ChatReply(null, code, name, answer, List.of(),
                List.of("今天吃什么", "看看我的口味", "本周花了多少"), false, null);
    }

    /** 系统提示词：角色 + 共用规则 + 命中的技能 + 只读表结构。 */
    private String chatSystem(String rolePrompt, String code, String message,
                              MealTimeResolver.Decision meal, RecommendDtos.TasteProfileVo profile,
                              String brief) {
        Map<String, String> variables = new HashMap<>();
        variables.put("now", LocalDateTime.now().format(NOW_TEXT));
        variables.put("mealLabel", RecommendService.mealTypeName(meal.getMealType()));
        variables.put("mealReason", meal.getReason());
        variables.put("taste", profile == null || profile.getSummary() == null ? "" : profile.getSummary());
        variables.put("brief", StringUtils.hasText(brief) ? "更早的聊天摘要：" + brief : "");
        StringBuilder system = new StringBuilder();
        if (StringUtils.hasText(rolePrompt)) {
            system.append(rolePrompt.trim()).append("\n\n");
        }
        system.append(promptCatalog.render("chat-rules", variables));
        String skills = skillRegistry.compose(code,
                AgentToolService.hasAnyWriteIntent(message) ? "WRITE_INTENT" : null);
        if (StringUtils.hasText(skills)) {
            system.append("\n\n").append(skills);
        }
        system.append("\n\n").append(promptCatalog.get("sql-schema"));
        return system.toString();
    }

    // ---------- 会话与日志 ----------

    /**
     * 不带 id 时复用今天的会话，保证“每天自动开新会话”；带 id 时校验归属与 30 天期限。
     */
    private ChatConversation resolveConversation(Long id, long userId, String message,
                                                 LocalDateTime now, boolean newSession) {
        if (id != null) {
            return requireOwned(id);
        }
        if (!newSession) {
            ChatConversation today = conversationMapper.selectOne(Wrappers.<ChatConversation>lambdaQuery()
                    .eq(ChatConversation::getUserId, userId)
                    .ge(ChatConversation::getCreatedAt, LocalDate.now().atStartOfDay())
                    .orderByDesc(ChatConversation::getId)
                    .last("LIMIT 1"));
            if (today != null) {
                return today;
            }
        }
        ChatConversation conversation = new ChatConversation();
        conversation.setUserId(userId);
        conversation.setTitle(shortTitle(message));
        conversationMapper.insert(conversation);
        return conversation;
    }

    private ChatConversation requireOwned(Long id) {
        ChatConversation conversation = conversationMapper.selectById(id);
        if (conversation == null || !conversation.getUserId().equals(CurrentUser.id())) {
            throw BizException.notFound("对话不存在");
        }
        if (conversation.getCreatedAt() != null
                && conversation.getCreatedAt().isBefore(LocalDateTime.now().minusDays(KEEP_DAYS))) {
            throw new BizException("这个对话已经超过 " + KEEP_DAYS + " 天，开个新的吧");
        }
        return conversation;
    }

    private void saveMessage(Long conversationId, String role, String content) {
        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setRole(role);
        message.setContent(content);
        messageMapper.insert(message);
    }

    private void recordRun(long userId, Long conversationId, IntentRouter.Match match,
                           String message, long latency, boolean success, String error) {
        try {
            AgentRun run = new AgentRun();
            run.setUserId(userId);
            run.setConversationId(conversationId);
            run.setRouteCode(match.getRoute() == null ? null : match.getRoute().getRouteCode());
            run.setMatchedBy(match.getMatchedBy());
            run.setMessage(trim(message, 400));
            run.setLatencyMs((int) latency);
            run.setSuccess(success ? 1 : 0);
            run.setErrorMsg(trim(error, 250));
            runMapper.insert(run);
        } catch (Exception e) {
            log.warn("写入智能体运行日志失败: {}", e.getMessage());
        }
    }

    private ChatDtos.ChatReply fallbackReply(Long conversationId, IntentRouter.Match match,
                                             String reason, String mealLabel) {
        String code = match.getRoute() == null ? "FALLBACK" : match.getRoute().getRouteCode();
        String name = match.getRoute() == null ? "兜底" : match.getRoute().getRouteName();
        return new ChatDtos.ChatReply(conversationId, code, name,
                "刚刚没处理顺畅（" + reason + "）。你可以换个说法，或者直接点下面的问题。",
                List.of(), List.of("今天吃什么", "随便来一个", "本周花了多少"), true, mealLabel);
    }

    private String shortTitle(String message) {
        String trimmed = message == null ? "" : message.trim();
        return trimmed.length() <= 18 ? trimmed : trimmed.substring(0, 18);
    }

    private String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }
}
