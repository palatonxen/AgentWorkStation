package com.example.agentworkstation.recorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ModelTurnRecordRepository extends JpaRepository<ModelTurnRecord, String> {

    List<ModelTurnRecord> findByRunIdOrderByRoundIndexAscStartedAtAsc(String runId);
}
