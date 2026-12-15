package com.agentrent.runtime.controller;

import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import com.agentrent.runtime.dto.RuntimeRequests;
import com.agentrent.runtime.entity.ChatMessage;
import com.agentrent.runtime.entity.ChatSession;
import com.agentrent.runtime.service.RuntimeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 站内工作台对话与流式运行时接口
 */
@RestController
@RequestMapping("/api/runtime")
@RequiredArgsConstructor
public class RuntimeController {

    private final RuntimeService runtimeService;

    @GetMapping("/sessions")
    public Result<List<ChatSession>> listSessions(@RequestParam(required = false) Long agentId) {
        return Result.ok(runtimeService.listSessions(UserContext.requireUserId(), agentId));
    }

    @PostMapping("/sessions")
    public Result<ChatSession> createSession(@Valid @RequestBody RuntimeRequests.SessionCreate req) {
        return Result.ok(runtimeService.createSession(UserContext.requireUserId(), req));
    }

    @GetMapping("/sessions/{sessionId}/messages")
    public Result<List<ChatMessage>> listMessages(@PathVariable Long sessionId) {
        return Result.ok(runtimeService.listMessages(UserContext.requireUserId(), sessionId));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> deleteSession(@PathVariable Long sessionId) {
        runtimeService.deleteSession(UserContext.requireUserId(), sessionId);
        return Result.ok();
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@Valid @RequestBody RuntimeRequests.ChatStream req) {
        return runtimeService.streamChat(UserContext.requireUserId(), req);
    }
}
