package com.agentrent;

import com.agentrent.agent.rag.QueryRewriter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QueryRewriterTest {

    @Test
    void enrichesShortFollowUpWithPriorUserTopic() {
        QueryRewriter rewriter = new QueryRewriter(null);

        assertEquals("七天无理由退货规则是什么",
                rewriter.rewrite(List.of(), "七天无理由退货规则是什么"));

        List<Map<String, String>> history = List.of(
                Map.of("role", "user", "content", "你们的跨境运费险怎么理赔"),
                Map.of("role", "assistant", "content", "退货寄回后72小时内自动理赔首重运费")
        );
        String rewritten = rewriter.rewrite(history, "那破损怎么处理");
        assertTrue(rewritten.contains("跨境运费险"));
        assertTrue(rewritten.contains("那破损怎么处理"));

        String longQuery = "请详细说明企业增值税专用发票的申请时间限制与电子邮箱发送流程以及税号填写要求";
        assertEquals(longQuery, rewriter.rewrite(history, longQuery));
    }
}
