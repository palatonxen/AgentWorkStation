package com.example.agentworkstation.publish;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PublishedFuncAgentRepository extends JpaRepository<PublishedFuncAgent, String> {

    boolean existsByServiceGroupAndToolName(String serviceGroup, String toolName);

    long countByServiceGroupAndToolName(String serviceGroup, String toolName);

    Optional<PublishedFuncAgent> findByServiceGroupAndToolName(String serviceGroup, String toolName);

    Optional<PublishedFuncAgent> findByServiceGroupAndToolNameAndEnabledTrue(String serviceGroup, String toolName);
}
