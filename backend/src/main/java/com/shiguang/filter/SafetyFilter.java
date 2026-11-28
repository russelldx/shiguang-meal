package com.shiguang.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiguang.common.ErrorCode;
import com.shiguang.common.Result;
import com.shiguang.agent.guard.ChatGuard;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/**
 * Web 层安全过滤器：所有带 JSON 体的写请求先过一遍输入判定。
 *
 * <p>聊天请求命中后不直接写响应，而是把判定放进请求属性，交给
 * {@code ChatService} 在会话内返回固定说明，避免丢掉会话与上下文；
 * 其他接口（AI 推荐、食品库、记录等）命中后直接拒绝。请求体先缓存，
 * 下游仍能正常反序列化；超过大小上限的请求不解析，直接拒绝。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class SafetyFilter extends OncePerRequestFilter {

    /** 聊天服务从请求属性里取判定结果。 */
    public static final String VERDICT_ATTR = "com.shiguang.safety.verdict";

    private static final int MAX_BODY_BYTES = 128 * 1024;
    private static final int MAX_DEPTH = 8;

    private final ObjectMapper objectMapper;
    private final ChatGuard chatGuard;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        if (!"POST".equalsIgnoreCase(method)
                && !"PUT".equalsIgnoreCase(method)
                && !"PATCH".equalsIgnoreCase(method)) {
            return true;
        }
        String path = request.getRequestURI();
        if (!path.startsWith("/api/") || path.startsWith("/api/auth/")) {
            return true;
        }
        String contentType = request.getContentType();
        return contentType == null
                || !contentType.toLowerCase().contains("application/json");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        CachedBodyRequest cached = new CachedBodyRequest(request);
        if (cached.body().length > MAX_BODY_BYTES) {
            reject(response, ErrorCode.PAYLOAD_TOO_LARGE, "请求体过大");
            return;
        }
        String text;
        try {
            text = collectText(cached.body());
        } catch (Exception e) {
            // 不是合法 JSON 时交给 Spring 的参数校验，不在这里误判。
            chain.doFilter(cached, response);
            return;
        }
        ChatGuard.Verdict verdict = chatGuard.inspect(text);
        if (!verdict.blocked()) {
            chain.doFilter(cached, response);
            return;
        }
        String path = request.getRequestURI();
        log.warn("请求命中安全拦截 path={} verdict={}", path, verdict);
        if ("/api/chat".equals(path)) {
            cached.setAttribute(VERDICT_ATTR, verdict.name());
            chain.doFilter(cached, response);
            return;
        }
        reject(response, ErrorCode.BAD_REQUEST, chatGuard.refusalFor(verdict));
    }

    private String collectText(byte[] body) throws IOException {
        if (body.length == 0) {
            return "";
        }
        JsonNode root = objectMapper.readTree(body);
        StringBuilder text = new StringBuilder();
        appendText(root, text, 0);
        return text.toString();
    }

    private void appendText(JsonNode node, StringBuilder text, int depth) {
        if (node == null || depth > MAX_DEPTH) {
            return;
        }
        if (node.isTextual()) {
            text.append(node.asText()).append('\n');
            return;
        }
        if (node.isObject()) {
            Iterator<JsonNode> values = node.elements();
            while (values.hasNext()) {
                appendText(values.next(), text, depth + 1);
            }
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                appendText(child, text, depth + 1);
            }
        }
    }

    private void reject(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(code);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
    }

    /** 缓存请求体，读完还能把同一份内容交给 Spring MVC。 */
    static final class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request) throws IOException {
            super(request);
            this.body = request.getInputStream().readAllBytes();
        }

        byte[] body() {
            return body;
        }

        @Override
        public ServletInputStream getInputStream() {
            return new CachedServletInputStream(body);
        }

        @Override
        public BufferedReader getReader() {
            String encoding = getCharacterEncoding();
            Charset charset = encoding == null ? StandardCharsets.UTF_8 : Charset.forName(encoding);
            return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(body), charset));
        }
    }

    static final class CachedServletInputStream extends ServletInputStream {

        private final ByteArrayInputStream input;

        CachedServletInputStream(byte[] body) {
            this.input = new ByteArrayInputStream(body);
        }

        @Override
        public int read() {
            return input.read();
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            return input.read(buffer, offset, length);
        }

        @Override
        public boolean isFinished() {
            return input.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener listener) {
            throw new UnsupportedOperationException("同步读取不支持 ReadListener");
        }
    }
}
