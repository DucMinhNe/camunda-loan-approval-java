package com.example.loan.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.camunda.bpm.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component("checkCreditDelegate")
public class CheckCreditDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(CheckCreditDelegate.class);

    public static final long AUTO_APPROVAL_LIMIT = 10_000_000L;
    public static final long MAX_ELIGIBLE_AMOUNT = 100_000_000L;

    @Override
    public void execute(DelegateExecution execution) {
        String loanId = String.valueOf(execution.getVariable("loanId"));
        String customerId = String.valueOf(execution.getVariable("customerId"));
        Number amountNum = (Number) execution.getVariable("amount");
        long amount = amountNum != null ? amountNum.longValue() : 0L;

        boolean blacklisted = isBlacklistedCustomer(customerId);
        boolean approvedByRule;
        String riskLevel;

        if (blacklisted || amount <= 0 || amount > MAX_ELIGIBLE_AMOUNT) {
            approvedByRule = false;
            riskLevel = "HIGH";
        } else if (amount > AUTO_APPROVAL_LIMIT) {
            approvedByRule = true;
            riskLevel = "MEDIUM";
        } else {
            approvedByRule = true;
            riskLevel = "LOW";
        }

        execution.setVariable("approvedByRule", approvedByRule);
        execution.setVariable("riskLevel", riskLevel);

        log.info("Credit check completed for loanId={}, customerId={}, amount={} -> approvedByRule={}, riskLevel={}",
                loanId, customerId, amount, approvedByRule, riskLevel);
    }

    private boolean isBlacklistedCustomer(String customerId) {
        if (customerId == null) {
            return true;
        }
        String normalized = customerId.trim().toUpperCase();
        return normalized.startsWith("BLACKLIST") || normalized.startsWith("RISK");
    }
}
