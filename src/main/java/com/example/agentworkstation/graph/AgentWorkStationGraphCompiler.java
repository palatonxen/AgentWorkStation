package com.example.agentworkstation.graph;

import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncEdgeAction;
import com.example.agentworkstation.template.FuncAgentStep;
import com.example.agentworkstation.template.FuncAgentTemplate;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class AgentWorkStationGraphCompiler {

    private static final String GRAPH_VERSION = "draft";
    private static final String FINAL_NODE_ID = "final";

    private final StepNodeFactory stepNodeFactory;
    private final GraphRuntimeAdapter graphRuntimeAdapter;

    public AgentWorkStationGraphCompiler(StepNodeFactory stepNodeFactory, GraphRuntimeAdapter graphRuntimeAdapter) {
        this.stepNodeFactory = stepNodeFactory;
        this.graphRuntimeAdapter = graphRuntimeAdapter;
    }

    public CompiledTemplateGraph compile(FuncAgentTemplate template) {
        if (template == null) {
            throw new IllegalArgumentException("template is required");
        }

        // 模板中的 Step 是业务定义；Graph 节点是运行时定义。
        // 这里按 stepOrder 排序并生成稳定 nodeId，详情页才能稳定展示执行轨迹。
        List<TemplateGraphDefinition.StepNodeDefinition> stepNodes = template.getSteps().stream()
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(FuncAgentStep::getStepOrder))
                .map(step -> new TemplateGraphDefinition.StepNodeDefinition(nodeId(step), step))
                .toList();

        TemplateGraphDefinition definition = new TemplateGraphDefinition(
                graphId(template),
                GRAPH_VERSION,
                template.getId(),
                template.getName(),
                stepNodes,
                FINAL_NODE_ID
        );

        StateGraph stateGraph = new StateGraph(
                definition.graphId(),
                KeyStrategy.builder()
                        .defaultStrategy(KeyStrategy.REPLACE)
                        // stepResults 按节点合并，messages 按顺序追加；其他状态默认覆盖。
                        .addStrategy(GraphStateKeys.STEP_RESULTS, KeyStrategy.MERGE)
                        .addStrategy(GraphStateKeys.MESSAGES, KeyStrategy.APPEND)
                        .build()
        );

        try {
            for (TemplateGraphDefinition.StepNodeDefinition stepNode : stepNodes) {
                stateGraph.addNode(stepNode.nodeId(), stepNodeFactory.createStepNode(definition, stepNode));
            }
            stateGraph.addNode(definition.finalNodeId(), stepNodeFactory.createFinalNode(definition));

            if (stepNodes.isEmpty()) {
                stateGraph.addEdge(StateGraph.START, definition.finalNodeId());
            } else {
                stateGraph.addEdge(StateGraph.START, stepNodes.get(0).nodeId());
                for (int i = 0; i < stepNodes.size(); i++) {
                    stateGraph.addConditionalEdges(
                            stepNodes.get(i).nodeId(),
                            // terminateTool 会把 FINISHED 写入 state，后续边直接跳到 END。
                            AsyncEdgeAction.edge_async(state ->
                                    state.value(GraphStateKeys.FINISHED, false) ? "end" : "next"),
                            Map.of(
                                    "end", StateGraph.END,
                                    "next", nextNodeId(definition, stepNodes, i)
                            )
                    );
                }
            }
            stateGraph.addEdge(definition.finalNodeId(), StateGraph.END);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to build template graph", exception);
        }

        return graphRuntimeAdapter.compile(definition, stateGraph);
    }

    private String nodeId(FuncAgentStep step) {
        Integer order = step.getStepOrder();
        if (order == null) {
            throw new IllegalArgumentException("stepOrder is required");
        }
        return "step_" + order;
    }

    private String nextNodeId(TemplateGraphDefinition definition,
                              List<TemplateGraphDefinition.StepNodeDefinition> stepNodes,
                              int currentIndex) {
        if (currentIndex >= stepNodes.size() - 1) {
            return definition.finalNodeId();
        }
        return stepNodes.get(currentIndex + 1).nodeId();
    }

    private String graphId(FuncAgentTemplate template) {
        return "template-" + (template.getId() == null ? "draft" : template.getId());
    }
}
