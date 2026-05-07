package com.example.agentworkstation.recorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ThinkActRecordRepository extends JpaRepository<ThinkActRecord, String> {

    List<ThinkActRecord> findByRunIdOrderByRoundIndexAscStartedAtAsc(String runId);
}
