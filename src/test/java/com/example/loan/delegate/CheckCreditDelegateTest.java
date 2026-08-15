package com.example.loan.delegate;

import org.camunda.bpm.engine.delegate.DelegateExecution;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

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
}
