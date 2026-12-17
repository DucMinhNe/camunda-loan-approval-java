package com.example.loan;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.camunda.bpm.engine.RuntimeService;
import org.camunda.bpm.engine.TaskService;
import org.camunda.bpm.engine.runtime.ProcessInstance;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LoanApprovalWorkflowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TaskService taskService;

    @Autowired
    private RuntimeService runtimeService;

    @Test
    void autoApprovesAndDisbursesLoanWhenWithinLimit() throws Exception {
        String payload = """
                {
                  "loanId": "LN-AUTO-001",
                  "customerId": "CUST-101",
                  "amount": 5000000
                }
                """;

        MvcResult applyResult = mockMvc.perform(post("/api/loans/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.processInstanceId", notNullValue()))
                .andExpect(jsonPath("$.processState").value("COMPLETED"))
                .andExpect(jsonPath("$.loanStatus").value("DISBURSED"))
                .andExpect(jsonPath("$.activeTasks", empty()))
                .andExpect(jsonPath("$.variables.approvedByRule").value(true))
                .andExpect(jsonPath("$.variables.riskLevel").value("LOW"))
                .andReturn();

        String processInstanceId = extractProcessInstanceId(applyResult);

        mockMvc.perform(get("/api/loans/{id}/status", processInstanceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processState").value("COMPLETED"))
                .andExpect(jsonPath("$.loanStatus").value("DISBURSED"))
                .andExpect(jsonPath("$.variables.disbursedAt", notNullValue()));
    }

    @Test
    void rejectsLoanAutomaticallyWhenCreditRuleFails() throws Exception {
        String payload = """
                {
                  "loanId": "LN-REJ-001",
                  "customerId": "BLACKLIST-007",
                  "amount": 4000000
                }
                """;

        MvcResult applyResult = mockMvc.perform(post("/api/loans/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.processState").value("COMPLETED"))
                .andExpect(jsonPath("$.loanStatus").value("REJECTED"))
                .andExpect(jsonPath("$.variables.approvedByRule").value(false))
                .andExpect(jsonPath("$.variables.riskLevel").value("HIGH"))
                .andReturn();

        String processInstanceId = extractProcessInstanceId(applyResult);

        mockMvc.perform(get("/api/loans/{id}/status", processInstanceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loanStatus").value("REJECTED"))
                .andExpect(jsonPath("$.variables.rejectionReason").value("Failed automated credit eligibility rules"));
    }

    @Test
    void routesHighAmountToManualApprovalAndDisbursesWhenApproved() throws Exception {
        String payload = """
                {
                  "loanId": "LN-MAN-001",
                  "customerId": "CUST-202",
                  "amount": 25000000
                }
                """;

        MvcResult applyResult = mockMvc.perform(post("/api/loans/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.processState").value("ACTIVE"))
                .andExpect(jsonPath("$.loanStatus").value("PENDING_MANUAL_APPROVAL"))
                .andExpect(jsonPath("$.activeTasks", hasSize(1)))
                .andExpect(jsonPath("$.activeTasks[0].taskDefinitionKey").value("manual-loan-approval"))
                .andExpect(jsonPath("$.variables.approvedByRule").value(true))
                .andExpect(jsonPath("$.variables.riskLevel").value("MEDIUM"))
                .andReturn();

        JsonNode body = objectMapper.readTree(applyResult.getResponse().getContentAsString());
        String processInstanceId = body.get("processInstanceId").asText();
        String taskId = body.get("activeTasks").get(0).get("taskId").asText();

        taskService.complete(taskId, Map.of("manuallyApproved", true));

        mockMvc.perform(get("/api/loans/{id}/status", processInstanceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processState").value("COMPLETED"))
                .andExpect(jsonPath("$.loanStatus").value("DISBURSED"))
                .andExpect(jsonPath("$.activeTasks", empty()))
                .andExpect(jsonPath("$.variables.manuallyApproved").value(true));
    }

    @Test
    void routesHighAmountToManualApprovalAndRejectsWhenDeclined() throws Exception {
        String payload = """
                {
                  "loanId": "LN-MAN-002",
                  "customerId": "CUST-303",
                  "amount": 18000000
                }
                """;

        MvcResult applyResult = mockMvc.perform(post("/api/loans/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loanStatus").value("PENDING_MANUAL_APPROVAL"))
                .andExpect(jsonPath("$.activeTasks", hasSize(1)))
                .andReturn();

        JsonNode body = objectMapper.readTree(applyResult.getResponse().getContentAsString());
        String processInstanceId = body.get("processInstanceId").asText();
        String taskId = body.get("activeTasks").get(0).get("taskId").asText();

        taskService.complete(taskId, Map.of("manuallyApproved", false));

        mockMvc.perform(get("/api/loans/{id}/status", processInstanceId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processState").value("COMPLETED"))
                .andExpect(jsonPath("$.loanStatus").value("REJECTED"))
                .andExpect(jsonPath("$.variables.rejectionReason").value("Rejected during manual loan approval"));
    }

    @Test
    void returnsBadRequestForInvalidPayloadAndNotFoundForUnknownProcess() throws Exception {
        mockMvc.perform(post("/api/loans/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loanId\":\"\",\"customerId\":\"CUST-1\",\"amount\":-50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.loanId", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.amount", notNullValue()));

        mockMvc.perform(get("/api/loans/{id}/status", "non-existent-id"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsProcessStartedDirectlyWithoutCustomerId() throws Exception {
        Map<String, Object> variables = new HashMap<>();
        variables.put("loanId", "LN-NULL-CUST-001");
        variables.put("customerId", null);
        variables.put("amount", 5_000_000L);

        ProcessInstance instance = runtimeService.startProcessInstanceByKey(
                "loan-approval",
                "LN-NULL-CUST-001",
                variables
        );

        mockMvc.perform(get("/api/loans/{id}/status", instance.getProcessInstanceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processState").value("COMPLETED"))
                .andExpect(jsonPath("$.loanStatus").value("REJECTED"))
                .andExpect(jsonPath("$.variables.approvedByRule").value(false))
                .andExpect(jsonPath("$.variables.riskLevel").value("HIGH"));
    }

    private String extractProcessInstanceId(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("processInstanceId")
                .asText();
    }
}
