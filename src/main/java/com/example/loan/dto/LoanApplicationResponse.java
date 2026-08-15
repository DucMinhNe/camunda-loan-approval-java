package com.example.loan.dto;

import java.util.List;
import java.util.Map;

public record LoanApplicationResponse(
        String processInstanceId,
        String loanId,
        String customerId,
        Long amount,
        String processState,
        String loanStatus,
        List<TaskSummary> activeTasks,
        Map<String, Object> variables
) {
}
