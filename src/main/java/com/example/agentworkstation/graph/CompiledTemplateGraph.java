package com.example.agentworkstation.graph;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.StateGraph;

import java.util.List;

public record CompiledTemplateGraph(
        TemplateGraphDefinition definition,
        StateGraph stateGraph,
        CompiledGraph compiledGraph,
        List<String> executionNodeIds
) {

    public CompiledTemplateGraph {
        executionNodeIds = executionNodeIds == null ? List.of() : List.copyOf(executionNodeIds);
    }
}
