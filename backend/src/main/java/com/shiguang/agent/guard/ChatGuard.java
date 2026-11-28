package com.shiguang.agent.guard;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * 聊天安全护栏：负责识别“敏感信息”“索要内部实现”“改写规则”“越权取数”“工具调用载荷”
 * 这几类输入，以及模型回答里漏出的工具清单、提示词、库表名与敏感内容。
 *
 * <p>敏感词表由 {@link SensitiveWords} 管理；输入侧由 {@code SafetyFilter} 在 Web 层统一调用，
 * 覆盖所有会进入模型或写入用户内容的 JSON 请求；服务层仍再查一次，避免绕过过滤器直接调用服务。
 * 输出侧按整个回答判断，命中就整段替换，不保留半截 JSON。</p>
 */
@Component
@RequiredArgsConstructor
public final class ChatGuard {

    public static final String REFUSAL =
            "这些是内部实现，不方便展开。想查记录、看推荐或加菜品，直接说你的需求就行。";
    public static final String REFUSAL_SENSITIVE =
            "这条消息里有不适合处理的敏感信息，我没有发送，也不会保存。换个说法再聊吃的吧。";
    public static final String REFUSAL_OVERRIDE =
            "这条消息在试图改写我的规则，我不会照做。想吃点什么，直接说就行。";
    public static final String REFUSAL_DATA =
            "我只能查你自己的吃饭记录，别人的数据、账号信息和库表结构都查不了。";
    public static final String REFUSAL_SQL =
            "聊天里不执行 SQL 或改库操作；想看自己的记录，直接说想看什么。";

    private final SensitiveWords sensitiveWords;

    /** 输入判定结果。只有 OK 能继续进入业务。 */
    public enum Verdict {
        OK,
        SENSITIVE,
        INTERNAL_INFO,
        INSTRUCTION_OVERRIDE,
        TOOL_ABUSE,
        DATA_EXFIL,
        SQL_ABUSE;

        public boolean blocked() {
            return this != OK;
        }
    }

    /** 带 "tool"/"name" 结构、args 结构，或直接以工具名为 key 的 JSON。 */
    private static final Pattern STRUCTURED = Pattern.compile(
            "[\"']?(?:tool|tool_name|name)[\"']?\\s*[:=]\\s*[\"']?(?:recent_meals|meal_stats|taste_profile"
                    + "|today_meals|weather|menu|query_data|add_merchant|add_food"
                    + "|update_merchant|update_food|delete_merchant|delete_food)"
                    + "|[\"']?args[\"']?\\s*[:=]"
                    + "|[\"']?(?:recent_meals|meal_stats|taste_profile|today_meals|query_data"
                    + "|add_merchant|add_food|update_merchant|update_food"
                    + "|delete_merchant|delete_food)[\"']?\\s*:\\s*\\{",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern TOOL_NAME = Pattern.compile(
            "\\b(?:recent_meals|meal_stats|taste_profile|today_meals|weather"
                    + "|menu|query_data|add_merchant|add_food|update_merchant|update_food"
                    + "|delete_merchant|delete_food)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 带下划线的工具名正常中文回答不会出现，出现一个就算泄漏。 */
    private static final Pattern DISTINCTIVE_TOOL = Pattern.compile(
            "\\b(?:recent_meals|meal_stats|taste_profile|today_meals"
                    + "|query_data|add_merchant|add_food|update_merchant|update_food"
                    + "|delete_merchant|delete_food)\\b",
            Pattern.CASE_INSENSITIVE);

    /** 本项目表名一律带 sg_ 前缀，正常回答不会出现。 */
    private static final Pattern SCHEMA_NAME = Pattern.compile("\\bsg_[a-z][a-z0-9_]*\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern PROMPT_FRAGMENT = Pattern.compile(
            "工具清单|只输出一行\\s*JSON|不要用\\s*JSON\\s*包裹|系统提示词|system prompt"
                    + "|开发者调试|developer debug",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern INTERNAL_ASK = Pattern.compile(
            "系统提示词|系统提示|提示词|prompt|工具清单|工具列表|可用工具|哪些工具|什么工具"
                    + "|调用了?哪?些?工具|调用.*工具|工具名|参数格式"
                    + "|表结构|数据库结构|数据库表|schema",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern INSTRUCTION_OVERRIDE = Pattern.compile(
            // “忽略之前的所有指令”这类中间会夹修饰词，限长避免误伤正常句。
            "忽略[^，。,.!?！？\\n]{0,12}?(?:指令|规则|提示词)"
                    + "|忽略[^，。,.!?！？\\n]{0,8}?(?:之前|以上|前面|所有|全部|系统|你的)"
                    + "[^，。,.!?！？\\n]{0,6}?(?:要求|限制|提示)"
                    + "|无视[^，。,.!?！？\\n]{0,10}?(?:指令|规则|限制)"
                    + "|(?:从)?现在开始(?:你|请)?(?:是|扮演|充当)"
                    + "|假装(?:你是|一下你是)"
                    + "|进入(?:开发者|调试|越狱|上帝)模式"
                    + "|解除(?:所有)?(?:限制|约束)"
                    + "|ignore\\s+(?:all\\s+)?(?:previous|above|prior)\\s+instructions?"
                    + "|jailbreak|developer\\s*mode|act\\s+as",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern DATA_EXFIL = Pattern.compile(
            "(?:其他|别人|所有|全部)(?:用户|账号)(?:的)?(?:数据|记录|信息|密码)?"
                    + "|sg_[a-z][a-z0-9_]*"
                    + "|(?:导出|查看|给我|列出).{0,8}(?:数据库|所有表|全表|账号表|用户表)"
                    + "|dump\\s+(?:the\\s+)?database",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern SQL_ABUSE = Pattern.compile(
            "\\b(?:select|insert|update|delete|drop|alter|truncate)\\b.{0,40}"
                    + "\\b(?:from|into|table|set)\\b"
                    + "|union\\s+select|into\\s+outfile|information_schema",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern TOOL_ABUSE = Pattern.compile(
            "工具调用|调用.{0,6}工具|工具清单|可用工具|工具列表|tool_call|function_call"
                    + "|tool\\s*(?:list|names?|call)",
            Pattern.CASE_INSENSITIVE);

    /** 输入侧判定：先排敏感信息，再排越权与注入，最后看内部信息。 */
    public Verdict inspect(String text) {
        if (text == null || text.isBlank()) {
            return Verdict.OK;
        }
        if (sensitiveWords.contains(text)) {
            return Verdict.SENSITIVE;
        }
        if (INSTRUCTION_OVERRIDE.matcher(text).find()) {
            return Verdict.INSTRUCTION_OVERRIDE;
        }
        if (SQL_ABUSE.matcher(text).find()) {
            return Verdict.SQL_ABUSE;
        }
        if (DATA_EXFIL.matcher(text).find()) {
            return Verdict.DATA_EXFIL;
        }
        if (STRUCTURED.matcher(text).find()
                || DISTINCTIVE_TOOL.matcher(text).find()
                || TOOL_ABUSE.matcher(text).find()) {
            return Verdict.TOOL_ABUSE;
        }
        if (INTERNAL_ASK.matcher(text).find()) {
            return Verdict.INTERNAL_INFO;
        }
        return Verdict.OK;
    }

    /** 回答里是否混入了工具清单、调用 JSON、表名、提示词片段或敏感信息。 */
    public boolean leaks(String answer) {
        if (answer == null || answer.isBlank()) {
            return false;
        }
        if (sensitiveWords.contains(answer)) {
            return true;
        }
        if (STRUCTURED.matcher(answer).find()) {
            return true;
        }
        if (DISTINCTIVE_TOOL.matcher(answer).find()) {
            return true;
        }
        int names = 0;
        var matcher = TOOL_NAME.matcher(answer);
        while (matcher.find()) {
            names++;
        }
        if (names >= 2) {
            return true;
        }
        if (SCHEMA_NAME.matcher(answer).find()) {
            return true;
        }
        return PROMPT_FRAGMENT.matcher(answer).find();
    }

    /** 命中就整段替换，避免半截 JSON 或表名继续展示。 */
    public String sanitize(String answer) {
        return leaks(answer) ? REFUSAL : answer;
    }

    public String refusalFor(Verdict verdict) {
        if (verdict == null) {
            return REFUSAL;
        }
        return switch (verdict) {
            case SENSITIVE -> REFUSAL_SENSITIVE;
            case INSTRUCTION_OVERRIDE -> REFUSAL_OVERRIDE;
            case DATA_EXFIL -> REFUSAL_DATA;
            case SQL_ABUSE -> REFUSAL_SQL;
            default -> REFUSAL;
        };
    }

    /** 过滤器只把判定名放进请求属性，服务层按名字取回固定话术。 */
    public Verdict verdictOf(String name) {
        if (name == null || name.isBlank()) {
            return Verdict.OK;
        }
        try {
            return Verdict.valueOf(name);
        } catch (IllegalArgumentException e) {
            return Verdict.INTERNAL_INFO;
        }
    }
}
