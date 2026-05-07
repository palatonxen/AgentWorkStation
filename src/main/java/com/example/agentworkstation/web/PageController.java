package com.example.agentworkstation.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class PageController {

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/templates")
    public String templates() {
        return "templates/list";
    }

    @GetMapping("/templates/new")
    public String newTemplate() {
        return "templates/new";
    }

    @GetMapping("/templates/{id}")
    public String templateDetail(@PathVariable String id) {
        return "templates/detail";
    }

    @GetMapping("/published-agents")
    public String publishedAgents() {
        return "published-agents/list";
    }

    @GetMapping("/published-agents/new")
    public String newPublishedAgent() {
        return "published-agents/new";
    }

    @GetMapping("/runs/new")
    public String newRun() {
        return "runs/new";
    }

    @GetMapping("/runs/{runId}")
    public String runDetail(@PathVariable String runId) {
        return "runs/detail";
    }
}
