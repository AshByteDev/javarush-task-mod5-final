package ru.javarush.taskmanager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.javarush.taskmanager.dto.LoginRequest;
import ru.javarush.taskmanager.dto.RegisterRequest;
import ru.javarush.taskmanager.dto.TaskCreateRequest;
import ru.javarush.taskmanager.dto.TaskStatusUpdateRequest;
import ru.javarush.taskmanager.dto.TaskUpdateRequest;
import ru.javarush.taskmanager.entity.TaskStatus;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskManagerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullTaskLifecycleAndFiltering() throws Exception {
        String studentToken = loginAndGetToken("student", "student123");

        // Создание задачи
        TaskCreateRequest createRequest = new TaskCreateRequest(
                "Интеграционный тест",
                "Проверка CRUD операций",
                LocalDateTime.of(2026, 12, 31, 15, 0),
                TaskStatus.TODO
        );
        MvcResult createResult = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Интеграционный тест"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andReturn();

        Long taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Получение по id
        mockMvc.perform(get("/api/tasks/{id}", taskId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId));

        // Фильтрация по статусу
        mockMvc.perform(get("/api/tasks")
                        .param("status", "TODO")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()", greaterThanOrEqualTo(1)));

        // Полное обновление
        TaskUpdateRequest updateRequest = new TaskUpdateRequest(
                "Обновлённая задача",
                "Новое описание",
                LocalDateTime.of(2027, 1, 5, 12, 0),
                TaskStatus.IN_PROGRESS
        );
        mockMvc.perform(put("/api/tasks/{id}", taskId)
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Обновлённая задача"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // Обновление статуса через PATCH
        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TaskStatusUpdateRequest(TaskStatus.DONE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        // Статистика
        mockMvc.perform(get("/api/tasks/stats")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.doneCount", greaterThanOrEqualTo(2)));

        // Удаление задачи
        mockMvc.perform(delete("/api/tasks/{id}", taskId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNoContent());

        // После удаления задача не находится
        mockMvc.perform(get("/api/tasks/{id}", taskId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void registrationAndDuplicateConflict() throws Exception {
        RegisterRequest registerRequest = new RegisterRequest("newuser", "newuser@example.com", "password123");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.username").value("newuser"))
                .andExpect(jsonPath("$.role").value("USER"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isConflict());
    }

    @Test
    void roleIsolationAndActuatorSecurity() throws Exception {
        String studentToken = loginAndGetToken("student", "student123");
        String adminToken = loginAndGetToken("admin", "admin123");

        // /actuator/health доступен без токена
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // /actuator/metrics закрыт для обычного USER и открыт для ADMIN
        mockMvc.perform(get("/actuator/metrics")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/actuator/metrics")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // Создаём задачу от имени admin и проверяем, что student не имеет к ней доступа
        TaskCreateRequest adminTask = new TaskCreateRequest("Служебная задача", "Только для админа", null, TaskStatus.TODO);
        MvcResult adminTaskRes = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminTask)))
                .andExpect(status().isCreated())
                .andReturn();
        Long adminTaskId = objectMapper.readTree(adminTaskRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/tasks/{id}", adminTaskId)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden());

        // Admin видит задачи всех пользователей
        mockMvc.perform(get("/api/tasks")
                        .param("size", "50")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(greaterThanOrEqualTo(4))));

        // Убираем за собой
        mockMvc.perform(delete("/api/tasks/{id}", adminTaskId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        LoginRequest loginRequest = new LoginRequest(username, password);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}
