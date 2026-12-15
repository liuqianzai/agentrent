package com.agentrent;

import com.agentrent.agent.rag.TextChunker;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextChunkerTest {

    @Test
    void splitsLongTextWithOverlap() {
        String p1 = "第一段关于退款政策的说明：".repeat(20);
        String p2 = "第二段关于API调用限流的说明：".repeat(20);
        List<String> chunks = TextChunker.split(p1 + "\n\n" + p2, 300, 50);

        assertTrue(chunks.size() >= 3);
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 300);
            assertFalse(chunk.isBlank());
        }
    }
}
