package com.example.agentworkstation.publish;

import com.example.agentworkstation.exception.BadRequestException;
import com.example.agentworkstation.exception.NotFoundException;
import com.example.agentworkstation.publish.dto.PublishAgentRequest;
import com.example.agentworkstation.publish.dto.PublishedAgentResponse;
import com.example.agentworkstation.publish.dto.SetPublishedAgentEnabledRequest;
import com.example.agentworkstation.template.FuncAgentTemplateRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;

@Service
public class PublishedFuncAgentService {

    private final PublishedFuncAgentRepository publishedAgentRepository;
    private final FuncAgentTemplateRepository templateRepository;
    private final ObjectMapper objectMapper;

    public PublishedFuncAgentService(
            PublishedFuncAgentRepository publishedAgentRepository,
            FuncAgentTemplateRepository templateRepository,
            ObjectMapper objectMapper
    ) {
        this.publishedAgentRepository = publishedAgentRepository;
        this.templateRepository = templateRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PublishedAgentResponse publish(PublishAgentRequest request) {
        validatePublishRequest(request);

        PublishedFuncAgent agent = new PublishedFuncAgent();
        agent.setTemplateId(request.templateId().trim());
        agent.setServiceGroup(request.serviceGroup().trim());
        agent.setToolName(request.toolName().trim());
        agent.setDescription(request.description());
        agent.setParameterSchemaJson(trimToNull(request.parameterSchemaJson()));
        agent.setEnabled(request.enabled() == null ? true : request.enabled());

        return toResponse(publishedAgentRepository.save(agent));
    }

    @Transactional(readOnly = true)
    public List<PublishedAgentResponse> list() {
        return publishedAgentRepository.findAll().stream()
                .sorted(Comparator.comparing(PublishedFuncAgent::getPublishedAt).reversed())
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PublishedAgentResponse get(String id) {
        return toResponse(findById(id));
    }

    @Transactional
    public PublishedAgentResponse setEnabled(String id, SetPublishedAgentEnabledRequest request) {
        if (request == null || request.enabled() == null) {
            throw new BadRequestException("enabled is required");
        }

        PublishedFuncAgent agent = findById(id);
        agent.setEnabled(request.enabled());
        return toResponse(publishedAgentRepository.save(agent));
    }

    @Transactional
    public void delete(String id) {
        PublishedFuncAgent agent = findById(id);
        publishedAgentRepository.delete(agent);
    }

    @Transactional(readOnly = true)
    public PublishedFuncAgent findEnabledByServiceGroupAndToolName(String serviceGroup, String toolName) {
        if (!StringUtils.hasText(serviceGroup)) {
            throw new BadRequestException("serviceGroup is required");
        }
        if (!StringUtils.hasText(toolName)) {
            throw new BadRequestException("toolName is required");
        }

        return publishedAgentRepository
                .findByServiceGroupAndToolNameAndEnabledTrue(serviceGroup.trim(), toolName.trim())
                .orElseThrow(() -> new NotFoundException(
                        "Published agent not found: " + serviceGroup + "." + toolName
                ));
    }

    private PublishedFuncAgent findById(String id) {
        return publishedAgentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Published agent not found: " + id));
    }

    private void validatePublishRequest(PublishAgentRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (!StringUtils.hasText(request.templateId())) {
            throw new BadRequestException("templateId is required");
        }
        if (!templateRepository.existsById(request.templateId().trim())) {
            throw new NotFoundException("Template not found: " + request.templateId());
        }
        if (!StringUtils.hasText(request.serviceGroup())) {
            throw new BadRequestException("serviceGroup is required");
        }
        if (!StringUtils.hasText(request.toolName())) {
            throw new BadRequestException("toolName is required");
        }

        String serviceGroup = request.serviceGroup().trim();
        String toolName = request.toolName().trim();
        if (publishedAgentRepository.existsByServiceGroupAndToolName(serviceGroup, toolName)) {
            throw new BadRequestException("Published agent already exists: " + serviceGroup + "." + toolName);
        }

        validateParameterSchemaJson(request.parameterSchemaJson());
    }

    private void validateParameterSchemaJson(String parameterSchemaJson) {
        if (!StringUtils.hasText(parameterSchemaJson)) {
            return;
        }
        try {
            objectMapper.readTree(parameterSchemaJson);
        } catch (Exception exception) {
            throw new BadRequestException("parameterSchemaJson must be valid JSON");
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private PublishedAgentResponse toResponse(PublishedFuncAgent agent) {
        return new PublishedAgentResponse(
                agent.getId(),
                agent.getTemplateId(),
                agent.getToolName(),
                agent.getServiceGroup(),
                agent.getDescription(),
                agent.getParameterSchemaJson(),
                agent.getEnabled(),
                agent.getPublishedAt(),
                agent.getUpdatedAt()
        );
    }
}
