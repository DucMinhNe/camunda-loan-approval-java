package com.example.loan.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component("rejectLoanDelegate")
public class RejectLoanDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(RejectLoanDelegate.class);

    @Override
    public void execute(DelegateExecution execution) {
        String loanId = String.valueOf(execution.getVariable("loanId"));
        String customerId = String.valueOf(execution.getVariable("customerId"));
        Boolean approvedByRule = (Boolean) execution.getVariable("approvedByRule");

        String reason = Boolean.FALSE.equals(approvedByRule)
                ? "Failed automated credit eligibility rules"
                : "Rejected during manual loan approval";

        execution.setVariable("loanStatus", "REJECTED");
        execution.setVariable("rejectionReason", reason);
        execution.setVariable("rejectedAt", Instant.now().toString());

        log.info("Rejected loanId={} for customerId={}: {}", loanId, customerId, reason);
    }
}
