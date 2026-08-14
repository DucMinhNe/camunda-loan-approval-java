package com.example.loan.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component("disburseLoanDelegate")
public class DisburseLoanDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(DisburseLoanDelegate.class);

    @Override
    public void execute(DelegateExecution execution) {
        String loanId = String.valueOf(execution.getVariable("loanId"));
        String customerId = String.valueOf(execution.getVariable("customerId"));
        Object amount = execution.getVariable("amount");

        execution.setVariable("loanStatus", "DISBURSED");
        execution.setVariable("disbursedAt", Instant.now().toString());

        log.info("Disbursed loanId={} for customerId={} with amount={}", loanId, customerId, amount);
    }
}
