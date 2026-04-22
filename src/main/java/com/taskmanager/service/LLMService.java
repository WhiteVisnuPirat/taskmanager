package com.taskmanager.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskmanager.dto.response.PrioritySuggestionDTO;
import com.taskmanager.entity.Task;
import com.taskmanager.exception.LLMServiceException;
import com.taskmanager.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class LLMService {

    private final WebClient openAiWebClient;
    private final TaskRepository taskRepository;
    private final PromptBuilderService promptBuilderService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${openai.api.url}")
    private String apiUrl;

    private static final int TIMEOUT_SECONDS = 15;

    private Mono<String> callOpenAI(String systemPrompt, String userPrompt) {
        log.debug("Calling OpenAI API with user prompt length: {}", userPrompt.length());

        Map<String, Object> requestBody = Map.of(
                "model", "gpt-3.5-turbo",
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                ),
                "temperature", 0.3,
                "response_format", Map.of("type", "json_object")
        );

        return openAiWebClient.post()
                .uri("/chat/completions")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(Map.class)
                .map(response -> {
                    List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
                    if (choices != null && !choices.isEmpty()) {
                        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                        if (message != null) {
                            String content = (String) message.get("content");
                            log.debug("OpenAI response received, length: {}", content.length());
                            return content;
                        }
                    }
                    throw new LLMServiceException("Empty response from OpenAI");
                })
                .timeout(Duration.ofSeconds(TIMEOUT_SECONDS))
                .onErrorResume(e -> {
                    log.error("OpenAI API call failed: {}", e.getMessage());
                    return Mono.just(getFallbackResponse(userPrompt));
                });
    }

    public Mono<PrioritySuggestionDTO> suggestPriority(UUID taskId) {
        log.info("Requesting priority suggestion for task: {}", taskId);
        return Mono.fromCallable(() -> taskRepository.findById(taskId)
                        .orElseThrow(() -> new LLMServiceException("Task not found: " + taskId)))
                .flatMap(task -> {
                    String systemPrompt = promptBuilderService.getSystemPrompt();
                    String userPrompt = promptBuilderService.buildPriorityPrompt(task);
                    return callOpenAI(systemPrompt, userPrompt)
                            .map(response -> parsePriorityResponse(response, task));
                });
    }

    public Mono<List<String>> decomposeTask(UUID taskId) {
        log.info("Requesting task decomposition for task: {}", taskId);
        return Mono.fromCallable(() -> taskRepository.findById(taskId)
                        .orElseThrow(() -> new LLMServiceException("Task not found: " + taskId)))
                .flatMap(task -> {
                    String systemPrompt = promptBuilderService.getSystemPrompt();
                    String userPrompt = promptBuilderService.buildDecompositionPrompt(task);
                    return callOpenAI(systemPrompt, userPrompt)
                            .map(response -> parseDecompositionResponse(response));
                });
    }

    public Mono<Map<String, Object>> suggestCategory(UUID taskId) {
        log.info("Requesting category suggestion for task: {}", taskId);
        return Mono.fromCallable(() -> taskRepository.findById(taskId)
                        .orElseThrow(() -> new LLMServiceException("Task not found: " + taskId)))
                .flatMap(task -> {
                    String systemPrompt = promptBuilderService.getSystemPrompt();
                    String userPrompt = promptBuilderService.buildCategorizationPrompt(task);
                    return callOpenAI(systemPrompt, userPrompt)
                            .map(response -> parseCategoryResponse(response));
                });
    }

    public Mono<Map<String, Object>> generateWorkloadSummary() {
        log.info("Requesting workload summary");
        return Mono.fromCallable(() -> {
                    List<Task> allTasks = taskRepository.findAll();
                    List<Task> overdueTasks = taskRepository.findOverdueTasks();
                    return Map.of("allTasks", allTasks, "overdueTasks", overdueTasks);
                })
                .flatMap(data -> {
                    List<Task> allTasks = (List<Task>) data.get("allTasks");
                    List<Task> overdueTasks = (List<Task>) data.get("overdueTasks");
                    String systemPrompt = promptBuilderService.getSystemPrompt();
                    String userPrompt = promptBuilderService.buildWorkloadSummaryPrompt(allTasks, overdueTasks);
                    return callOpenAI(systemPrompt, userPrompt)
                            .map(this::parseSummaryResponse);
                });
    }

    private PrioritySuggestionDTO parsePriorityResponse(String response, Task task) {
        try {
            JsonNode json = objectMapper.readTree(response);
            String priority = json.get("suggestedPriority").asText();
            String reasoning = json.has("reasoning") ? json.get("reasoning").asText() : "Предложение на основе анализа";
            if (!List.of("LOW", "MEDIUM", "HIGH").contains(priority)) {
                priority = "MEDIUM";
            }
            log.info("Priority suggestion for task '{}': {} - {}", task.getTitle(), priority, reasoning);
            return new PrioritySuggestionDTO(priority, reasoning);
        } catch (Exception e) {
            log.error("Failed to parse priority response: {}", e.getMessage());
            return new PrioritySuggestionDTO("MEDIUM", "Не удалось распарсить ответ LLM, предложен средний приоритет");
        }
    }

    private List<String> parseDecompositionResponse(String response) {
        try {
            JsonNode json = objectMapper.readTree(response);
            JsonNode subtasksNode = json.get("subtasks");
            if (subtasksNode != null && subtasksNode.isArray()) {
                List<String> subtasks = new ArrayList<>();
                for (JsonNode node : subtasksNode) {
                    subtasks.add(node.asText());
                }
                if (!subtasks.isEmpty()) {
                    log.info("Decomposition generated {} subtasks", subtasks.size());
                    return subtasks;
                }
            }
            return List.of("Проанализировать требования", "Составить план действий", "Выполнить задачу");
        } catch (Exception e) {
            log.error("Failed to parse decomposition response: {}", e.getMessage());
            return List.of("Разобрать задачу на части", "Определить приоритеты", "Выполнить последовательно");
        }
    }

    private Map<String, Object> parseCategoryResponse(String response) {
        try {
            JsonNode json = objectMapper.readTree(response);
            String category = json.get("suggestedCategory").asText();
            double confidence = json.has("confidence") ? json.get("confidence").asDouble() : 0.8;
            String reasoning = json.has("reasoning") ? json.get("reasoning").asText() : "";
            Map<String, Object> result = new HashMap<>();
            result.put("category", category);
            result.put("confidence", confidence);
            result.put("reasoning", reasoning);
            log.info("Category suggestion: {} (confidence: {})", category, confidence);
            return result;
        } catch (Exception e) {
            log.error("Failed to parse category response: {}", e.getMessage());
            return Map.of("category", "Общее", "confidence", 0.5, "reasoning", "Автоматическая категория");
        }
    }

    private Map<String, Object> parseSummaryResponse(String response) {
        try {
            JsonNode json = objectMapper.readTree(response);
            Map<String, Object> result = new HashMap<>();
            result.put("summary", json.has("summary") ? json.get("summary").asText() : response);
            result.put("recommendations", json.has("recommendations") ?
                    objectMapper.convertValue(json.get("recommendations"), List.class) : List.of());
            result.put("stressLevel", json.has("stressLevel") ? json.get("stressLevel").asText() : "MEDIUM");
            result.put("focusAreas", json.has("focusAreas") ?
                    objectMapper.convertValue(json.get("focusAreas"), List.class) : List.of());
            log.info("Workload summary generated successfully");
            return result;
        } catch (Exception e) {
            log.error("Failed to parse summary response: {}", e.getMessage());
            return Map.of(
                    "summary", "Анализ нагрузки временно недоступен. Проверьте подключение к LLM сервису.",
                    "recommendations", List.of("Сфокусируйтесь на просроченных задачах", "Распределите нагрузку равномерно"),
                    "stressLevel", "MEDIUM",
                    "focusAreas", List.of("Приоритеты", "Сроки")
            );
        }
    }

    private String getFallbackResponse(String userPrompt) {
        log.warn("Using fallback response for LLM call");
        if (userPrompt.contains("приоритет")) {
            return "{\"suggestedPriority\": \"MEDIUM\", \"reasoning\": \"Сервис временно недоступен, предложен средний приоритет\"}";
        } else if (userPrompt.contains("подзадачи")) {
            return "{\"subtasks\": [\"Проанализировать задачу\", \"Составить план\", \"Выполнить основные этапы\"], \"reasoning\": \"Стандартное разбиение\"}";
        } else if (userPrompt.contains("категори")) {
            return "{\"suggestedCategory\": \"Работа\", \"confidence\": 0.7, \"reasoning\": \"Автоматическая категория\"}";
        } else {
            return "{\"summary\": \"Анализ временно недоступен. Пожалуйста, попробуйте позже.\", \"recommendations\": [\"Проверьте подключение к API\"], \"stressLevel\": \"MEDIUM\", \"focusAreas\": [\"Основные задачи\"]}";
        }
    }
}