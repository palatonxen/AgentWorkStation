package com.example.agentworkstation.template;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FuncAgentTemplateRepository extends JpaRepository<FuncAgentTemplate, String> {

    Optional<FuncAgentTemplate> findFirstByName(String name);

    long countByName(String name);
}
