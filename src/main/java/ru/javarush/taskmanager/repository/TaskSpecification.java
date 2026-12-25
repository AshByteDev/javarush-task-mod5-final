package ru.javarush.taskmanager.repository;

import org.springframework.data.jpa.domain.Specification;
import ru.javarush.taskmanager.entity.Task;
import ru.javarush.taskmanager.entity.TaskStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class TaskSpecification {

    private TaskSpecification() {
    }

    public static Specification<Task> filterBy(
            Long userId,
            TaskStatus status,
            LocalDateTime deadlineFrom,
            LocalDateTime deadlineTo
    ) {
        List<Specification<Task>> specs = new ArrayList<>();

        if (userId != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("user").get("id"), userId));
        }
        if (status != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (deadlineFrom != null) {
            specs.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("deadline"), deadlineFrom));
        }
        if (deadlineTo != null) {
            specs.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("deadline"), deadlineTo));
        }

        return Specification.allOf(specs);
    }
}
