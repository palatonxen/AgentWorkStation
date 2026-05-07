package com.example.agentworkstation.recorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ToolCallRecordRepository extends JpaRepository<ToolCallRecord, String> {

    List<ToolCallRecord> findByRunIdOrderByCalledAtAsc(String runId);

    List<ToolCallRecord> findByStepRunIdOrderByCalledAtAsc(String stepRunId);
}
