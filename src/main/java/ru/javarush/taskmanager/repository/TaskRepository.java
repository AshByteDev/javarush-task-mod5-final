package ru.javarush.taskmanager.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.javarush.taskmanager.entity.Task;
import ru.javarush.taskmanager.entity.TaskStatus;

import java.time.LocalDateTime;

public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, TaskStatus status);

    long countByUserIdAndStatusAndUpdatedAtAfter(Long userId, TaskStatus status, LocalDateTime dateTime);

    long countByUserIdAndDeadlineBeforeAndStatusNot(Long userId, LocalDateTime now, TaskStatus status);
}
