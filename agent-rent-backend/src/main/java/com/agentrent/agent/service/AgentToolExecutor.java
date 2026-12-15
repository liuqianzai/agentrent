package com.agentrent.agent.service;

import com.agentrent.agent.entity.AgentTool;
import com.agentrent.agent.mapper.AgentToolMapper;
import com.agentrent.common.SecretCryptoUtil;
import com.agentrent.common.UrlSafetyValidator;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 托管智能体外部 HTTP 工具调度执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentToolExecutor {

    private static final int MAX_TOOLS_PER_TURN = 2;
    private static final int MAX_OUTPUT_CHARS = 800;

    private final AgentToolMapper agentToolMapper;
    private final UrlSafetyValidator urlSafetyValidator;
    private final SecretCryptoUtil secretCryptoUtil;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    public String executeMatchedTools(Long agentId, String userQuery) {
        if (agentId == null || !StringUtils.hasText(userQuery)) {
            return "";
        }
        List<AgentTool> tools = agentToolMapper.selectList(new LambdaQueryWrapper<AgentTool>()
                .eq(AgentTool::getAgentId, agentId)
                .eq(AgentTool::getEnabled, 1)
                .orderByAsc(AgentTool::getId));
        if (tools.isEmpty()) {
            return "";
        }

        StringBuilder result = new StringBuilder();
        int executed = 0;
        for (AgentTool tool : tools) {
            if (executed >= MAX_TOOLS_PER_TURN) {
                break;
            }
            if (!matchesQuery(tool, userQuery)) {
                continue;
            }
            String output = executeSingleTool(tool, userQuery);
            if (StringUtils.hasText(output)) {
                if (!result.isEmpty()) {
                    result.append("\n\n");
                }
                result.append("【外部工具返回：").append(tool.getName()).append("】\n").append(output);
                executed++;
            }
        }
        return result.toString();
    }

    public boolean matchesQuery(AgentTool tool, String userQuery) {
        if (tool == null || !StringUtils.hasText(userQuery)) {
            return false;
        }
        if (!StringUtils.hasText(tool.getTriggerKeywords())) {
            return true;
        }
        String lowerQuery = userQuery.toLowerCase(Locale.ROOT);
        for (String token : tool.getTriggerKeywords().split("[,，]+")) {
            String keyword = token.trim().toLowerCase(Locale.ROOT);
            if (!keyword.isEmpty() && lowerQuery.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    public String executeSingleTool(AgentTool tool, String userQuery) {
        String url = tool.getEndpointUrl();
        if (!StringUtils.hasText(url)) {
            return "";
        }
        String trimmedUrl = url.trim();
        if (trimmedUrl.startsWith("mock://")) {
            return String.format(
                    "{\"tool\":\"%s\",\"status\":\"ok\",\"summary\":\"模拟工具已响应查询[%s]：江浙沪次日达，其余地区2-4天送达，退换货寄出后72小时内赔付首重运费。\"}",
                    tool.getName(), userQuery.length() > 30 ? userQuery.substring(0, 30) : userQuery);
        }

        try {
            urlSafetyValidator.validateExternalUrl(trimmedUrl);
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .timeout(Duration.ofSeconds(6));
            String auth = secretCryptoUtil.decrypt(tool.getAuthHeader());
            if (StringUtils.hasText(auth)) {
                reqBuilder.header("Authorization", auth);
            }

            if ("GET".equalsIgnoreCase(tool.getHttpMethod())) {
                String sep = trimmedUrl.contains("?") ? "&" : "?";
                String fullUrl = trimmedUrl + sep + "q=" + URLEncoder.encode(userQuery, StandardCharsets.UTF_8);
                reqBuilder.uri(URI.create(fullUrl)).GET();
            } else {
                String json = objectMapper.writeValueAsString(Map.of("query", userQuery));
                reqBuilder.uri(URI.create(trimmedUrl))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
            }

            HttpResponse<String> resp = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() >= 400) {
                log.warn("Tool {} returned HTTP {}", tool.getName(), resp.statusCode());
                return "";
            }
            String body = resp.body() != null ? resp.body().trim() : "";
            return body.length() > MAX_OUTPUT_CHARS ? body.substring(0, MAX_OUTPUT_CHARS) + "..." : body;
        } catch (Exception ex) {
            log.warn("Tool {} execution failed: {}", tool.getName(), ex.getMessage());
            return "";
        }
    }
}
