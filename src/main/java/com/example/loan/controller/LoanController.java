package com.example.loan.controller;

import com.example.loan.dto.LoanApplicationRequest;
import com.example.loan.dto.LoanApplicationResponse;
import com.example.loan.dto.LoanStatusResponse;
import com.example.loan.service.LoanProcessService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/loans")
public class LoanController {

    private final LoanProcessService loanProcessService;

    public LoanController(LoanProcessService loanProcessService) {
        this.loanProcessService = loanProcessService;
    }

    @PostMapping("/apply")
    public ResponseEntity<LoanApplicationResponse> apply(@Valid @RequestBody LoanApplicationRequest request) {
        LoanApplicationResponse response = loanProcessService.applyForLoan(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{processInstanceId}/status")
    public ResponseEntity<LoanStatusResponse> getStatus(@PathVariable String processInstanceId) {
        return ResponseEntity.ok(loanProcessService.getLoanStatus(processInstanceId));
    }
}
