package com.agentrent.agent.rag;

/**
 * 知识库检索命中片段（计算/检索结果）
 */
public record RetrievedChunk(Long chunkId, Long docId, Integer chunkIndex, String content, double score) {
}
