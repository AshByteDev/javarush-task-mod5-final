package ru.javarush.taskmanager.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.javarush.taskmanager.config.SecurityConfig;
import ru.javarush.taskmanager.dto.TaskCreateRequest;
import ru.javarush.taskmanager.dto.TaskResponse;
import ru.javarush.taskmanager.dto.TaskStatsResponse;
import ru.javarush.taskmanager.entity.TaskStatus;
import ru.javarush.taskmanager.exception.GlobalExceptionHandler;
import ru.javarush.taskmanager.exception.ResourceNotFoundException;
import ru.javarush.taskmanager.security.JwtAuthenticationFilter;
import ru.javarush.taskmanager.security.JwtService;
import ru.javarush.taskmanager.security.RestAccessDeniedHandler;
import ru.javarush.taskmanager.security.RestAuthenticationEntryPoint;
import ru.javarush.taskmanager.service.TaskService;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TaskController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class, GlobalExceptionHandler.class})
class TaskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TaskService taskService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    @WithMockUser(username = "student", roles = "USER")
    void createTaskReturns201() throws Exception {
        TaskCreateRequest request = new TaskCreateRequest("Новая задача", "Описание", null, TaskStatus.TODO);
        TaskResponse response = new TaskResponse(
                1L, "Новая задача", "Описание", null, TaskStatus.TODO,
                LocalDateTime.now(), LocalDateTime.now(), 2L, "student"
        );
        when(taskService.createTask(any(TaskCreateRequest.class), eq("student"))).thenReturn(response);

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Новая задача"))
                .andExpect(jsonPath("$.status").value("TODO"));
    }

    @Test
    @WithMockUser(username = "student", roles = "USER")
    void createTaskReturns400WhenTitleIsBlank() throws Exception {
        TaskCreateRequest request = new TaskCreateRequest("", "Описание", null, TaskStatus.TODO);

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());
    }

    @Test
    @WithMockUser(username = "student", roles = "USER")
    void getTaskByIdReturns404WhenNotFound() throws Exception {
        when(taskService.getTaskById(999L, "student"))
                .thenThrow(new ResourceNotFoundException("Задача с id=999 не найдена"));

        mockMvc.perform(get("/api/tasks/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Задача с id=999 не найдена"));
    }

    @Test
    @WithMockUser(username = "student", roles = "USER")
    void getStatsReturns200() throws Exception {
        when(taskService.getStats("student")).thenReturn(new TaskStatsResponse(3, 1, 1, 1, 1, 0));

        mockMvc.perform(get("/api/tasks/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.doneCount").value(1));
    }

    @Test
    void getTasksReturns401WithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
