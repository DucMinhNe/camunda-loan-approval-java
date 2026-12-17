package com.example.loan.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CheckCreditDelegateTest {

    private final CheckCreditDelegate delegate = new CheckCreditDelegate();

    @Test
    void approvesLowRiskLoanUpToAutoLimit() {
        DelegateExecution execution = Mockito.mock(DelegateExecution.class);
        when(execution.getVariable("loanId")).thenReturn("LN-001");
        when(execution.getVariable("customerId")).thenReturn("CUST-100");
        when(execution.getVariable("amount")).thenReturn(5_000_000L);

        delegate.execute(execution);

        verify(execution).setVariable("approvedByRule", true);
        verify(execution).setVariable("riskLevel", "LOW");
    }

    @Test
    void approvesMediumRiskLoanAboveAutoLimit() {
        DelegateExecution execution = Mockito.mock(DelegateExecution.class);
        when(execution.getVariable("loanId")).thenReturn("LN-002");
        when(execution.getVariable("customerId")).thenReturn("CUST-200");
        when(execution.getVariable("amount")).thenReturn(25_000_000L);

        delegate.execute(execution);

        verify(execution).setVariable("approvedByRule", true);
        verify(execution).setVariable("riskLevel", "MEDIUM");
    }

    @Test
    void rejectsBlacklistedCustomer() {
        DelegateExecution execution = Mockito.mock(DelegateExecution.class);
        when(execution.getVariable("loanId")).thenReturn("LN-003");
        when(execution.getVariable("customerId")).thenReturn("BLACKLIST-99");
        when(execution.getVariable("amount")).thenReturn(3_000_000L);

        delegate.execute(execution);

        verify(execution).setVariable("approvedByRule", false);
        verify(execution).setVariable("riskLevel", "HIGH");
    }

    @Test
    void rejectsLoanExceedingMaximumLimit() {
        DelegateExecution execution = Mockito.mock(DelegateExecution.class);
        when(execution.getVariable("loanId")).thenReturn("LN-004");
        when(execution.getVariable("customerId")).thenReturn("CUST-300");
        when(execution.getVariable("amount")).thenReturn(150_000_000L);

        delegate.execute(execution);

        verify(execution).setVariable("approvedByRule", false);
        verify(execution).setVariable("riskLevel", "HIGH");
    }

    @Test
    void rejectsNullOrBlankCustomerId() {
        DelegateExecution nullCustomerExecution = Mockito.mock(DelegateExecution.class);
        when(nullCustomerExecution.getVariable("loanId")).thenReturn("LN-005");
        when(nullCustomerExecution.getVariable("customerId")).thenReturn(null);
        when(nullCustomerExecution.getVariable("amount")).thenReturn(5_000_000L);

        delegate.execute(nullCustomerExecution);

        verify(nullCustomerExecution).setVariable("approvedByRule", false);
        verify(nullCustomerExecution).setVariable("riskLevel", "HIGH");

        DelegateExecution blankCustomerExecution = Mockito.mock(DelegateExecution.class);
        when(blankCustomerExecution.getVariable("loanId")).thenReturn("LN-006");
        when(blankCustomerExecution.getVariable("customerId")).thenReturn("   ");
        when(blankCustomerExecution.getVariable("amount")).thenReturn(5_000_000L);

        delegate.execute(blankCustomerExecution);

        verify(blankCustomerExecution).setVariable("approvedByRule", false);
        verify(blankCustomerExecution).setVariable("riskLevel", "HIGH");
    }

    @Test
    void doesNotTruncateFractionalAmountsAcrossThresholds() {
        DelegateExecution aboveAutoLimit = Mockito.mock(DelegateExecution.class);
        when(aboveAutoLimit.getVariable("loanId")).thenReturn("LN-007");
        when(aboveAutoLimit.getVariable("customerId")).thenReturn("CUST-400");
        when(aboveAutoLimit.getVariable("amount")).thenReturn(new BigDecimal("10000000.50"));

        delegate.execute(aboveAutoLimit);

        verify(aboveAutoLimit).setVariable("approvedByRule", true);
        verify(aboveAutoLimit).setVariable("riskLevel", "MEDIUM");

        DelegateExecution aboveMaxLimit = Mockito.mock(DelegateExecution.class);
        when(aboveMaxLimit.getVariable("loanId")).thenReturn("LN-008");
        when(aboveMaxLimit.getVariable("customerId")).thenReturn("CUST-401");
        when(aboveMaxLimit.getVariable("amount")).thenReturn(100_000_000.99d);

        delegate.execute(aboveMaxLimit);

        verify(aboveMaxLimit).setVariable("approvedByRule", false);
        verify(aboveMaxLimit).setVariable("riskLevel", "HIGH");
    }

    @Test
    void rejectsNonFiniteOrNonNumericAmountWithoutThrowing() {
        DelegateExecution nanAmount = Mockito.mock(DelegateExecution.class);
        when(nanAmount.getVariable("loanId")).thenReturn("LN-009");
        when(nanAmount.getVariable("customerId")).thenReturn("CUST-402");
        when(nanAmount.getVariable("amount")).thenReturn(Double.NaN);

        delegate.execute(nanAmount);

        verify(nanAmount).setVariable("approvedByRule", false);
        verify(nanAmount).setVariable("riskLevel", "HIGH");

        DelegateExecution stringAmount = Mockito.mock(DelegateExecution.class);
        when(stringAmount.getVariable("loanId")).thenReturn("LN-010");
        when(stringAmount.getVariable("customerId")).thenReturn("CUST-403");
        when(stringAmount.getVariable("amount")).thenReturn("not-a-number");

        delegate.execute(stringAmount);

        verify(stringAmount).setVariable("approvedByRule", false);
        verify(stringAmount).setVariable("riskLevel", "HIGH");
    }
}
