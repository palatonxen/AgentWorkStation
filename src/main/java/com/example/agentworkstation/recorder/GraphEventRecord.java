package com.example.agentworkstation.recorder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "graph_event_record")
public class GraphEventRecord {

    @Id
    private String id;

    @Column(nullable = false, length = 100)
    private String runId;

    @Column(length = 200)
    private String graphId;

    @Column(length = 200)
    private String graphNodeId;

    @Column(nullable = false, length = 100)
    private String eventType;

    @Lob
    private String stateBeforeJson;

    @Lob
    private String stateDeltaJson;

    @Lob
    private String stateAfterJson;

    @Column(length = 200)
    private String checkpointId;

    @Column(length = 4000)
    private String errorMessage;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public String getId() {
        return id;
    }

    public String getRunId() {
        return runId;
    }

    public void setRunId(String runId) {
        this.runId = runId;
    }

    public String getGraphId() {
        return graphId;
    }

    public void setGraphId(String graphId) {
        this.graphId = graphId;
    }

    public String getGraphNodeId() {
        return graphNodeId;
    }

    public void setGraphNodeId(String graphNodeId) {
        this.graphNodeId = graphNodeId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getStateBeforeJson() {
        return stateBeforeJson;
    }

    public void setStateBeforeJson(String stateBeforeJson) {
        this.stateBeforeJson = stateBeforeJson;
    }

    public String getStateDeltaJson() {
        return stateDeltaJson;
    }

    public void setStateDeltaJson(String stateDeltaJson) {
        this.stateDeltaJson = stateDeltaJson;
    }

    public String getStateAfterJson() {
        return stateAfterJson;
    }

    public void setStateAfterJson(String stateAfterJson) {
        this.stateAfterJson = stateAfterJson;
    }

    public String getCheckpointId() {
        return checkpointId;
    }

    public void setCheckpointId(String checkpointId) {
        this.checkpointId = checkpointId;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
