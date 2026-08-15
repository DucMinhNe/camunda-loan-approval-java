package com.example.loan.exception;

public class ProcessInstanceNotFoundException extends RuntimeException {
    public ProcessInstanceNotFoundException(String processInstanceId) {
        super("Process instance not found: " + processInstanceId);
    }
}
