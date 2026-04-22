package com.taskmanager.service;

import com.taskmanager.dto.request.TaskCreateDTO;
import com.taskmanager.dto.request.TaskUpdateDTO;
import com.taskmanager.dto.response.TaskResponseDTO;
import com.taskmanager.entity.Task;
import com.taskmanager.enums.Priority;
import com.taskmanager.enums.TaskStatus;
import com.taskmanager.exception.TaskNotFoundException;
import com.taskmanager.mapper.TaskMapper;
import com.taskmanager.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class TaskServiceImpl implements TaskService {

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;

    @Override
    public TaskResponseDTO createTask(TaskCreateDTO createDTO) {
        log.debug("Creating new task: {}", createDTO.getTitle());

        if (createDTO.getTitle() == null || createDTO.getTitle().isBlank()) {
            throw new IllegalArgumentException("Название задачи не может быть пустым");
        }

        Task task = taskMapper.toEntity(createDTO);

        if (task.getStatus() == null) {
            task.setStatus(TaskStatus.PENDING);
        }

        Task savedTask = taskRepository.save(task);
        log.info("Task created with id: {}", savedTask.getId());
        return taskMapper.toResponseDTO(savedTask);
    }

    @Override
    public TaskResponseDTO updateTask(UUID id, TaskUpdateDTO updateDTO) {
        log.debug("Updating task with id: {}", id);

        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException("Задача не найдена с id: " + id));

        if (updateDTO.getTitle() != null) {
            task.setTitle(updateDTO.getTitle());
        }
        if (updateDTO.getDescription() != null) {
            task.setDescription(updateDTO.getDescription());
        }
        if (updateDTO.getPriority() != null) {
            task.setPriority(updateDTO.getPriority());
        }
        if (updateDTO.getStatus() != null) {
            task.setStatus(updateDTO.getStatus());
        }
        if (updateDTO.getDueDate() != null) {
            task.setDueDate(updateDTO.getDueDate());
        }
        if (updateDTO.getCategory() != null) {
            task.setCategory(updateDTO.getCategory());
        }

        Task updatedTask = taskRepository.save(task);
        log.info("Task updated with id: {}", id);
        return taskMapper.toResponseDTO(updatedTask);
    }

    @Override
    public void deleteTask(UUID id) {
        log.debug("Deleting task with id: {}", id);

        if (!taskRepository.existsById(id)) {
            throw new TaskNotFoundException("Задача не найдена с id: " + id);
        }

        List<Task> subtasks = taskRepository.findByParentTaskId(id);
        if (!subtasks.isEmpty()) {
            log.debug("Deleting {} subtasks for task: {}", subtasks.size(), id);
            taskRepository.deleteAll(subtasks);
        }

        taskRepository.deleteById(id);
        log.info("Task deleted with id: {}", id);
    }

    @Override
    public TaskResponseDTO getTaskById(UUID id) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException("Задача не найдена с id: " + id));
        return taskMapper.toResponseDTO(task);
    }

    @Override
    public Page<TaskResponseDTO> getAllTasks(TaskStatus status, Priority priority, String search, Pageable pageable) {
        log.debug("Fetching tasks with filters - status: {}, priority: {}, search: {}", status, priority, search);
        Page<Task> tasks = taskRepository.findAllWithFilters(status, priority, search, pageable);
        return tasks.map(taskMapper::toResponseDTO);
    }

    @Override
    public List<TaskResponseDTO> getSubtasks(UUID parentTaskId) {
        if (!taskRepository.existsById(parentTaskId)) {
            throw new TaskNotFoundException("Родительская задача не найдена: " + parentTaskId);
        }

        return taskRepository.findByParentTaskId(parentTaskId)
                .stream()
                .map(taskMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    @Override
    public TaskResponseDTO updateCategory(UUID id, String category) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException("Задача не найдена с id: " + id));

        task.setCategory(category);
        Task updatedTask = taskRepository.save(task);
        return taskMapper.toResponseDTO(updatedTask);
    }

    @Override
    public List<TaskResponseDTO> addSubtasks(UUID parentTaskId, List<String> subtaskTitles) {
        Task parentTask = taskRepository.findById(parentTaskId)
                .orElseThrow(() -> new TaskNotFoundException("Родительская задача не найдена: " + parentTaskId));

        List<Task> subtasks = subtaskTitles.stream()
                .map(title -> Task.builder()
                        .title(title)
                        .description("Подзадача для: " + parentTask.getTitle())
                        .priority(parentTask.getPriority())
                        .status(TaskStatus.PENDING)
                        .parentTaskId(parentTaskId)
                        .build())
                .collect(Collectors.toList());

        List<Task> savedSubtasks = taskRepository.saveAll(subtasks);
        log.info("Added {} subtasks for parent task: {}", savedSubtasks.size(), parentTaskId);

        return savedSubtasks.stream()
                .map(taskMapper::toResponseDTO)
                .collect(Collectors.toList());
    }
}