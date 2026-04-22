package com.taskmanager.controller;

import com.taskmanager.dto.response.PrioritySuggestionDTO;
import com.taskmanager.service.LLMService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/llm")
@RequiredArgsConstructor
@Slf4j
public class LLMController {

    private final LLMService llmService;

    @PostMapping("/suggest-priority/{taskId}")
    public Mono<ResponseEntity<PrioritySuggestionDTO>> suggestPriority(@PathVariable UUID taskId) {
        log.info("POST /api/v1/llm/suggest-priority/{}", taskId);
        return llmService.suggestPriority(taskId)
                .map(ResponseEntity::ok)
                .onErrorReturn(ResponseEntity.status(503)
                        .body(new PrioritySuggestionDTO("MEDIUM", "LLM сервис недоступен")));
    }

    @PostMapping("/decompose/{taskId}")
    public Mono<ResponseEntity<Map<String, Object>>> decomposeTask(@PathVariable UUID taskId) {
        log.info("POST /api/v1/llm/decompose/{}", taskId);
        return llmService.decomposeTask(taskId)
                .map(subtasks -> {
                    Map<String, Object> response = Map.of(
                            "subtasks", subtasks,
                            "count", subtasks.size()
                    );
                    return ResponseEntity.ok(response);
                })
                .onErrorReturn(ResponseEntity.status(503)
                        .body(Map.of("error", "LLM сервис недоступен", "subtasks", List.of())));
    }

    @PostMapping("/suggest-category/{taskId}")
    public Mono<ResponseEntity<Map<String, Object>>> suggestCategory(@PathVariable UUID taskId) {
        log.info("POST /api/v1/llm/suggest-category/{}", taskId);
        return llmService.suggestCategory(taskId)
                .map(ResponseEntity::ok)
                .onErrorReturn(ResponseEntity.status(503)
                        .body(Map.of("error", "LLM сервис недоступен", "category", "Общее")));
    }

    @GetMapping("/workload-summary")
    public Mono<ResponseEntity<Map<String, Object>>> getWorkloadSummary() {
        log.info("GET /api/v1/llm/workload-summary");
        return llmService.generateWorkloadSummary()
                .map(ResponseEntity::ok)
                .onErrorReturn(ResponseEntity.status(503)
                        .body(Map.of(
                                "error", "LLM сервис недоступен",
                                "summary", "Не удалось получить аналитику нагрузки",
                                "recommendations", List.of("Проверьте подключение к API", "Попробуйте позже")
                        )));
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "available",
                "service", "LLM Integration",
                "version", "1.0.0"
        ));
    }
}