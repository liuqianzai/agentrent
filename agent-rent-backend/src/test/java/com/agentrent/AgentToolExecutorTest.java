package com.agentrent;

import com.agentrent.agent.entity.AgentTool;
import com.agentrent.agent.service.AgentToolExecutor;
import com.agentrent.common.SecretCryptoUtil;
import com.agentrent.common.UrlSafetyValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AgentToolExecutorTest {

    @Test
    void matchesKeywordsAndExecutesMockTool() {
        AgentToolExecutor executor = new AgentToolExecutor(
                null,
                new UrlSafetyValidator(),
                new SecretCryptoUtil("UnitTestSecretKeyForAesGcm2026!!"),
                new ObjectMapper());

        AgentTool tool = new AgentTool();
        tool.setName("物流查询");
        tool.setEndpointUrl("mock://tool/shipping");
        tool.setHttpMethod("POST");
        tool.setTriggerKeywords("物流,快递,时效");

        assertTrue(executor.matchesQuery(tool, "杭州寄北京的快递物流时效多久"));
        assertFalse(executor.matchesQuery(tool, "帮我审查一下这份软件外包合同"));

        String output = executor.executeSingleTool(tool, "查询快递时效");
        assertTrue(output.contains("模拟工具已响应查询"));
        assertTrue(output.contains("物流查询"));
    }
}
