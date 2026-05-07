package com.example.agentworkstation.publish;

import com.example.agentworkstation.publish.dto.PublishAgentRequest;
import com.example.agentworkstation.publish.dto.PublishedAgentResponse;
import com.example.agentworkstation.publish.dto.SetPublishedAgentEnabledRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/published-agents")
public class PublishController {

    private final PublishedFuncAgentService publishedAgentService;

    public PublishController(PublishedFuncAgentService publishedAgentService) {
        this.publishedAgentService = publishedAgentService;
    }

    @PostMapping
    public ResponseEntity<PublishedAgentResponse> publish(@RequestBody PublishAgentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(publishedAgentService.publish(request));
    }

    @GetMapping
    public List<PublishedAgentResponse> list() {
        return publishedAgentService.list();
    }

    @GetMapping("/{id}")
    public PublishedAgentResponse get(@PathVariable String id) {
        return publishedAgentService.get(id);
    }

    @PatchMapping("/{id}/enabled")
    public PublishedAgentResponse setEnabled(
            @PathVariable String id,
            @RequestBody SetPublishedAgentEnabledRequest request
    ) {
        return publishedAgentService.setEnabled(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        publishedAgentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
