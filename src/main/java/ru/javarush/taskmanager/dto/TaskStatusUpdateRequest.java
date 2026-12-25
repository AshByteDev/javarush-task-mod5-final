package ru.javarush.taskmanager.dto;

import jakarta.validation.constraints.NotNull;
import ru.javarush.taskmanager.entity.TaskStatus;

public record TaskStatusUpdateRequest(
        @NotNull(message = "Статус задачи обязателен")
        TaskStatus status
) {
}
