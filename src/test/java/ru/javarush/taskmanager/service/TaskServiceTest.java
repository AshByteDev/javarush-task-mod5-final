package ru.javarush.taskmanager.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import ru.javarush.taskmanager.dto.TaskCreateRequest;
import ru.javarush.taskmanager.dto.TaskResponse;
import ru.javarush.taskmanager.dto.TaskStatsResponse;
import ru.javarush.taskmanager.dto.TaskStatusUpdateRequest;
import ru.javarush.taskmanager.entity.Role;
import ru.javarush.taskmanager.entity.Task;
import ru.javarush.taskmanager.entity.TaskStatus;
import ru.javarush.taskmanager.entity.User;
import ru.javarush.taskmanager.exception.ResourceNotFoundException;
import ru.javarush.taskmanager.repository.TaskRepository;
import ru.javarush.taskmanager.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private UserRepository userRepository;

    private SimpleMeterRegistry meterRegistry;
    private TaskService taskService;

    private User student;
    private User otherUser;
    private User admin;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        taskService = new TaskService(taskRepository, userRepository, meterRegistry);

        student = new User("student", "student@example.com", "hash", Role.USER);
        student.setId(1L);

        otherUser = new User("other", "other@example.com", "hash", Role.USER);
        otherUser.setId(2L);

        admin = new User("admin", "admin@example.com", "hash", Role.ADMIN);
        admin.setId(3L);
    }

    @Test
    void createTaskSavesAndIncrementsCounter() {
        TaskCreateRequest request = new TaskCreateRequest(
                "Сдать диплом",
                "Загрузить проект в GitHub",
                LocalDateTime.now().plusDays(3),
                null
        );
        when(userRepository.findByUsername("student")).thenReturn(Optional.of(student));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> {
            Task t = invocation.getArgument(0);
            t.setId(10L);
            return t;
        });

        TaskResponse response = taskService.createTask(request, "student");

        assertEquals(10L, response.id());
        assertEquals("Сдать диплом", response.title());
        assertEquals(TaskStatus.TODO, response.status());
        assertEquals(1.0, meterRegistry.counter("tasks.created").count());
    }

    @Test
    void getTaskByIdDeniesAccessToAnotherRegularUser() {
        Task task = new Task("Чужая задача", null, null, TaskStatus.TODO, student);
        task.setId(5L);

        when(userRepository.findByUsername("other")).thenReturn(Optional.of(otherUser));
        when(taskRepository.findById(5L)).thenReturn(Optional.of(task));

        assertThrows(AccessDeniedException.class, () -> taskService.getTaskById(5L, "other"));
    }

    @Test
    void getTaskByIdAllowsAdminAccessToAnyTask() {
        Task task = new Task("Задача студента", null, null, TaskStatus.TODO, student);
        task.setId(5L);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(taskRepository.findById(5L)).thenReturn(Optional.of(task));

        TaskResponse response = taskService.getTaskById(5L, "admin");

        assertEquals(5L, response.id());
        assertEquals("student", response.username());
    }

    @Test
    void getTaskByIdThrowsNotFoundWhenMissing() {
        when(userRepository.findByUsername("student")).thenReturn(Optional.of(student));
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> taskService.getTaskById(99L, "student"));
    }

    @Test
    void updateTaskStatusToDoneIncrementsCompletedCounterOnce() {
        Task task = new Task("Тестовая задача", null, null, TaskStatus.IN_PROGRESS, student);
        task.setId(7L);

        when(userRepository.findByUsername("student")).thenReturn(Optional.of(student));
        when(taskRepository.findById(7L)).thenReturn(Optional.of(task));
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        taskService.updateTaskStatus(7L, new TaskStatusUpdateRequest(TaskStatus.DONE), "student");
        taskService.updateTaskStatus(7L, new TaskStatusUpdateRequest(TaskStatus.DONE), "student");

        assertEquals(1.0, meterRegistry.counter("tasks.completed").count());
    }

    @Test
    void deleteTaskDeletesOwnedTask() {
        Task task = new Task("Удаляемая задача", null, null, TaskStatus.TODO, student);
        task.setId(8L);

        when(userRepository.findByUsername("student")).thenReturn(Optional.of(student));
        when(taskRepository.findById(8L)).thenReturn(Optional.of(task));

        taskService.deleteTask(8L, "student");

        verify(taskRepository).delete(task);
    }

    @Test
    void getStatsReturnsAggregatedCounts() {
        when(userRepository.findByUsername("student")).thenReturn(Optional.of(student));
        when(taskRepository.countByUserId(1L)).thenReturn(5L);
        when(taskRepository.countByUserIdAndStatus(1L, TaskStatus.TODO)).thenReturn(2L);
        when(taskRepository.countByUserIdAndStatus(1L, TaskStatus.IN_PROGRESS)).thenReturn(1L);
        when(taskRepository.countByUserIdAndStatus(1L, TaskStatus.DONE)).thenReturn(2L);
        when(taskRepository.countByUserIdAndStatusAndUpdatedAtAfter(eq(1L), eq(TaskStatus.DONE), any(LocalDateTime.class)))
                .thenReturn(1L);
        when(taskRepository.countByUserIdAndDeadlineBeforeAndStatusNot(eq(1L), any(LocalDateTime.class), eq(TaskStatus.DONE)))
                .thenReturn(1L);

        TaskStatsResponse stats = taskService.getStats("student");

        assertEquals(5L, stats.total());
        assertEquals(2L, stats.todoCount());
        assertEquals(1L, stats.inProgressCount());
        assertEquals(2L, stats.doneCount());
        assertEquals(1L, stats.completedLastWeek());
        assertEquals(1L, stats.overdueCount());
    }
}
