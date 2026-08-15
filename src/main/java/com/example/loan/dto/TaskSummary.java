package com.example.loan.dto;

import java.time.Instant;

public record TaskSummary(
        String taskId,
        String taskDefinitionKey,
        String name,
        String assignee,
        Instant createdAt
) {
}
