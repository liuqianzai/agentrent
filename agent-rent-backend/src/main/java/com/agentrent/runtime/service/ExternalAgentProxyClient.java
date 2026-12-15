package com.agentrent.runtime.service;

import com.agentrent.admin.service.PlatformConfigService;
import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.common.BusinessException;
import com.agentrent.common.SecretCryptoUtil;
import com.agentrent.common.UrlSafetyValidator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;

/**
 * 外部 API 代理型智能体转发客户端（支持真实接口代理与离线 Mock 演示）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalAgentProxyClient {

    private final PlatformConfigService platformConfigService;
    private final ObjectMapper objectMapper;
    private final SecretCryptoUtil secretCryptoUtil;
    private final UrlSafetyValidator urlSafetyValidator;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public String streamProxy(AgentInfo agent, List<Map<String, String>> historyMessages,
                              String userMessage, Consumer<String> onToken) {
        String url = agent.getExternalApiUrl();
        String mode = platformConfigService.getValue("llmMode", "MOCK");
        if (!StringUtils.hasText(url) || url.startsWith("mock://") || "MOCK".equalsIgnoreCase(mode)) {
            return streamSimulatedExternal(agent, userMessage, onToken);
        }
        urlSafetyValidator.validateExternalUrl(url);

        List<Map<String, String>> messages = new ArrayList<>();
        if (historyMessages != null) {
            messages.addAll(historyMessages);
        }
        messages.add(Map.of("role", "user", "content", userMessage));

        boolean isOpenAiProtocol = !"CUSTOM_JSON".equalsIgnoreCase(agent.getExternalProtocol());
        Map<String, Object> body = new LinkedHashMap<>();
        if (isOpenAiProtocol) {
            body.put("model", StringUtils.hasText(agent.getModelName()) ? agent.getModelName() : "default");
            body.put("messages", messages);
            body.put("stream", true);
        } else {
            body.put("query", userMessage);
            body.put("history", messages);
        }

        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(url.trim()))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(120))
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8));
            String decryptedKey = secretCryptoUtil.decrypt(agent.getExternalApiKey());
            if (StringUtils.hasText(decryptedKey)) {
                reqBuilder.header("Authorization", "Bearer " + decryptedKey);
            }

            if (isOpenAiProtocol) {
                HttpResponse<java.io.InputStream> resp = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() >= 400) {
                    throw new BusinessException("外部智能体服务返回错误码：" + resp.statusCode());
                }
                StringBuilder reply = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (!line.startsWith("data:")) {
                            continue;
                        }
                        String payload = line.substring(5).trim();
                        if ("[DONE]".equals(payload) || payload.isEmpty()) {
                            continue;
                        }
                        JsonNode choices = objectMapper.readTree(payload).path("choices");
                        if (choices.isArray() && !choices.isEmpty()) {
                            String delta = choices.get(0).path("delta").path("content").asText("");
                            if (!delta.isEmpty()) {
                                reply.append(delta);
                                onToken.accept(delta);
                            }
                        }
                    }
                }
                return reply.toString();
            }

            HttpResponse<String> resp = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 400) {
                throw new BusinessException("外部智能体接口响应异常：" + resp.statusCode());
            }
            JsonNode root = objectMapper.readTree(resp.body());
            String answer = root.hasNonNull("answer") ? root.get("answer").asText()
                    : root.hasNonNull("reply") ? root.get("reply").asText()
                    : root.hasNonNull("content") ? root.get("content").asText() : resp.body();
            onToken.accept(answer);
            return answer;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("External agent proxy failed: {}", ex.getMessage());
            throw new BusinessException("外部智能体代理请求失败：" + ex.getMessage());
        }
    }

    private String streamSimulatedExternal(AgentInfo agent, String userMessage, Consumer<String> onToken) {
        String text = "【外部网关黑盒代理 · " + agent.getName() + "】\n\n"
                + "平台已通过加密鉴权通道完成协议转发（上游地址已隐藏保护）。\n"
                + "针对你的输入「" + userMessage + "」，工作流节点已执行完毕：\n"
                + "- 已校验上游工作流节点状态：正常\n"
                + "- 建议动作：可将本智能体绑定至专属 API Key，直接集成到你的业务服务中。\n"
                + "（提示：管理员开启 LIVE 模式且卖家填写真实可访问的 HTTP 接口后，将自动透传真实外部 Agent 响应）";
        for (int i = 0; i < text.length(); i += 6) {
            onToken.accept(text.substring(i, Math.min(text.length(), i + 6)));
            try {
                Thread.sleep(12);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return text;
    }
}
