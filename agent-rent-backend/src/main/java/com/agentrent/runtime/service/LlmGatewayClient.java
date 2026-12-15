package com.agentrent.runtime.service;

import com.agentrent.admin.service.PlatformConfigService;
import com.agentrent.common.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * OpenAI 兼容大模型网关客户端（支持 LIVE 流式与 MOCK 降级模式）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LlmGatewayClient {

    private final PlatformConfigService platformConfigService;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public boolean isLiveLlmEnabled() {
        String mode = platformConfigService.getValue("llmMode", "MOCK");
        String apiKey = platformConfigService.getValue("llmApiKey", "");
        return "LIVE".equalsIgnoreCase(mode) && StringUtils.hasText(apiKey);
    }

    public boolean isEmbeddingEnabled() {
        String apiKey = platformConfigService.getValue("embeddingApiKey", "");
        if (!StringUtils.hasText(apiKey)) {
            apiKey = platformConfigService.getValue("llmApiKey", "");
        }
        String mode = platformConfigService.getValue("llmMode", "MOCK");
        return "LIVE".equalsIgnoreCase(mode) && StringUtils.hasText(apiKey);
    }

    public String streamChat(String agentName, String systemPrompt, List<Map<String, String>> historyMessages,
                             String userMessage, String modelName, BigDecimal temperature, Integer maxTokens,
                             String retrievedContext, Consumer<String> onToken) {
        if (!isLiveLlmEnabled()) {
            return streamMockResponse(agentName, userMessage, retrievedContext, onToken);
        }

        String baseUrl = trimTrailingSlash(platformConfigService.getValue("llmBaseUrl", "https://api.openai.com/v1"));
        String apiKey = platformConfigService.getValue("llmApiKey", "");
        String resolvedModel = StringUtils.hasText(modelName)
                ? modelName
                : platformConfigService.getValue("llmDefaultModel", "gpt-4o-mini");

        List<Map<String, String>> messages = new ArrayList<>();
        StringBuilder fullSystem = new StringBuilder();
        if (StringUtils.hasText(systemPrompt)) {
            fullSystem.append(systemPrompt);
        }
        if (StringUtils.hasText(retrievedContext)) {
            if (!fullSystem.isEmpty()) {
                fullSystem.append("\n\n");
            }
            fullSystem.append("【参考知识库片段】\n").append(retrievedContext)
                    .append("\n请优先依据上述知识库片段准确作答；若片段未覆盖，请结合自身专业能力回答。");
        }
        if (!fullSystem.isEmpty()) {
            messages.add(Map.of("role", "system", "content", fullSystem.toString()));
        }
        if (historyMessages != null) {
            messages.addAll(historyMessages);
        }
        messages.add(Map.of("role", "user", "content", userMessage));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", resolvedModel);
        body.put("messages", messages);
        body.put("stream", true);
        body.put("temperature", temperature != null ? temperature.doubleValue() : 0.7);
        if (maxTokens != null && maxTokens > 0) {
            body.put("max_tokens", maxTokens);
        }

        try {
            String jsonBody = objectMapper.writeValueAsString(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(120))
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<java.io.InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() >= 400) {
                String err = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
                log.warn("LLM HTTP error {}: {}", response.statusCode(), err);
                throw new BusinessException("上游模型网关调用失败（HTTP " + response.statusCode() + "）");
            }

            StringBuilder fullReply = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String payload = line.substring(5).trim();
                    if ("[DONE]".equals(payload) || payload.isEmpty()) {
                        continue;
                    }
                    JsonNode root = objectMapper.readTree(payload);
                    JsonNode choices = root.path("choices");
                    if (choices.isArray() && !choices.isEmpty()) {
                        String delta = choices.get(0).path("delta").path("content").asText("");
                        if (!delta.isEmpty()) {
                            fullReply.append(delta);
                            onToken.accept(delta);
                        }
                    }
                }
            }
            return fullReply.toString();
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("LLM streaming failed", ex);
            throw new BusinessException("模型调用异常：" + ex.getMessage());
        }
    }

    public String completeText(String systemPrompt, String userPrompt, int maxTokens) {
        if (!isLiveLlmEnabled() || !StringUtils.hasText(userPrompt)) {
            return null;
        }
        String baseUrl = trimTrailingSlash(platformConfigService.getValue("llmBaseUrl", "https://api.openai.com/v1"));
        String apiKey = platformConfigService.getValue("llmApiKey", "");
        String resolvedModel = platformConfigService.getValue("llmDefaultModel", "gpt-4o-mini");

        List<Map<String, String>> messages = new ArrayList<>();
        if (StringUtils.hasText(systemPrompt)) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", resolvedModel);
        body.put("messages", messages);
        body.put("stream", false);
        body.put("temperature", 0.1);
        body.put("max_tokens", maxTokens);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(12))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 400) {
                return null;
            }
            JsonNode choices = objectMapper.readTree(response.body()).path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                String content = choices.get(0).path("message").path("content").asText("");
                return StringUtils.hasText(content) ? content.trim() : null;
            }
            return null;
        } catch (Exception ex) {
            log.debug("LLM completeText fallback: {}", ex.getMessage());
            return null;
        }
    }

    public float[] createEmbedding(String text) {
        if (!isEmbeddingEnabled() || !StringUtils.hasText(text)) {
            return null;
        }
        String baseUrl = trimTrailingSlash(platformConfigService.getValue("embeddingBaseUrl",
                platformConfigService.getValue("llmBaseUrl", "https://api.openai.com/v1")));
        String apiKey = platformConfigService.getValue("embeddingApiKey",
                platformConfigService.getValue("llmApiKey", ""));
        String model = platformConfigService.getValue("embeddingModel", "text-embedding-3-small");

        try {
            Map<String, Object> body = Map.of("model", model, "input", text);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/embeddings"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(30))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 400) {
                log.warn("Embedding API returned {}", response.statusCode());
                return null;
            }
            JsonNode vectorNode = objectMapper.readTree(response.body()).path("data").get(0).path("embedding");
            if (!vectorNode.isArray() || vectorNode.isEmpty()) {
                return null;
            }
            float[] vector = new float[vectorNode.size()];
            for (int i = 0; i < vectorNode.size(); i++) {
                vector[i] = (float) vectorNode.get(i).asDouble();
            }
            return vector;
        } catch (Exception ex) {
            log.warn("Embedding request fallback to keyword mode: {}", ex.getMessage());
            return null;
        }
    }

    private String streamMockResponse(String agentName, String userMessage, String retrievedContext, Consumer<String> onToken) {
        StringBuilder reply = new StringBuilder();
        reply.append("【").append(agentName).append(" · 演示运行时】\n\n");
        reply.append("已收到你的问题：「").append(userMessage).append("」。\n\n");
        if (StringUtils.hasText(retrievedContext)) {
            String preview = retrievedContext.length() > 260 ? retrievedContext.substring(0, 260) + "..." : retrievedContext;
            reply.append("我已从专属知识库中检索到高相关参考依据：\n> ")
                    .append(preview.replace("\n", "\n> "))
                    .append("\n\n综合分析建议：\n1. 核心策略已对齐上述知识库规范与上下文约束。\n2. 如需切换真实大模型输出，管理员可在后台配置 OpenAI 兼容 API Key 并开启 LIVE 模式。");
        } else {
            reply.append("当前平台运行在零密钥演示模式（Mock Fallback），但计费、会话记忆与黑盒隔离链路均已真实执行。\n\n")
                    .append("针对你的诉求，建议按以下步骤推进：\n1. 明确业务目标与输入输出边界；\n2. 结合场景验证核心指标与异常分支；\n3. 管理员配置真实模型网关后，此处将直接流式输出真实大模型推理结果。");
        }

        String text = reply.toString();
        int step = 6;
        for (int i = 0; i < text.length(); i += step) {
            String chunk = text.substring(i, Math.min(text.length(), i + step));
            onToken.accept(chunk);
            try {
                Thread.sleep(15);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return text;
    }

    private String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
