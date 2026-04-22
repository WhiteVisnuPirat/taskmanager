package com.taskmanager.service;

import com.taskmanager.dto.request.TaskCreateDTO;
import com.taskmanager.dto.request.TaskUpdateDTO;
import com.taskmanager.dto.response.TaskResponseDTO;
import com.taskmanager.enums.Priority;
import com.taskmanager.enums.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface TaskService {
    TaskResponseDTO createTask(TaskCreateDTO createDTO);
    TaskResponseDTO updateTask(UUID id, TaskUpdateDTO updateDTO);
    void deleteTask(UUID id);
    TaskResponseDTO getTaskById(UUID id);
    Page<TaskResponseDTO> getAllTasks(TaskStatus status, Priority priority, String search, Pageable pageable);
    List<TaskResponseDTO> getSubtasks(UUID parentTaskId);
    TaskResponseDTO updateCategory(UUID id, String category);
    List<TaskResponseDTO> addSubtasks(UUID parentTaskId, List<String> subtaskTitles);
}