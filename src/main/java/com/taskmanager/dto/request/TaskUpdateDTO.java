package com.taskmanager.dto.request;

import com.taskmanager.enums.Priority;
import com.taskmanager.enums.TaskStatus;
import lombok.Data;

import java.time.LocalDate;

@Data
public class TaskUpdateDTO {
    private String title;
    private String description;
    private Priority priority;
    private TaskStatus status;
    private LocalDate dueDate;
    private String category;
}