package com.taskmanager.mapper;

import com.taskmanager.dto.request.TaskCreateDTO;
import com.taskmanager.dto.request.TaskUpdateDTO;
import com.taskmanager.dto.response.TaskResponseDTO;
import com.taskmanager.entity.Task;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface TaskMapper {

    TaskResponseDTO toResponseDTO(Task task);

    Task toEntity(TaskCreateDTO createDTO);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntityFromDTO(TaskUpdateDTO updateDTO, @MappingTarget Task task);
}