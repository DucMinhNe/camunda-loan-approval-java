package com.example.loan.dto;

import java.util.List;
import java.util.Map;

public record LoanStatusResponse(
        String processInstanceId,
        String businessKey,
        String processState,
        String loanStatus,
        List<TaskSummary> activeTasks,
        Map<String, Object> variables
) {
}
