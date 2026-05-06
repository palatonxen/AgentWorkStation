package com.example.minilynxe.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.example.minilynxe.recorder.GraphEventRecord;
import com.example.minilynxe.recorder.GraphEventRecordRepository;
import com.example.minilynxe.runtime.InvocationSnapshot;
import com.example.minilynxe.runtime.RequestSource;
import com.example.minilynxe.template.FuncAgentStep;
import com.example.minilynxe.template.FuncAgentTemplate;
import com.example.minilynxe.template.FuncAgentTemplateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MiniLynxeGraphCompilerTests {

    @Autowired
    private MiniLynxeGraphCompiler graphCompiler;

    @Autowired
    private GraphStateFactory graphStateFactory;

    @Autowired
    private GraphRuntimeAdapter graphRuntimeAdapter;

    @Autowired
    private FuncAgentTemplateRepository templateRepository;

    @Autowired
    private GraphEventRecordRepository graphEventRecordRepository;

    @Test
    void compilesAndRunsSequentialTemplateGraph() {
        FuncAgentTemplate template = templateRepository.save(threeStepTemplate());
        String runId = UUID.randomUUID().toString();
        InvocationSnapshot snapshot = new InvocationSnapshot(
                runId,
                runId,
                null,
                runId,
                0,
                RequestSource.UI,
                "conversation-graph-1",
                "upload-graph-1",
                "run the compiled graph",
                Map.of("topic", "graph compiler"),
                template.getId(),
                template.getName(),
                null,
                null,
                null,
                null
        );

        CompiledTemplateGraph graph = graphCompiler.compile(template);
        Map<String, Object> initialState = graphStateFactory.createInitialState(snapshot);
        OverAllState finalState = graphRuntimeAdapter.invoke(graph, initialState);

        assertThat(graph.definition().stepNodes())
                .extracting(TemplateGraphDefinition.StepNodeDefinition::nodeId)
                .containsExactly("step_1", "step_2", "step_3");
        assertThat(initialState).containsKeys(
                GraphStateKeys.RUN_ID,
                GraphStateKeys.ROOT_RUN_ID,
                GraphStateKeys.REQUEST_SOURCE,
                GraphStateKeys.CONVERSATION_ID,
                GraphStateKeys.UPLOAD_KEY,
                GraphStateKeys.INPUT_PARAMS,
                GraphStateKeys.STEP_RESULTS,
                GraphStateKeys.MESSAGES,
                GraphStateKeys.FINAL_RESULT,
                GraphStateKeys.FINISHED
        );
        assertThat(initialState.get(GraphStateKeys.REQUEST_SOURCE)).isEqualTo("UI");
        assertThat(initialState.get(GraphStateKeys.CONVERSATION_ID)).isEqualTo("conversation-graph-1");
        assertThat(initialState.get(GraphStateKeys.UPLOAD_KEY)).isEqualTo("upload-graph-1");

        Map<String, Object> stepResults = finalState.value(GraphStateKeys.STEP_RESULTS, Map.of());
        assertThat(stepResults.keySet()).contains("step_1", "step_2", "step_3");
        assertThat(finalState.value(GraphStateKeys.FINISHED, false)).isTrue();
        assertThat(finalState.value(GraphStateKeys.FINAL_RESULT, "")).isNotBlank();

        List<GraphEventRecord> events = graphEventRecordRepository.findByRunIdOrderByCreatedAtAsc(runId);
        assertThat(events)
                .extracting(GraphEventRecord::getGraphNodeId)
                .containsExactly("step_1", "step_2", "step_3", "final");
        assertThat(events)
                .extracting(GraphEventRecord::getEventType)
                .containsOnly("NODE_EXECUTION");
        assertThat(events)
                .allSatisfy(event -> assertThat(event.getStateAfterJson()).isNotBlank());
    }

    private FuncAgentTemplate threeStepTemplate() {
        FuncAgentTemplate template = new FuncAgentTemplate();
        template.setName("Graph Compiler Template " + UUID.randomUUID());
        template.setDescription("Template used by graph compiler tests");
        template.setOutputSpec("Final answer");
        template.setMaxStepsPerAgent(3);
        template.addStep(step(2, "second-agent"));
        template.addStep(step(1, "first-agent"));
        template.addStep(step(3, "third-agent"));
        return template;
    }

    private FuncAgentStep step(int order, String agentName) {
        FuncAgentStep step = new FuncAgentStep();
        step.setStepOrder(order);
        step.setAgentName(agentName);
        step.setInstruction("Invoke " + agentName);
        step.setModelName("qwen-plus");
        step.setExpectedOutput("placeholder");
        step.setAllowedToolKeys(List.of());
        return step;
    }
}
