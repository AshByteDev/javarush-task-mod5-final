package ru.javarush.taskmanager.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.javarush.taskmanager.dto.TaskCreateRequest;
import ru.javarush.taskmanager.dto.TaskResponse;
import ru.javarush.taskmanager.dto.TaskStatsResponse;
import ru.javarush.taskmanager.dto.TaskStatusUpdateRequest;
import ru.javarush.taskmanager.dto.TaskUpdateRequest;
import ru.javarush.taskmanager.entity.Role;
import ru.javarush.taskmanager.entity.Task;
import ru.javarush.taskmanager.entity.TaskStatus;
import ru.javarush.taskmanager.entity.User;
import ru.javarush.taskmanager.exception.ResourceNotFoundException;
import ru.javarush.taskmanager.repository.TaskRepository;
import ru.javarush.taskmanager.repository.TaskSpecification;
import ru.javarush.taskmanager.repository.UserRepository;

import java.time.LocalDateTime;

@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final Counter tasksCreatedCounter;
    private final Counter tasksCompletedCounter;

    public TaskService(
            TaskRepository taskRepository,
            UserRepository userRepository,
            MeterRegistry meterRegistry
    ) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.tasksCreatedCounter = Counter.builder("tasks.created")
                .description("Количество созданных задач")
                .register(meterRegistry);
        this.tasksCompletedCounter = Counter.builder("tasks.completed")
                .description("Количество завершённых задач")
                .register(meterRegistry);
    }

    @Transactional
    public TaskResponse createTask(TaskCreateRequest request, String username) {
        User currentUser = findUserByUsername(username);
        TaskStatus initialStatus = request.status() != null ? request.status() : TaskStatus.TODO;

        Task task = new Task(
                request.title(),
                request.description(),
                request.deadline(),
                initialStatus,
                currentUser
        );
        Task saved = taskRepository.save(task);
        tasksCreatedCounter.increment();
        if (saved.getStatus() == TaskStatus.DONE) {
            tasksCompletedCounter.increment();
        }
        log.info("Создана задача id={} пользователем {}", saved.getId(), username);
        return TaskResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> getTasks(
            TaskStatus status,
            LocalDateTime deadlineFrom,
            LocalDateTime deadlineTo,
            Pageable pageable,
            String username
    ) {
        User currentUser = findUserByUsername(username);
        Long ownerFilterId = currentUser.getRole() == Role.ADMIN ? null : currentUser.getId();

        Specification<Task> spec = TaskSpecification.filterBy(ownerFilterId, status, deadlineFrom, deadlineTo);
        return taskRepository.findAll(spec, pageable).map(TaskResponse::from);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long id, String username) {
        User currentUser = findUserByUsername(username);
        Task task = findTaskOrThrow(id);
        checkAccess(task, currentUser);
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse updateTask(Long id, TaskUpdateRequest request, String username) {
        User currentUser = findUserByUsername(username);
        Task task = findTaskOrThrow(id);
        checkAccess(task, currentUser);

        TaskStatus previousStatus = task.getStatus();
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setDeadline(request.deadline());
        task.setStatus(request.status());

        Task updated = taskRepository.save(task);
        if (previousStatus != TaskStatus.DONE && updated.getStatus() == TaskStatus.DONE) {
            tasksCompletedCounter.increment();
        }
        log.info("Обновлена задача id={} пользователем {}", updated.getId(), username);
        return TaskResponse.from(updated);
    }

    @Transactional
    public TaskResponse updateTaskStatus(Long id, TaskStatusUpdateRequest request, String username) {
        User currentUser = findUserByUsername(username);
        Task task = findTaskOrThrow(id);
        checkAccess(task, currentUser);

        TaskStatus previousStatus = task.getStatus();
        task.setStatus(request.status());
        Task updated = taskRepository.save(task);
        if (previousStatus != TaskStatus.DONE && updated.getStatus() == TaskStatus.DONE) {
            tasksCompletedCounter.increment();
        }
        log.info("Изменён статус задачи id={} на {} пользователем {}", updated.getId(), updated.getStatus(), username);
        return TaskResponse.from(updated);
    }

    @Transactional
    public void deleteTask(Long id, String username) {
        User currentUser = findUserByUsername(username);
        Task task = findTaskOrThrow(id);
        checkAccess(task, currentUser);

        taskRepository.delete(task);
        log.info("Удалена задача id={} пользователем {}", id, username);
    }

    @Transactional(readOnly = true)
    public TaskStatsResponse getStats(String username) {
        User currentUser = findUserByUsername(username);
        Long userId = currentUser.getId();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime weekAgo = now.minusDays(7);

        long total = taskRepository.countByUserId(userId);
        long todoCount = taskRepository.countByUserIdAndStatus(userId, TaskStatus.TODO);
        long inProgressCount = taskRepository.countByUserIdAndStatus(userId, TaskStatus.IN_PROGRESS);
        long doneCount = taskRepository.countByUserIdAndStatus(userId, TaskStatus.DONE);
        long completedLastWeek = taskRepository.countByUserIdAndStatusAndUpdatedAtAfter(userId, TaskStatus.DONE, weekAgo);
        long overdueCount = taskRepository.countByUserIdAndDeadlineBeforeAndStatusNot(userId, now, TaskStatus.DONE);

        return new TaskStatsResponse(total, todoCount, inProgressCount, doneCount, completedLastWeek, overdueCount);
    }

    private User findUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь не найден: " + username));
    }

    private Task findTaskOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Задача с id=" + id + " не найдена"));
    }

    private void checkAccess(Task task, User currentUser) {
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        boolean isOwner = task.getUser().getId().equals(currentUser.getId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("Нет доступа к задаче с id=" + task.getId());
        }
    }
}
