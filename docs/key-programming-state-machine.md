# Cosmic key programming — state machine

Living documentation for `ImmobilizerWorkflows.runKeyProgrammingWorkflow`
and `ProgrammingStateMachine.kt`. Update this when the flow changes.

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> CheckingPreconditions : program one key
    CheckingPreconditions --> Failed : adapter / voltage / ignition / coverage gate
    CheckingPreconditions --> AwaitingConfirmation : preconditions passed
    AwaitingConfirmation --> Failed : user cancels
    AwaitingConfirmation --> RequestingAuthorization : user confirms
    RequestingAuthorization --> Failed : security access refused (NRC 0x35/0x36 = stop)
    RequestingAuthorization --> SecurityWait : GM/Ford vehicle
    RequestingAuthorization --> PreparingEnrollment : other makes
    SecurityWait --> PreparingEnrollment : 10-minute countdown done
    PreparingEnrollment --> EnrollingKey : learning allowed
    PreparingEnrollment --> Failed : preconditions changed
    EnrollingKey --> Finalizing : key learned (TesterPresent keep-alive during window)
    EnrollingKey --> Failed : learning routine refused
    Finalizing --> Verifying : back to default session, module responds
    Verifying --> Success : start authorization enabled / spend credit + audit log
    Verifying --> Failed : start not enabled
    Success --> Idle : reset
    Failed --> Idle : reset
```

Rules that are not visible in the diagram:

- A credit is spent only on `Success`, never before.
- Changing diagnostic session clears the security unlock, so the
  extended session and security access happen inside enrollment,
  after the security wait.
- Non-default sessions expire on the S3 timer (~5 s); the learning
  window is held open with TesterPresent (0x3E 00) every 2 seconds.
- NRC handling: 0x21/0x78 retry, 0x37 wait and retry, everything
  else stops — especially 0x35 (invalid key) and 0x36 (too many
  attempts), where retrying risks module lockout.
- Coverage gate runs before confirmation: Honda and Mercedes are
  refused with an honest explanation, Mazda is partial (not yet
  implemented), unknown VIN proceeds with a warning.
