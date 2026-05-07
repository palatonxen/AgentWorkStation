package com.example.agentworkstation.recorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GraphEventRecordRepository extends JpaRepository<GraphEventRecord, String> {

    List<GraphEventRecord> findByRunIdOrderByCreatedAtAsc(String runId);
}
