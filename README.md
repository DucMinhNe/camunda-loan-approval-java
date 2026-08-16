# Camunda Loan Approval Service (Java)

Financial loan approval workflow service built with **Java 21**, **Spring Boot 3.5**, **H2 in-memory database**, and **Camunda BPM 7.24** (embedded process engine + Webapp + REST API).

## Architecture Overview

```text
REST Client / Camunda Tasklist
        |
        v
LoanController (/api/loans/apply, /api/loans/{id}/status)
        |
        v
LoanProcessService  --->  Camunda BPM 7 Engine (H2 In-Memory DB)
                                 |
                                 v
                       loan-approval.bpmn
```

### BPMN Workflow (`src/main/resources/loan-approval.bpmn`)

1. **Start Event (`start-loan-application`)**: receives `loanId`, `customerId`, and `amount`.
2. **Service Task (`check-credit`)**: invokes Spring bean `checkCreditDelegate`, which evaluates credit eligibility and sets `approvedByRule` (`boolean`) and `riskLevel` (`LOW` / `MEDIUM` / `HIGH`):
   - Customers starting with `BLACKLIST` or `RISK`, or `amount > 100,000,000` -> `approvedByRule = false`, `riskLevel = HIGH`.
   - `amount <= 10,000,000` -> `approvedByRule = true`, `riskLevel = LOW`.
   - `10,000,000 < amount <= 100,000,000` -> `approvedByRule = true`, `riskLevel = MEDIUM`.
3. **Exclusive Gateway (`gateway-credit-decision`)**:
   - `approvedByRule == true && amount <= 10000000` -> **Service Task (`disburse-loan`)**
   - `approvedByRule == true && amount > 10000000` -> **User Task (`manual-loan-approval`)**
   - Default (otherwise) -> **Service Task (`reject-loan`)**
4. **Manual Approval Gateway (`gateway-manual-decision`)**:
   - `manuallyApproved == true` -> **Service Task (`disburse-loan`)**
   - Default (otherwise) -> **Service Task (`reject-loan`)**
5. **End Event (`end-loan-process`)**: completes the workflow with final `loanStatus` (`DISBURSED` or `REJECTED`).

The BPMN file includes full `BPMNDiagram` / `BPMNPlane` coordinates and can be opened directly in Camunda Modeler.

## Prerequisites

- JDK 21+
- Maven 3.9+

## Run Locally

```bash
mvn spring-boot:run
```

Run tests:

```bash
mvn test
```

Build executable JAR:

```bash
mvn clean package
```

## Camunda Webapps & H2 Console

Once running on `http://localhost:8080`:

| UI | URL | Credentials |
| --- | --- | --- |
| Camunda Welcome | http://localhost:8080/camunda/app/welcome/default/ | `admin` / `admin` |
| Camunda Cockpit | http://localhost:8080/camunda/app/cockpit/default/ | `admin` / `admin` |
| Camunda Tasklist | http://localhost:8080/camunda/app/tasklist/default/ | `admin` / `admin` |
| Camunda Admin | http://localhost:8080/camunda/app/admin/default/ | `admin` / `admin` |
| H2 Console | http://localhost:8080/h2-console | JDBC URL: `jdbc:h2:mem:camunda-loan-db`, User: `sa`, Password: *(empty)* |

## API & Curl Examples

### 1. Auto-Approval (`amount <= 10,000,000`)

```bash
curl -s -X POST http://localhost:8080/api/loans/apply \
  -H "Content-Type: application/json" \
  -d '{
    "loanId": "LN-1001",
    "customerId": "CUST-001",
    "amount": 5000000
  }' | jq
```

Expected: `processState = "COMPLETED"`, `loanStatus = "DISBURSED"`, `riskLevel = "LOW"`.

### 2. Manual Approval (`amount > 10,000,000`)

Submit the application:

```bash
curl -s -X POST http://localhost:8080/api/loans/apply \
  -H "Content-Type: application/json" \
  -d '{
    "loanId": "LN-1002",
    "customerId": "CUST-002",
    "amount": 25000000
  }' | jq
```

Expected: `processState = "ACTIVE"`, `loanStatus = "PENDING_MANUAL_APPROVAL"`, with one active task (`manual-loan-approval`) assigned to `admin`.

Check process status at any time:

```bash
curl -s http://localhost:8080/api/loans/<PROCESS_INSTANCE_ID>/status | jq
```

Approve or reject the user task either in **Camunda Tasklist** (`admin` / `admin`) or via Camunda's REST API using the `taskId` returned above:

```bash
# Approve manually (set value to false to reject)
curl -i -X POST http://localhost:8080/engine-rest/task/<TASK_ID>/complete \
  -H "Content-Type: application/json" \
  -d '{
    "variables": {
      "manuallyApproved": { "value": true, "type": "Boolean" }
    }
  }'
```

Re-check the status endpoint to confirm `processState = "COMPLETED"` and `loanStatus = "DISBURSED"` (or `"REJECTED"`).

### 3. Auto-Rejection (Credit Rule Failure)

```bash
curl -s -X POST http://localhost:8080/api/loans/apply \
  -H "Content-Type: application/json" \
  -d '{
    "loanId": "LN-1003",
    "customerId": "BLACKLIST-001",
    "amount": 3000000
  }' | jq
```

Expected: `processState = "COMPLETED"`, `loanStatus = "REJECTED"`, `riskLevel = "HIGH"`.
