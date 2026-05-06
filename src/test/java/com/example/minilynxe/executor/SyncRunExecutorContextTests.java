package com.example.minilynxe.executor;

import com.example.minilynxe.recorder.AgentRun;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.runtime.MiniExecutionContext;
import com.example.minilynxe.runtime.RequestSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SyncRunExecutorContextTests {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void restoresContextFromInvocationSnapshotWithoutLosingRequestFields() throws Exception {
        InvocationSnapshot snapshot = new InvocationSnapshot(
                "run-1",
                "root-1",
                "parent-1",
                "current-1",
                2,
                RequestSource.UI,
                "conversation-1",
                "upload-1",
                "user input",
                Map.of("topic", "graph"),
                "template-1",
                "Template",
                "published-1",
                "svc",
                "tool",
                "tool-call-1"
        );
        AgentRun run = new AgentRun();
        run.setId("run-1");
        run.setRootRunId("root-fallback");
        run.setTemplateId("template-fallback");
        run.setTemplateName("Template Fallback");
        run.setInvocationSnapshotJson(objectMapper.writeValueAsString(snapshot));

        SyncRunExecutor executor = new SyncRunExecutor(null, null, null, objectMapper);

        MiniExecutionContext context = executor.toContext(run);

        assertThat(context.getRequestSource()).isEqualTo(RequestSource.UI);
        assertThat(context.getConversationId()).isEqualTo("conversation-1");
        assertThat(context.getUploadKey()).isEqualTo("upload-1");
        assertThat(context.getToolCallId()).isEqualTo("tool-call-1");
        assertThat(context.getInputParams()).containsEntry("topic", "graph");
        assertThat(context.getRootRunId()).isEqualTo("root-1");
    }
}
