package com.agentrent.runtime.controller;

import com.agentrent.common.BusinessException;
import com.agentrent.runtime.service.RuntimeService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

/**
 * 买家专属 API Key 开放网关（OpenAI 协议兼容入口）
 */
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class OpenAiGatewayController {

    private final RuntimeService runtimeService;

    @PostMapping("/chat/completions")
    @SuppressWarnings("unchecked")
    public Object chatCompletions(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody Map<String, Object> body) {
        if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ar-")) {
            throw new BusinessException(401, "请在 Authorization 请求头传入有效的 ar- 开头专属密钥");
        }
        String apiKey = authHeader.substring(7).trim();

        Object rawMessages = body.get("messages");
        if (!(rawMessages instanceof List<?> msgList) || msgList.isEmpty()) {
            throw new BusinessException("messages 参数不能为空");
        }

        List<Map<String, String>> history = new ArrayList<>();
        String latestUserMsg = "";
        for (int i = 0; i < msgList.size(); i++) {
            Map<String, Object> item = (Map<String, Object>) msgList.get(i);
            String role = String.valueOf(item.getOrDefault("role", "user"));
            String content = String.valueOf(item.getOrDefault("content", ""));
            if (i == msgList.size() - 1) {
                latestUserMsg = content;
            } else {
                history.add(Map.of("role", role, "content", content));
            }
        }
        if (!StringUtils.hasText(latestUserMsg)) {
            throw new BusinessException("最后一条消息内容不能为空");
        }

        if (Boolean.TRUE.equals(body.get("stream"))) {
            return runtimeService.streamByApiKey(apiKey, latestUserMsg, history);
        }

        RuntimeService.ApiCallResult result = runtimeService.callByApiKey(apiKey, latestUserMsg, history);

        Map<String, Object> choice = new LinkedHashMap<>();
        choice.put("index", 0);
        choice.put("message", Map.of("role", "assistant", "content", result.reply()));
        choice.put("finishReason", "stop");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", "ar-chat-" + UUID.randomUUID().toString().substring(0, 12));
        response.put("object", "chat.completion");
        response.put("created", Instant.now().getEpochSecond());
        response.put("model", result.agentName());
        response.put("billingMode", result.billingMode());
        response.put("costPoints", result.costPoints());
        response.put("choices", List.of(choice));
        return response;
    }
}
