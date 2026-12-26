package com.website.ai.agentlab;

import com.website.ai.agentlab.dto.AgentLabRunRequest;
import com.website.ai.agentlab.service.TeachingEmbeddingModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class AgentLabRuntimeTest {

    @Test
    void normalizesMissingRunModeToDryRun() {
        AgentLabRunRequest request = new AgentLabRunRequest(
                "agent-foundation", "学习 ChatClient", null, null, 0.2, 512, 2, 30);
        assertEquals("dry-run", request.normalizedMode());
    }

    @Test
    void teachingEmbeddingIsDeterministicAndHasFixedDimensions() {
        TeachingEmbeddingModel model = new TeachingEmbeddingModel();
        float[] first = model.embed("ChatClient 和 VectorStore");
        float[] second = model.embed("ChatClient 和 VectorStore");
        float[] different = model.embed("工具权限白名单");
        assertEquals(128, first.length);
        assertArrayEquals(first, second);
        assertNotEquals(java.util.Arrays.toString(first), java.util.Arrays.toString(different));
    }
}
