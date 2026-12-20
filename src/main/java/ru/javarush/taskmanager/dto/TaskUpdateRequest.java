package ru.javarush.taskmanager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.javarush.taskmanager.entity.TaskStatus;

import java.time.LocalDateTime;

public record TaskUpdateRequest(
        @NotBlank(message = "Название задачи обязательно")
        @Size(max = 200, message = "Название задачи не может быть длиннее 200 символов")
        String title,

        @Size(max = 2000, message = "Описание не может быть длиннее 2000 символов")
        String description,

        LocalDateTime deadline,

        @NotNull(message = "Статус задачи обязателен")
        TaskStatus status
) {
}
