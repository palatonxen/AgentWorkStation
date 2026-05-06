package com.example.minilynxe.recorder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentRunRepository extends JpaRepository<AgentRun, String> {

    List<AgentRun> findByParentRunIdOrderByStartedAtAsc(String parentRunId);
}
