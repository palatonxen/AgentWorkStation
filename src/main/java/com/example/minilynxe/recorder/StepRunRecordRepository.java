package com.example.minilynxe.recorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StepRunRecordRepository extends JpaRepository<StepRunRecord, String> {

    List<StepRunRecord> findByRunIdOrderByStepOrderAscStartedAtAsc(String runId);
}
