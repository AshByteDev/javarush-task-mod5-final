package ru.javarush.taskmanager.dto;

public record TaskStatsResponse(
        long total,
        long todoCount,
        long inProgressCount,
        long doneCount,
        long completedLastWeek,
        long overdueCount
) {
}
