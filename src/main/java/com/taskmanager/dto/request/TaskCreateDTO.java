package com.taskmanager.dto.request;

import com.taskmanager.enums.Priority;
import com.taskmanager.enums.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.UUID;

@Data
public class TaskCreateDTO {
    @NotBlank(message = "Название задачи обязательно")
    private String title;

    private String description;

    @NotNull(message = "Приоритет обязателен")
    private Priority priority;

    @NotNull(message = "Статус обязателен")
    private TaskStatus status;

    private LocalDate dueDate;

    private String category;

    private UUID parentTaskId;
}