package com.agentrent.runtime.service;

import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.mapper.AgentInfoMapper;
import com.agentrent.agent.rag.HybridKnowledgeRetriever;
import com.agentrent.agent.rag.QueryRewriter;
import com.agentrent.agent.rag.RetrievedChunk;
import com.agentrent.agent.service.AgentToolExecutor;
import com.agentrent.common.ApiRateLimiter;
import com.agentrent.common.BusinessException;
import com.agentrent.common.ContentSafetyFilter;
import com.agentrent.custom.entity.CustomOrder;
import com.agentrent.custom.mapper.CustomOrderMapper;
import com.agentrent.rental.entity.AgentApiCallLog;
import com.agentrent.rental.entity.AgentApiKey;
import com.agentrent.rental.mapper.AgentApiCallLogMapper;
import com.agentrent.rental.mapper.AgentApiKeyMapper;
import com.agentrent.runtime.dto.RuntimeRequests;
import com.agentrent.runtime.entity.ChatMessage;
import com.agentrent.runtime.entity.ChatSession;
import com.agentrent.runtime.mapper.ChatMessageMapper;
import com.agentrent.runtime.mapper.ChatSessionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 智能体黑盒运行时、流式调度与开放网关服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RuntimeService {

    private final AgentInfoMapper agentInfoMapper;
    private final AgentApiKeyMapper apiKeyMapper;
    private final AgentApiCallLogMapper apiCallLogMapper;
    private final CustomOrderMapper customOrderMapper;
    private final ChatSessionMapper sessionMapper;
    private final ChatMessageMapper messageMapper;
    private final HybridKnowledgeRetriever knowledgeRetriever;
    private final QueryRewriter queryRewriter;
    private final AgentToolExecutor agentToolExecutor;
    private final ContentSafetyFilter contentSafetyFilter;
    private final LlmGatewayClient llmGatewayClient;
    private final ExternalAgentProxyClient externalAgentProxyClient;
    private final RuntimeBillingService runtimeBillingService;
    private final ApiRateLimiter apiRateLimiter;
    private final ObjectMapper objectMapper;

    public List<ChatSession> listSessions(Long userId, Long agentId) {
        LambdaQueryWrapper<ChatSession> wrapper = new LambdaQueryWrapper<ChatSession>()
                .eq(ChatSession::getUserId, userId)
                .orderByDesc(ChatSession::getUpdatedAt, ChatSession::getId);
        if (agentId != null) {
            wrapper.eq(ChatSession::getAgentId, agentId);
        }
        return sessionMapper.selectList(wrapper);
    }

    @Transactional(rollbackFor = Exception.class)
    public ChatSession createSession(Long userId, RuntimeRequests.SessionCreate req) {
        AgentInfo agent = agentInfoMapper.selectById(req.agentId());
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        ensureCanAccessAgent(userId, agent);

        ChatSession session = new ChatSession();
        session.setUserId(userId);
        session.setAgentId(agent.getId());
        session.setTitle(StringUtils.hasText(req.title()) ? req.title().trim() : agent.getName());
        session.setIsSandbox(Boolean.TRUE.equals(req.sandbox()) ? 1 : 0);
        sessionMapper.insert(session);

        if (StringUtils.hasText(agent.getWelcomeMessage())) {
            ChatMessage welcome = new ChatMessage();
            welcome.setSessionId(session.getId());
            welcome.setUserId(userId);
            welcome.setAgentId(agent.getId());
            welcome.setRole("assistant");
            welcome.setContent(agent.getWelcomeMessage());
            welcome.setBillingMode("WELCOME");
            welcome.setCostPoints(BigDecimal.ZERO);
            messageMapper.insert(welcome);
        }
        return session;
    }

    public List<ChatMessage> listMessages(Long userId, Long sessionId) {
        ChatSession session = requireOwnedSession(userId, sessionId);
        return messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, session.getId())
                .orderByAsc(ChatMessage::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long userId, Long sessionId) {
        ChatSession session = requireOwnedSession(userId, sessionId);
        messageMapper.delete(new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, session.getId()));
        sessionMapper.deleteById(session.getId());
    }

    public SseEmitter streamChat(Long userId, RuntimeRequests.ChatStream req) {
        contentSafetyFilter.validateInput(req.content());
        ChatSession session = requireOwnedSession(userId, req.sessionId());
        AgentInfo agent = agentInfoMapper.selectById(session.getAgentId());
        if (agent == null) {
            throw new BusinessException(404, "智能体不存在");
        }
        ensureCanAccessAgent(userId, agent);

        RuntimeBillingService.BillingOutcome billing =
                runtimeBillingService.resolveAndCharge(userId, agent, session.getIsSandbox() == 1);

        List<ChatMessage> recentDb = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
                .eq(ChatMessage::getSessionId, session.getId())
                .orderByDesc(ChatMessage::getId)
                .last("LIMIT 10"));
        Collections.reverse(recentDb);
        List<Map<String, String>> history = recentDb.stream()
                .filter(m -> !"WELCOME".equals(m.getBillingMode()))
                .map(m -> Map.of("role", m.getRole(), "content", m.getContent()))
                .toList();

        ChatMessage userMsg = new ChatMessage();
        userMsg.setSessionId(session.getId());
        userMsg.setUserId(userId);
        userMsg.setAgentId(agent.getId());
        userMsg.setRole("user");
        userMsg.setContent(req.content().trim());
        userMsg.setBillingMode(billing.mode());
        userMsg.setCostPoints(BigDecimal.ZERO);
        messageMapper.insert(userMsg);

        SseEmitter emitter = new SseEmitter(180_000L);
        CompletableFuture.runAsync(() -> executeStream(emitter, session, agent, history, req.content().trim(), billing));
        return emitter;
    }

    public ApiCallResult callByApiKey(String rawApiKey, String userMessage, List<Map<String, String>> history) {
        contentSafetyFilter.validateInput(userMessage);
        GatewayContext ctx = prepareGatewayContext(rawApiKey);
        long startMs = System.currentTimeMillis();
        StringBuilder replyBuf = new StringBuilder();
        try {
            executeModelCall(ctx.agent(), history, userMessage, replyBuf::append);
            apiKeyMapper.recordUsage(ctx.keyRecord().getId());
            agentInfoMapper.incrementCallCount(ctx.agent().getId());
            recordApiCallLog(ctx, false, startMs, "SUCCESS", "");
            return new ApiCallResult(ctx.agent().getName(), replyBuf.toString(), ctx.billing().mode(), ctx.billing().costPoints());
        } catch (Exception ex) {
            safeCompensate(ctx.keyRecord().getUserId(), ctx.agent(), ctx.billing());
            recordApiCallLog(ctx, false, startMs, "FAILED", ex.getMessage());
            throw ex;
        }
    }

    public SseEmitter streamByApiKey(String rawApiKey, String userMessage, List<Map<String, String>> history) {
        contentSafetyFilter.validateInput(userMessage);
        GatewayContext ctx = prepareGatewayContext(rawApiKey);
        long startMs = System.currentTimeMillis();
        SseEmitter emitter = new SseEmitter(180_000L);
        String completionId = "ar-chat-" + UUID.randomUUID().toString().substring(0, 12);
        long createdAt = Instant.now().getEpochSecond();

        CompletableFuture.runAsync(() -> {
            try {
                executeModelCall(ctx.agent(), history, userMessage,
                        token -> sendOpenAiChunk(emitter, completionId, createdAt, ctx.agent().getName(), token, null));
                apiKeyMapper.recordUsage(ctx.keyRecord().getId());
                agentInfoMapper.incrementCallCount(ctx.agent().getId());
                recordApiCallLog(ctx, true, startMs, "SUCCESS", "");
                sendOpenAiChunk(emitter, completionId, createdAt, ctx.agent().getName(), null, "stop");
                emitter.send(SseEmitter.event().data("[DONE]", MediaType.TEXT_PLAIN));
                emitter.complete();
            } catch (Exception ex) {
                log.warn("OpenAI gateway stream failed: {}", ex.getMessage());
                safeCompensate(ctx.keyRecord().getUserId(), ctx.agent(), ctx.billing());
                recordApiCallLog(ctx, true, startMs, "FAILED", ex.getMessage());
                try {
                    String errJson = objectMapper.writeValueAsString(
                            Map.of("error", Map.of("message", ex.getMessage() != null ? ex.getMessage() : "调用失败")));
                    emitter.send(SseEmitter.event().data(errJson, MediaType.TEXT_PLAIN));
                    emitter.send(SseEmitter.event().data("[DONE]", MediaType.TEXT_PLAIN));
                } catch (Exception ignored) {
                }
                emitter.complete();
            }
        });
        return emitter;
    }

    private void recordApiCallLog(GatewayContext ctx, boolean streamMode, long startMs, String status, String errMsg) {
        try {
            AgentApiCallLog logItem = new AgentApiCallLog();
            logItem.setApiKeyId(ctx.keyRecord().getId());
            logItem.setUserId(ctx.keyRecord().getUserId());
            logItem.setAgentId(ctx.agent().getId());
            logItem.setStreamMode(streamMode ? 1 : 0);
            logItem.setBillingMode(ctx.billing().mode());
            logItem.setCostPoints(ctx.billing().costPoints());
            logItem.setLatencyMs((int) Math.max(1L, System.currentTimeMillis() - startMs));
            logItem.setStatus(status);
            if (errMsg != null) {
                logItem.setErrorMessage(errMsg.length() > 240 ? errMsg.substring(0, 240) : errMsg);
            } else {
                logItem.setErrorMessage("");
            }
            apiCallLogMapper.insert(logItem);
        } catch (Exception logEx) {
            log.warn("Failed to insert AgentApiCallLog: {}", logEx.getMessage());
        }
    }

    private GatewayContext prepareGatewayContext(String rawApiKey) {
        AgentApiKey keyRecord = apiKeyMapper.selectOne(new LambdaQueryWrapper<AgentApiKey>()
                .eq(AgentApiKey::getApiKey, rawApiKey)
                .eq(AgentApiKey::getStatus, "ACTIVE"));
        if (keyRecord == null) {
            throw new BusinessException(401, "无效或已吊销的 API Key");
        }
        apiRateLimiter.checkLimit(rawApiKey);
        AgentInfo agent = agentInfoMapper.selectById(keyRecord.getAgentId());
        if (agent == null) {
            throw new BusinessException(404, "关联智能体不存在");
        }
        ensureCanAccessAgent(keyRecord.getUserId(), agent);
        RuntimeBillingService.BillingOutcome billing =
                runtimeBillingService.resolveAndCharge(keyRecord.getUserId(), agent, false);
        return new GatewayContext(keyRecord, agent, billing);
    }

    private void executeStream(SseEmitter emitter, ChatSession session, AgentInfo agent,
                               List<Map<String, String>> history, String userContent,
                               RuntimeBillingService.BillingOutcome billing) {
        try {
            String fullReply = executeModelCall(agent, history, userContent,
                    token -> sendSseEvent(emitter, "chunk", Map.of("content", token)));

            ChatMessage assistantMsg = new ChatMessage();
            assistantMsg.setSessionId(session.getId());
            assistantMsg.setUserId(session.getUserId());
            assistantMsg.setAgentId(agent.getId());
            assistantMsg.setRole("assistant");
            assistantMsg.setContent(fullReply);
            assistantMsg.setBillingMode(billing.mode());
            assistantMsg.setCostPoints(billing.costPoints());
            messageMapper.insert(assistantMsg);

            agentInfoMapper.incrementCallCount(agent.getId());

            sendSseEvent(emitter, "done", Map.of(
                    "billingMode", billing.mode(),
                    "costPoints", billing.costPoints(),
                    "messageId", assistantMsg.getId()));
            emitter.complete();
        } catch (Exception ex) {
            log.warn("Stream execution failed: {}", ex.getMessage());
            safeCompensate(session.getUserId(), agent, billing);
            String baseMsg = ex.getMessage() != null ? ex.getMessage() : "调用失败";
            boolean paid = "SUBSCRIPTION".equals(billing.mode()) || "PAY_PER_CALL".equals(billing.mode());
            String finalMsg = paid ? baseMsg + "（已自动退回本次扣除的额度或积分）" : baseMsg;
            sendSseEvent(emitter, "error", Map.of("message", finalMsg));
            emitter.complete();
        }
    }

    private void safeCompensate(Long userId, AgentInfo agent, RuntimeBillingService.BillingOutcome billing) {
        try {
            runtimeBillingService.compensateFailure(userId, agent, billing);
        } catch (Exception compEx) {
            log.error("Failed to compensate runtime billing for userId={}, agentId={}", userId, agent.getId(), compEx);
        }
    }

    private String executeModelCall(AgentInfo agent, List<Map<String, String>> history,
                                    String userContent, java.util.function.Consumer<String> onToken) {
        if ("EXTERNAL_API".equalsIgnoreCase(agent.getRuntimeType())) {
            return externalAgentProxyClient.streamProxy(agent, history, userContent, onToken);
        }
        String searchQuery = queryRewriter.rewrite(history, userContent);
        List<RetrievedChunk> chunks = knowledgeRetriever.retrieve(agent.getId(), searchQuery, 3);
        String ragContext = chunks.stream()
                .map(c -> "- " + c.content())
                .collect(Collectors.joining("\n"));
        String toolContext = agentToolExecutor.executeMatchedTools(agent.getId(), userContent);
        String combinedContext = Stream.of(ragContext, toolContext)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining("\n\n"));
        return llmGatewayClient.streamChat(
                agent.getName(),
                agent.getSystemPrompt(),
                history,
                userContent,
                agent.getModelName(),
                agent.getTemperature(),
                agent.getMaxTokens(),
                combinedContext,
                onToken);
    }

    private void sendSseEvent(SseEmitter emitter, String eventName, Object data) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(objectMapper.writeValueAsString(data)));
        } catch (Exception ignored) {
        }
    }

    private void sendOpenAiChunk(SseEmitter emitter, String completionId, long createdAt,
                                 String model, String deltaContent, String finishReason) {
        try {
            Map<String, Object> delta = deltaContent != null ? Map.of("content", deltaContent) : Map.of();
            Map<String, Object> choice = new LinkedHashMap<>();
            choice.put("index", 0);
            choice.put("delta", delta);
            choice.put("finish_reason", finishReason);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", completionId);
            payload.put("object", "chat.completion.chunk");
            payload.put("created", createdAt);
            payload.put("model", model);
            payload.put("choices", List.of(choice));

            emitter.send(SseEmitter.event().data(objectMapper.writeValueAsString(payload), MediaType.TEXT_PLAIN));
        } catch (Exception ignored) {
        }
    }

    private ChatSession requireOwnedSession(Long userId, Long sessionId) {
        ChatSession session = sessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            throw new BusinessException(404, "对话会话不存在");
        }
        return session;
    }

    private void ensureCanAccessAgent(Long userId, AgentInfo agent) {
        boolean isOwnerOrSeller = userId.equals(agent.getOwnerUserId()) || userId.equals(agent.getSellerId());
        if (isOwnerOrSeller) {
            return;
        }
        if ("PUBLIC".equals(agent.getVisibility()) && "PUBLISHED".equals(agent.getStatus())) {
            return;
        }
        long sandboxCount = customOrderMapper.selectCount(new LambdaQueryWrapper<CustomOrder>()
                .eq(CustomOrder::getBuyerId, userId)
                .eq(CustomOrder::getDeliveredAgentId, agent.getId())
                .in(CustomOrder::getStatus, List.of("DELIVERED", "COMPLETED")));
        if (sandboxCount == 0) {
            throw new BusinessException(403, "暂无权调用该私有智能体");
        }
    }

    private record GatewayContext(AgentApiKey keyRecord, AgentInfo agent, RuntimeBillingService.BillingOutcome billing) {
    }

    public record ApiCallResult(String agentName, String reply, String billingMode, BigDecimal costPoints) {
    }
}
