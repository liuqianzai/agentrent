package com.agentrent;

import com.agentrent.agent.entity.AgentKnowledgeChunk;
import com.agentrent.agent.rag.EmbeddingCodec;
import com.agentrent.agent.rag.HybridKnowledgeRetriever;
import com.agentrent.agent.rag.RetrievedChunk;
import com.agentrent.common.LocalCacheStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HybridKnowledgeRetrieverTest {

    @Test
    void ranksWithVectorAndKeywordFallback() {
        HybridKnowledgeRetriever retriever = new HybridKnowledgeRetriever(null, new LocalCacheStore(), null);

        AgentKnowledgeChunk c1 = new AgentKnowledgeChunk();
        c1.setId(1L);
        c1.setDocId(10L);
        c1.setChunkIndex(1);
        c1.setContent("平台支持包月订阅和按次计费，新用户赠送免费试用次数。");
        c1.setEmbeddingBlob(EmbeddingCodec.encode(new float[]{0.9f, 0.1f}));

        AgentKnowledgeChunk c2 = new AgentKnowledgeChunk();
        c2.setId(2L);
        c2.setDocId(10L);
        c2.setChunkIndex(2);
        c2.setContent("定制需求订单采用平台积分托管担保机制，验收通过后自动放款。");
        c2.setEmbeddingBlob(EmbeddingCodec.encode(new float[]{0.1f, 0.9f}));

        List<RetrievedChunk> hybridHits = retriever.rankChunks(
                List.of(c1, c2), new float[]{0.05f, 0.95f}, "资金托管验收", 2);
        assertFalse(hybridHits.isEmpty());
        assertEquals(2L, hybridHits.get(0).chunkId());

        List<RetrievedChunk> kwOnlyHits = retriever.rankChunks(
                List.of(c1, c2), null, "包月订阅免费试用", 2);
        assertFalse(kwOnlyHits.isEmpty());
        assertEquals(1L, kwOnlyHits.get(0).chunkId());
    }
}
