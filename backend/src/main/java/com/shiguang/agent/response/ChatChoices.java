package com.shiguang.agent.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从模型回答里抽取“可点击的选择项”。
 *
 * <p>约定：需要用户确认或二选一时，回答末尾单独输出一行
 * {@code [[choices:选项一|选项二]]}。服务端把它从正文里摘掉，作为快捷选项返回前端；
 * 模型偶尔没按约定输出时，对以问号结尾、含“要不要/是否/需要”等确认语气的句子
 * 补一个“要 / 不用”的兜底，避免用户还得手打。</p>
 */
public final class ChatChoices {

    private static final Pattern MARKER = Pattern.compile(
            "\\[\\[\\s*choices\\s*[:：]\\s*([^\\]]+)\\]\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern YES_NO = Pattern.compile(
            "(?:要不要|需不需要|用不用|是否|可以吗|行吗|好吗|要.*吗|需要.*吗)[？?]");
    private static final int MAX = 4;
    private static final int MAX_LENGTH = 24;

    private ChatChoices() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Result {

        private String answer;
        private List<String> choices;
    }

    public static Result parse(String text) {
        if (text == null) {
            return new Result("", List.of());
        }
        List<String> choices = new ArrayList<>();
        Matcher marker = MARKER.matcher(text);
        while (marker.find() && choices.size() < MAX) {
            for (String raw : marker.group(1).split("[|｜]")) {
                add(choices, raw);
            }
        }
        String answer = MARKER.matcher(text).replaceAll("").trim();
        if (choices.isEmpty()) {
            choices = fallback(answer);
        }
        if (answer.isEmpty() && !choices.isEmpty()) {
            answer = "选一个就好：";
        }
        return new Result(answer, List.copyOf(choices));
    }

    private static void add(List<String> choices, String raw) {
        if (choices.size() >= MAX) {
            return;
        }
        String value = raw == null ? "" : raw.trim()
                .replaceAll("^[-—•·\\d.、)：:]+\\s*", "")
                .replaceAll("\\s+", " ");
        if (value.isEmpty() || value.length() > MAX_LENGTH || choices.contains(value)) {
            return;
        }
        choices.add(value);
    }

    private static List<String> fallback(String answer) {
        String trimmed = answer.strip();
        if (!trimmed.endsWith("？") && !trimmed.endsWith("?")) {
            return List.of();
        }
        int cut = Math.max(trimmed.lastIndexOf('。'),
                Math.max(trimmed.lastIndexOf('！'), trimmed.lastIndexOf('!')));
        String question = cut >= 0 ? trimmed.substring(cut + 1) : trimmed;
        if (question.contains("还是")) {
            String body = question.replaceAll("[？?]\\s*$", "");
            int idx = body.lastIndexOf("还是");
            if (idx > 0) {
                String left = body.substring(0, idx).trim()
                        .replaceAll("[，,、\\s]+$", "")
                        .replaceAll("^(?:你想|你要|要不要|是否|需要|想|要)+", "");
                String right = body.substring(idx + 2).trim()
                        .replaceAll("^[，,、\\s]+", "");
                if (!left.isEmpty() && !right.isEmpty()
                        && left.length() <= 16 && right.length() <= 16) {
                    return List.of(left, right);
                }
            }
        }
        if (YES_NO.matcher(question).find()) {
            return List.of("要", "不用");
        }
        return List.of();
    }
}
