package com.example.loan.delegate;

import java.math.BigDecimal;
import java.math.BigInteger;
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

    private static final BigDecimal AUTO_APPROVAL_LIMIT_DECIMAL = BigDecimal.valueOf(AUTO_APPROVAL_LIMIT);
    private static final BigDecimal MAX_ELIGIBLE_AMOUNT_DECIMAL = BigDecimal.valueOf(MAX_ELIGIBLE_AMOUNT);

    @Override
    public void execute(DelegateExecution execution) {
        Object rawLoanId = execution.getVariable("loanId");
        Object rawCustomerId = execution.getVariable("customerId");
        Object rawAmount = execution.getVariable("amount");

        String loanId = rawLoanId != null ? String.valueOf(rawLoanId) : null;
        String customerId = rawCustomerId != null ? String.valueOf(rawCustomerId) : null;
        BigDecimal amount = parseAmount(rawAmount);

        boolean blacklisted = isBlacklistedCustomer(customerId);
        boolean approvedByRule;
        String riskLevel;

        if (blacklisted || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0
                || amount.compareTo(MAX_ELIGIBLE_AMOUNT_DECIMAL) > 0) {
            approvedByRule = false;
            riskLevel = "HIGH";
        } else if (amount.compareTo(AUTO_APPROVAL_LIMIT_DECIMAL) > 0) {
            approvedByRule = true;
            riskLevel = "MEDIUM";
        } else {
            approvedByRule = true;
            riskLevel = "LOW";
        }

        execution.setVariable("approvedByRule", approvedByRule);
        execution.setVariable("riskLevel", riskLevel);

        log.info("Credit check completed for loanId={}, customerId={}, amount={} -> approvedByRule={}, riskLevel={}",
                loanId, customerId, rawAmount, approvedByRule, riskLevel);
    }

    private BigDecimal parseAmount(Object rawAmount) {
        if (rawAmount == null) {
            return null;
        }
        if (rawAmount instanceof BigDecimal decimal) {
            return decimal;
        }
        if (rawAmount instanceof BigInteger integer) {
            return new BigDecimal(integer);
        }
        if (rawAmount instanceof Byte || rawAmount instanceof Short
                || rawAmount instanceof Integer || rawAmount instanceof Long) {
            return BigDecimal.valueOf(((Number) rawAmount).longValue());
        }
        if (rawAmount instanceof Double d) {
            return Double.isFinite(d) ? BigDecimal.valueOf(d) : null;
        }
        if (rawAmount instanceof Float f) {
            return Float.isFinite(f) ? BigDecimal.valueOf(f.doubleValue()) : null;
        }
        if (rawAmount instanceof Number number) {
            double d = number.doubleValue();
            return Double.isFinite(d) ? BigDecimal.valueOf(d) : null;
        }
        return null;
    }

    private boolean isBlacklistedCustomer(String customerId) {
        if (customerId == null) {
            return true;
        }
        String normalized = customerId.trim().toUpperCase();
        if (normalized.isEmpty()) {
            return true;
        }
        return normalized.startsWith("BLACKLIST") || normalized.startsWith("RISK");
    }
}
