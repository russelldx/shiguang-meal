package com.shiguang.service.impl;

import com.shiguang.agent.prompt.PromptCatalog;
import com.shiguang.service.SqlQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 自然语言转 SQL 的只读执行器：服务端负责改写与兜底，模型只负责写 SELECT。
 *
 * <p>模型给出的 SQL 不可信，所以这里做四件事：只允许单条 SELECT；只放行
 * 饮食域的数据表（账号表与聊天/路由/运行日志等系统表一律拒绝）；把 FROM/JOIN
 * 里的每张表改写成按当前用户过滤的派生表，模型即使漏写 user_id 也查不到别人的数据；
 * 限制结果行数、字符数与执行时间，避免一条慢查询拖住聊天。</p>
 *
 * <p>校验失败不抛异常，而是返回一段可读的提示，让模型据此向用户解释或换种问法。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SqlQueryServiceImpl implements SqlQueryService {

    private static final int MAX_ROWS = 120;
    private static final int MAX_CHARS = 1400;
    private static final int TIMEOUT_SECONDS = 5;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** FROM/JOIN 后面出现的表引用；别名可能是 WHERE 等关键字，改写时需要还回去。 */
    private static final Pattern TABLE_REF = Pattern.compile(
            "(?i)\\b(from|join)\\s+`?(sg_[a-z0-9_]+)`?(?:\\s+(?:as\\s+)?([a-z_][a-z0-9_]*))?");
    /** 任意库名的表引用，用来拦住 sg_ 之外的表（系统库、CTE 之外的越界查询）。 */
    private static final Pattern ANY_TABLE_REF = Pattern.compile(
            "(?i)\\b(from|join)\\s+`?([a-z_][a-z0-9_]*)`?(?:\\s+(?:as\\s+)?([a-z_][a-z0-9_]*))?");
    private static final Pattern COMMA_JOIN = Pattern.compile(
            "(?i),\\s*`?(sg_[a-z0-9_]+)`?(?![\\s.]*\\.[a-z_])");
    private static final Pattern WRITE_WORD = Pattern.compile(
            "(?i)\\b(insert|update|delete|drop|alter|create|truncate|replace|grant|revoke|call"
                    + "|execute|prepare|handler|load_file|sleep|benchmark|updatexml|extractvalue)\\b");
    private static final Pattern HAS_LIMIT = Pattern.compile("(?i)\\blimit\\b");
    private static final Set<String> RESERVED = Set.of(
            "where", "on", "join", "left", "right", "inner", "outer", "cross", "group", "order",
            "limit", "having", "union", "using", "natural", "straight_join", "select", "and", "or",
            "set", "window", "for", "lock", "as", "offset");

    private static final Set<String> TABLES = Set.of(
            "sg_meal_record", "sg_food", "sg_merchant", "sg_food_option",
            "sg_dict_item", "sg_user_setting", "sg_user_theme", "sg_feed_item");

    private final JdbcTemplate jdbcTemplate;
    private final PromptCatalog promptCatalog;

    /** 写进系统提示词的表结构说明，内容在 {@code prompts/sql-schema.md}。 */
    @Override
    public String schema() {
        return promptCatalog.get("sql-schema");
    }

    /**
     * 执行一段模型给出的查询。任何校验或执行问题都以文本返回，方便模型转述给用户。
     */
    @Override
    public String query(long userId, String rawSql) {
        String sql = rawSql == null ? "" : rawSql.trim();
        while (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).trim();
        }
        if (sql.isEmpty()) {
            return "SQL 是空的，请重新生成一条 SELECT 查询。";
        }
        String lower = sql.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("select") && !lower.startsWith("(select")) {
            return "只支持单条 SELECT 查询，" + schema();
        }
        if (sql.contains(";")) {
            return "一次只能执行一条 SQL，不要带分号。";
        }
        if (sql.contains("--") || sql.contains("/*") || sql.contains("*/") || sql.contains("#")) {
            return "SQL 里不要写注释。";
        }
        if (WRITE_WORD.matcher(sql).find()) {
            return "这里只能做只读查询，不能写入或修改数据。";
        }
        if (lower.contains("into outfile") || lower.contains("into dumpfile")
                || Pattern.compile("(?i)\\binto\\s+@").matcher(sql).find()
                || Pattern.compile("(?i)\\bfor\\s+update\\b").matcher(sql).find()) {
            return "不支持导出文件、变量赋值或加锁查询。";
        }
        if (Pattern.compile("(?i)\\bsg_user\\b").matcher(sql).find()) {
            return "账号相关的数据不开放查询，可以问用餐记录、食品库和统计数据。";
        }
        if (COMMA_JOIN.matcher(sql).find()) {
            return "请用 JOIN 连接多张表，不要用逗号连表。";
        }
        Matcher anyRef = ANY_TABLE_REF.matcher(sql);
        while (anyRef.find()) {
            String table = anyRef.group(2).toLowerCase(Locale.ROOT);
            if (!TABLES.contains(table)) {
                return "有不在可查范围内的表（" + table + "）。可查："
                        + String.join("、", TABLES.stream().sorted().toList()) + "。";
            }
        }

        String rewritten = rewrite(sql, userId);
        if (rewritten == null) {
            return "有不在可查范围内的表。可查：" + String.join("、", TABLES.stream().sorted().toList()) + "。";
        }
        if (!HAS_LIMIT.matcher(rewritten).find()) {
            rewritten = rewritten + " LIMIT " + MAX_ROWS;
        }

        try {
            return jdbcTemplate.query(rewritten, statement -> {
                statement.setMaxRows(MAX_ROWS);
                statement.setQueryTimeout(TIMEOUT_SECONDS);
            }, SqlQueryServiceImpl::format);
        } catch (DataAccessException e) {
            String reason = e.getMostSpecificCause() == null
                    ? e.getMessage() : e.getMostSpecificCause().getMessage();
            log.warn("只读查询失败: {} / {}", rewritten, reason);
            return "查询没跑通（" + shortText(reason, 120) + "）。换个问法或把条件说简单一点。";
        }
    }

    /**
     * 把 FROM/JOIN 引用的表换成按用户过滤的派生表；遇到白名单外的表返回 null。
     */
    private String rewrite(String sql, long userId) {
        Matcher matcher = TABLE_REF.matcher(sql);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String table = matcher.group(2).toLowerCase(Locale.ROOT);
            if (!TABLES.contains(table)) {
                return null;
            }
            String alias = matcher.group(3);
            boolean reservedAlias = alias != null && RESERVED.contains(alias.toLowerCase(Locale.ROOT));
            String name = alias == null || reservedAlias ? table : alias;
            String replacement = matcher.group(1) + " "
                    + derived(table, name, userId)
                    + (reservedAlias ? " " + alias : "");
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /** 每张表对应的“当前用户可见”派生表。 */
    private String derived(String table, String alias, long userId) {
        String inner = switch (table) {
            case "sg_meal_record" -> "SELECT * FROM sg_meal_record WHERE user_id = " + userId
                    + " AND deleted = 0";
            case "sg_food" -> "SELECT * FROM sg_food WHERE (owner_id = 0 OR owner_id = " + userId
                    + ") AND deleted = 0";
            case "sg_merchant" -> "SELECT * FROM sg_merchant WHERE (owner_id = 0 OR owner_id = " + userId
                    + ") AND deleted = 0";
            case "sg_food_option" -> "SELECT o.* FROM sg_food_option o JOIN sg_food f"
                    + " ON f.id = o.food_id WHERE o.deleted = 0 AND f.deleted = 0"
                    + " AND (f.owner_id = 0 OR f.owner_id = " + userId + ")";
            case "sg_dict_item" -> "SELECT * FROM sg_dict_item WHERE (owner_id = 0 OR owner_id = "
                    + userId + ") AND deleted = 0";
            case "sg_user_setting" -> "SELECT * FROM sg_user_setting WHERE user_id = " + userId;
            case "sg_user_theme" -> "SELECT * FROM sg_user_theme WHERE user_id = " + userId;
            case "sg_feed_item" -> "SELECT * FROM sg_feed_item";
            default -> throw new IllegalStateException("未配置的表: " + table);
        };
        return "(" + inner + ") " + alias;
    }

    private static String format(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int columns = meta.getColumnCount();
        List<String> headers = new ArrayList<>();
        for (int i = 1; i <= columns; i++) {
            headers.add(meta.getColumnLabel(i));
        }
        StringBuilder text = new StringBuilder(String.join(" | ", headers)).append('\n');
        int rows = 0;
        while (rs.next()) {
            List<String> cells = new ArrayList<>();
            for (int i = 1; i <= columns; i++) {
                cells.add(cell(rs.getObject(i)));
            }
            text.append(String.join(" | ", cells)).append('\n');
            rows++;
            if (text.length() > MAX_CHARS) {
                break;
            }
        }
        if (rows == 0) {
            return "查询没有结果（0 行）。";
        }
        String content = "返回 " + rows + " 行：\n" + text;
        return content.length() <= MAX_CHARS ? content : content.substring(0, MAX_CHARS) + "…";
    }

    private static String cell(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.stripTrailingZeros().toPlainString();
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME);
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        if (value instanceof LocalTime time) {
            return time.toString();
        }
        if (value instanceof byte[]) {
            return "[二进制]";
        }
        return shortText(String.valueOf(value), 60);
    }

    private static String shortText(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }
}
