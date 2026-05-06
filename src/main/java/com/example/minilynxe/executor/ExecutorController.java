package com.example.minilynxe.executor;

import com.example.minilynxe.executor.dto.ExecuteToolRequest;
import com.example.minilynxe.executor.dto.RunResultResponse;
import com.example.minilynxe.executor.dto.RunSubmitResponse;
import com.example.minilynxe.recorder.RunDetailQueryService;
import com.example.minilynxe.recorder.dto.RunDetailResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/executor")
public class ExecutorController {

    private final ExecutorFacadeService executorFacadeService;
    private final RunDetailQueryService runDetailQueryService;

    public ExecutorController(
            ExecutorFacadeService executorFacadeService,
            RunDetailQueryService runDetailQueryService
    ) {
        this.executorFacadeService = executorFacadeService;
        this.runDetailQueryService = runDetailQueryService;
    }

    @PostMapping("/executeByToolNameAsync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RunSubmitResponse executeByToolNameAsync(@RequestBody ExecuteToolRequest request) {
        return executorFacadeService.executeByToolNameAsync(request);
    }

    @PostMapping("/executeByToolNameSync")
    public RunResultResponse executeByToolNameSync(@RequestBody ExecuteToolRequest request) {
        return executorFacadeService.executeByToolNameSync(request);
    }

    @GetMapping("/details/{runId}")
    public RunDetailResponse details(@PathVariable String runId) {
        return runDetailQueryService.getRunDetail(runId);
    }
}
