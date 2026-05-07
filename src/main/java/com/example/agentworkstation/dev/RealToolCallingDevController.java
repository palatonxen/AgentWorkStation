package com.example.agentworkstation.dev;

import com.example.agentworkstation.llm.RealToolCallingRequest;
import com.example.agentworkstation.llm.RealToolCallingResult;
import com.example.agentworkstation.llm.RealToolCallingService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dev/real-tool-calling")
public class RealToolCallingDevController {

    private final ObjectProvider<RealToolCallingService> realToolCallingServiceProvider;

    public RealToolCallingDevController(ObjectProvider<RealToolCallingService> realToolCallingServiceProvider) {
        this.realToolCallingServiceProvider = realToolCallingServiceProvider;
    }

    @PostMapping("/calculate")
    public RealToolCallingResult calculate(@RequestBody RealToolCallingRequest request) {
        RealToolCallingService realToolCallingService = realToolCallingServiceProvider.getIfAvailable();
        if (realToolCallingService == null) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Real tool calling is unavailable because ChatModel is not configured"
            );
        }
        return realToolCallingService.calculate(request);
    }
}
