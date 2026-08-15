package com.example.loan.service;

import com.example.loan.dto.LoanApplicationRequest;
import com.example.loan.dto.LoanApplicationResponse;
import com.example.loan.dto.LoanStatusResponse;
import com.example.loan.dto.TaskSummary;
import com.example.loan.exception.ProcessInstanceNotFoundException;
import org.camunda.bpm.engine.HistoryService;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.TaskService;
import org.camunda.bpm.engine.history.HistoricProcessInstance;
import org.camunda.bpm.engine.history.HistoricVariableInstance;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class LoanProcessService {

    public static final String PROCESS_DEFINITION_KEY = "loan-approval";

    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;

    public LoanProcessService(RuntimeService runtimeService,
                              TaskService taskService,
                              HistoryService historyService) {
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.historyService = historyService;
    }

    public LoanApplicationResponse applyForLoan(LoanApplicationRequest request) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("loanId", request.loanId());
        variables.put("customerId", request.customerId());
        variables.put("amount", request.amount());

        ProcessInstance instance = runtimeService.startProcessInstanceByKey(
                PROCESS_DEFINITION_KEY,
                request.loanId(),
                variables
        );

        LoanStatusResponse status = getLoanStatus(instance.getProcessInstanceId());
        return new LoanApplicationResponse(
                status.processInstanceId(),
                request.loanId(),
                request.customerId(),
                request.amount(),
                status.processState(),
                status.loanStatus(),
                status.activeTasks(),
                status.variables()
        );
    }

    public LoanStatusResponse getLoanStatus(String processInstanceId) {
        ProcessInstance activeInstance = runtimeService.createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();

        if (activeInstance != null) {
            List<TaskSummary> tasks = taskService.createTaskQuery()
                    .processInstanceId(processInstanceId)
                    .orderByTaskCreateTime().asc()
                    .list()
                    .stream()
                    .map(t -> new TaskSummary(
                            t.getId(),
                            t.getTaskDefinitionKey(),
                            t.getName(),
                            t.getAssignee(),
                            t.getCreateTime() != null ? t.getCreateTime().toInstant() : null
                    ))
                    .toList();

            Map<String, Object> variables = new LinkedHashMap<>(runtimeService.getVariables(processInstanceId));
            String loanStatus = deriveLoanStatus(variables, tasks);

            return new LoanStatusResponse(
                    processInstanceId,
                    activeInstance.getBusinessKey(),
                    activeInstance.isSuspended() ? "SUSPENDED" : "ACTIVE",
                    loanStatus,
                    tasks,
                    variables
            );
        }

        HistoricProcessInstance historicInstance = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult();

        if (historicInstance == null) {
            throw new ProcessInstanceNotFoundException(processInstanceId);
        }

        Map<String, Object> variables = new LinkedHashMap<>();
        List<HistoricVariableInstance> historicVariables = historyService.createHistoricVariableInstanceQuery()
                .processInstanceId(processInstanceId)
                .list();
        for (HistoricVariableInstance v : historicVariables) {
            variables.put(v.getName(), v.getValue());
        }

        String loanStatus = deriveLoanStatus(variables, Collections.emptyList());
        String processState = historicInstance.getState() != null ? historicInstance.getState() : "COMPLETED";

        return new LoanStatusResponse(
                processInstanceId,
                historicInstance.getBusinessKey(),
                processState,
                loanStatus,
                Collections.emptyList(),
                variables
        );
    }

    private String deriveLoanStatus(Map<String, Object> variables, List<TaskSummary> activeTasks) {
        Object explicitStatus = variables.get("loanStatus");
        if (explicitStatus != null) {
            return String.valueOf(explicitStatus);
        }
        boolean waitingManualApproval = activeTasks.stream()
                .anyMatch(t -> "manual-loan-approval".equals(t.taskDefinitionKey()));
        return waitingManualApproval ? "PENDING_MANUAL_APPROVAL" : "IN_PROGRESS";
    }
}
