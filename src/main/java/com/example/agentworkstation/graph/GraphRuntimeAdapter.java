package com.example.agentworkstation.graph;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.StateGraph;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class GraphRuntimeAdapter {

    public CompiledTemplateGraph compile(
            TemplateGraphDefinition definition,
            StateGraph stateGraph
    ) {
        try {
            CompiledGraph compiledGraph = stateGraph.compile(CompileConfig.builder().build());
            return new CompiledTemplateGraph(
                    definition,
                    stateGraph,
                    compiledGraph,
                    definition.stepNodes().stream()
                            .map(TemplateGraphDefinition.StepNodeDefinition::nodeId)
                            .toList()
            );
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to compile template graph", exception);
        }
    }

    public OverAllState invoke(CompiledTemplateGraph graph, Map<String, Object> initialState) {
        RunnableConfig config = RunnableConfig.builder()
                .threadId(valueAsString(initialState, GraphStateKeys.RUN_ID))
                .build();
        return graph.compiledGraph()
                .invoke(initialState, config)
                .orElseThrow(() -> new IllegalStateException("Graph invocation returned no final state"));
    }

    private String valueAsString(Map<String, Object> state, String key) {
        if (state == null) {
            return null;
        }
        Object value = state.get(key);
        return value == null ? null : String.valueOf(value);
    }
}
