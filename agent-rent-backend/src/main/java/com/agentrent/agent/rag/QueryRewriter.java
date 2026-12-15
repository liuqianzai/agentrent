package com.agentrent.agent.rag;

import com.agentrent.runtime.service.LlmGatewayClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

/**
 * 多轮对话知识库检索 Query 改写器
 */
@Component
@RequiredArgsConstructor
public class QueryRewriter {

    private static final String REWRITE_SYSTEM_PROMPT =
            "你是检索Query改写助手。请结合最近对话上下文，将用户的最新追问改写为一个独立、完整、适合知识库检索的短句；只输出改写后的检索词，不要解释。";

    private final LlmGatewayClient llmGatewayClient;

    public String rewrite(List<Map<String, String>> history, String latestUserMessage) {
        if (!StringUtils.hasText(latestUserMessage)) {
            return "";
        }
        String trimmed = latestUserMessage.trim();
        if (history == null || history.isEmpty()) {
            return trimmed;
        }

        int start = Math.max(0, history.size() - 4);
        List<Map<String, String>> recent = history.subList(start, history.size());

        if (llmGatewayClient != null && llmGatewayClient.isLiveLlmEnabled()) {
            StringBuilder prompt = new StringBuilder("【最近对话】\n");
            for (Map<String, String> msg : recent) {
                prompt.append(msg.getOrDefault("role", "user"))
                        .append(": ")
                        .append(truncate(msg.getOrDefault("content", ""), 120))
                        .append("\n");
            }
            prompt.append("\n【最新问题】\n").append(trimmed);
            String rewritten = llmGatewayClient.completeText(REWRITE_SYSTEM_PROMPT, prompt.toString(), 96);
            if (StringUtils.hasText(rewritten)) {
                return rewritten;
            }
        }

        if (trimmed.length() <= 30) {
            String prevUser = findLastUserTopic(recent);
            if (StringUtils.hasText(prevUser)) {
                return truncate(prevUser, 60) + " " + trimmed;
            }
        }
        return trimmed;
    }

    private String findLastUserTopic(List<Map<String, String>> recent) {
        for (int i = recent.size() - 1; i >= 0; i--) {
            Map<String, String> msg = recent.get(i);
            if ("user".equals(msg.get("role")) && StringUtils.hasText(msg.get("content"))) {
                return msg.get("content").trim();
            }
        }
        return null;
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        String clean = text.trim();
        return clean.length() > maxLen ? clean.substring(0, maxLen) : clean;
    }
}
