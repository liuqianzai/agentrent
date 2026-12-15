package com.agentrent.agent.rag;

import com.agentrent.agent.entity.AgentKnowledgeChunk;
import com.agentrent.agent.mapper.AgentKnowledgeChunkMapper;
import com.agentrent.common.CacheStore;
import com.agentrent.runtime.service.LlmGatewayClient;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * MySQL 存储 + 内存精确向量与关键词 RRF 混合检索实现
 */
@Component
@RequiredArgsConstructor
public class HybridKnowledgeRetriever implements KnowledgeRetriever {

    private static final int RRF_K = 60;
    private static final String CHUNK_CACHE_PREFIX = "agent:chunks:";

    private final AgentKnowledgeChunkMapper chunkMapper;
    private final CacheStore cacheStore;
    private final LlmGatewayClient llmGatewayClient;

    @Override
    @SuppressWarnings("unchecked")
    public List<RetrievedChunk> retrieve(Long agentId, String query, int topK) {
        if (agentId == null || !StringUtils.hasText(query) || topK <= 0) {
            return List.of();
        }
        String cacheKey = CHUNK_CACHE_PREFIX + agentId;
        List<AgentKnowledgeChunk> chunks = cacheStore.get(cacheKey, List.class);
        if (chunks == null) {
            chunks = chunkMapper.selectList(
                    new LambdaQueryWrapper<AgentKnowledgeChunk>()
                            .eq(AgentKnowledgeChunk::getAgentId, agentId)
                            .orderByAsc(AgentKnowledgeChunk::getDocId, AgentKnowledgeChunk::getChunkIndex));
            cacheStore.set(cacheKey, chunks, Duration.ofMinutes(10));
        }
        if (chunks.isEmpty()) {
            return List.of();
        }

        boolean hasVector = chunks.stream()
                .anyMatch(c -> c.getEmbeddingBlob() != null && c.getEmbeddingBlob().length > 0);
        float[] queryVector = hasVector ? llmGatewayClient.createEmbedding(query) : null;

        List<RetrievedChunk> ranked = rankChunks(chunks, queryVector, query, topK);
        if (ranked.isEmpty() && queryVector == null) {
            List<AgentKnowledgeChunk> ftHits = chunkMapper.searchByFullText(agentId, query, topK);
            for (int i = 0; i < ftHits.size(); i++) {
                AgentKnowledgeChunk c = ftHits.get(i);
                ranked.add(new RetrievedChunk(c.getId(), c.getDocId(), c.getChunkIndex(), c.getContent(), 1.0 / (i + 1)));
            }
        }
        return ranked;
    }

    public void evictCache(Long agentId) {
        cacheStore.delete(CHUNK_CACHE_PREFIX + agentId);
    }

    public List<RetrievedChunk> rankChunks(List<AgentKnowledgeChunk> chunks, float[] queryVector, String query, int topK) {
        List<ScoredChunk> vecList = new ArrayList<>();
        List<ScoredChunk> kwList = new ArrayList<>();
        Set<String> queryTerms = tokenize(query);

        for (AgentKnowledgeChunk chunk : chunks) {
            if (queryVector != null && chunk.getEmbeddingBlob() != null && chunk.getEmbeddingBlob().length > 0) {
                float[] chunkVec = EmbeddingCodec.decode(chunk.getEmbeddingBlob());
                double cos = EmbeddingCodec.cosineSimilarity(queryVector, chunkVec);
                if (cos > 0) {
                    vecList.add(new ScoredChunk(chunk, cos));
                }
            }
            double kwScore = keywordScore(chunk.getContent(), query, queryTerms);
            if (kwScore > 0) {
                kwList.add(new ScoredChunk(chunk, kwScore));
            }
        }

        vecList.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());
        kwList.sort(Comparator.comparingDouble(ScoredChunk::score).reversed());

        if (vecList.isEmpty() && kwList.isEmpty()) {
            return List.of();
        }

        Map<Long, Double> rrfScores = new HashMap<>();
        Map<Long, AgentKnowledgeChunk> chunkMap = new HashMap<>();

        for (int i = 0; i < vecList.size(); i++) {
            AgentKnowledgeChunk c = vecList.get(i).chunk();
            Long key = chunkKey(c, i);
            chunkMap.put(key, c);
            rrfScores.merge(key, 1.0 / (RRF_K + i + 1), Double::sum);
        }
        for (int i = 0; i < kwList.size(); i++) {
            AgentKnowledgeChunk c = kwList.get(i).chunk();
            Long key = chunkKey(c, i);
            chunkMap.put(key, c);
            rrfScores.merge(key, 1.0 / (RRF_K + i + 1), Double::sum);
        }

        return rrfScores.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(topK)
                .map(e -> {
                    AgentKnowledgeChunk c = chunkMap.get(e.getKey());
                    return new RetrievedChunk(c.getId(), c.getDocId(), c.getChunkIndex(), c.getContent(), e.getValue());
                })
                .toList();
    }

    private Long chunkKey(AgentKnowledgeChunk chunk, int fallbackIndex) {
        return chunk.getId() != null ? chunk.getId() : (long) System.identityHashCode(chunk) + fallbackIndex;
    }

    private double keywordScore(String content, String rawQuery, Set<String> terms) {
        if (!StringUtils.hasText(content) || terms.isEmpty()) {
            return 0.0;
        }
        String lowerContent = content.toLowerCase(Locale.ROOT);
        double score = 0.0;
        String cleanQuery = rawQuery.trim().toLowerCase(Locale.ROOT);
        if (cleanQuery.length() >= 2 && lowerContent.contains(cleanQuery)) {
            score += 5.0;
        }
        for (String term : terms) {
            if (lowerContent.contains(term)) {
                score += term.length() >= 2 ? 1.5 : 0.4;
            }
        }
        return score;
    }

    private Set<String> tokenize(String text) {
        Set<String> tokens = new LinkedHashSet<>();
        String lower = text.toLowerCase(Locale.ROOT).trim();
        for (String word : lower.split("[\\s\\p{Punct}]+")) {
            if (word.length() >= 2) {
                tokens.add(word);
            }
        }
        String compact = lower.replaceAll("[\\s\\p{Punct}]+", "");
        for (int i = 0; i < compact.length() - 1; i++) {
            tokens.add(compact.substring(i, i + 2));
        }
        return tokens;
    }

    private record ScoredChunk(AgentKnowledgeChunk chunk, double score) {
    }
}
