package com.agentrent.agent.rag;

import java.util.List;

/**
 * 知识库检索统一接口（便于未来平滑切换独立向量库）
 */
public interface KnowledgeRetriever {

    List<RetrievedChunk> retrieve(Long agentId, String query, int topK);
}
