package com.agentrent.agent.controller;

import com.agentrent.agent.dto.AgentSaveDto;
import com.agentrent.agent.dto.AgentStatusDto;
import com.agentrent.agent.dto.AgentToolSaveDto;
import com.agentrent.agent.entity.AgentInfo;
import com.agentrent.agent.entity.AgentKnowledgeChunk;
import com.agentrent.agent.entity.AgentKnowledgeDoc;
import com.agentrent.agent.entity.AgentTool;
import com.agentrent.agent.service.AgentService;
import com.agentrent.agent.service.KnowledgeService;
import com.agentrent.agent.vo.AgentDetailVo;
import com.agentrent.agent.vo.AgentMarketVo;
import com.agentrent.agent.vo.SellerAnalyticsVo;
import com.agentrent.common.PageResult;
import com.agentrent.common.Result;
import com.agentrent.common.UserContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 智能体集市与卖家创作接口
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;
    private final KnowledgeService knowledgeService;

    @GetMapping("/agents/market")
    public Result<PageResult<AgentMarketVo>> listMarket(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String runtimeType,
            @RequestParam(defaultValue = "hot") String sortBy,
            @RequestParam(defaultValue = "1") long pageNum,
            @RequestParam(defaultValue = "12") long pageSize) {
        return Result.ok(agentService.listMarketAgents(keyword, category, runtimeType, sortBy, pageNum, pageSize));
    }

    @GetMapping("/agents/{id}")
    public Result<AgentDetailVo> getPublicDetail(@PathVariable Long id) {
        return Result.ok(agentService.getPublicDetail(id, UserContext.getUserId()));
    }

    @GetMapping("/seller/agents")
    public Result<List<AgentInfo>> listSellerAgents() {
        return Result.ok(agentService.listSellerAgents(UserContext.requireUserId()));
    }

    @GetMapping("/seller/agents/{id}")
    public Result<AgentInfo> getSellerDetail(@PathVariable Long id) {
        return Result.ok(agentService.getSellerAgentDetail(id, UserContext.requireUserId()));
    }

    @PostMapping("/seller/agents")
    public Result<AgentInfo> createAgent(@Valid @RequestBody AgentSaveDto dto) {
        return Result.ok(agentService.createAgent(UserContext.requireUserId(), dto));
    }

    @PutMapping("/seller/agents/{id}")
    public Result<AgentInfo> updateAgent(@PathVariable Long id, @Valid @RequestBody AgentSaveDto dto) {
        return Result.ok(agentService.updateAgent(id, UserContext.requireUserId(), dto));
    }

    @PutMapping("/seller/agents/{id}/status")
    public Result<AgentInfo> updateStatus(@PathVariable Long id, @Valid @RequestBody AgentStatusDto dto) {
        return Result.ok(agentService.updateStatus(id, UserContext.requireUserId(), dto.getStatus()));
    }

    @PostMapping("/seller/agents/{id}/knowledge")
    public Result<AgentKnowledgeDoc> uploadKnowledge(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return Result.ok(knowledgeService.uploadDocument(id, UserContext.requireUserId(), file));
    }

    @GetMapping("/seller/agents/{id}/knowledge")
    public Result<List<AgentKnowledgeDoc>> listKnowledge(@PathVariable Long id) {
        return Result.ok(knowledgeService.listDocuments(id, UserContext.requireUserId()));
    }

    @GetMapping("/seller/knowledge/{docId}/chunks")
    public Result<List<AgentKnowledgeChunk>> listChunks(@PathVariable Long docId) {
        return Result.ok(knowledgeService.listChunks(docId, UserContext.requireUserId()));
    }

    @DeleteMapping("/seller/knowledge/{docId}")
    public Result<Void> deleteKnowledge(@PathVariable Long docId) {
        knowledgeService.deleteDocument(docId, UserContext.requireUserId());
        return Result.ok();
    }

    @GetMapping("/seller/analytics")
    public Result<SellerAnalyticsVo> getSellerAnalytics() {
        return Result.ok(agentService.getSellerAnalytics(UserContext.requireUserId()));
    }

    @GetMapping("/seller/agents/{id}/tools")
    public Result<List<AgentTool>> listTools(@PathVariable Long id) {
        return Result.ok(agentService.listAgentTools(id, UserContext.requireUserId()));
    }

    @PostMapping("/seller/agents/{id}/tools")
    public Result<AgentTool> createTool(@PathVariable Long id, @Valid @RequestBody AgentToolSaveDto dto) {
        return Result.ok(agentService.createAgentTool(id, UserContext.requireUserId(), dto));
    }

    @DeleteMapping("/seller/tools/{toolId}")
    public Result<Void> deleteTool(@PathVariable Long toolId) {
        agentService.deleteAgentTool(toolId, UserContext.requireUserId());
        return Result.ok();
    }
}
