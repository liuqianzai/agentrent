package com.agentrent;

import com.agentrent.agent.rag.EmbeddingCodec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmbeddingCodecTest {

    @Test
    void encodeDecodeRoundTripAndCosine() {
        float[] v1 = {0.6f, 0.8f, 0.0f};
        byte[] bytes = EmbeddingCodec.encode(v1);
        assertNotNull(bytes);
        assertEquals(12, bytes.length);

        float[] decoded = EmbeddingCodec.decode(bytes);
        assertArrayEquals(v1, decoded, 1e-6f);

        assertEquals(1.0, EmbeddingCodec.cosineSimilarity(v1, decoded), 1e-6);
        assertEquals(0.0, EmbeddingCodec.cosineSimilarity(v1, new float[]{0f, 0f, 1f}), 1e-6);
    }
}
