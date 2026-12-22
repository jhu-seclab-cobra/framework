# Glossary — Dispatch

Task dispatch: the units of work, the functions that perform them, the classes that group those functions, and the registry that routes one to the other.

---

## Tasks and Workers

### Task
- **Definition:** A typed unit of work whose dispatch key consists of a license name and a set of property strings.
- **Example:** `ITask.ID("greet", emptySet())` with a Task payload → one Task selecting registrations for that key.
- **Source:** `ITask.kt` `ITask` `ID`

### Task worklist
- **Definition:** A stack of pending Tasks and steps that runs each child and its descendants before the next step queued by its parent.
- **Example:** A Task queues two children and then a step → the Task worklist completes both children in order before running the step.
- **Source:** `TaskWorklist.kt` `TaskWorklist`

### Worker
- **Definition:** A function that performs one Task synchronously and returns its result.
- **Example:** A Task with key greet → a Worker that returns true when it processes that Task.
- **Source:** `IWorker.kt` `IWorker`

### `OperandRead`
- **Definition:** The result of one query for an input: the delivered payload, or the reason the query supplied none.
- **Example:** A query for an omitted optional input → `OperandRead.Missing`; a query that has yet to complete → `OperandRead.Pending`.
- **Source:** `OperandRead.kt` `OperandRead`

### `TransferResult`
- **Definition:** The set of continuation kinds a completed step permits, with a flag for completion without a successor.
- **Example:** A step that can continue or raise → the `mayRaise` result of a factory, holding the normal and the exceptional kind.
- **Source:** `TransferResult.kt` `TransferResult`

## Workshops and Dispatch

### Workshop
- **Definition:** A class that groups related Workers as annotated properties, shares resources through its instance and supplies registrations through reflective license discovery.
- **Example:** A class with one licensed Worker property → a Workshop exposing that Worker to registration.
- **Source:** `AbcWorkshop.kt` `AbcWorkshop`; `WorkLicense.kt` `WorkLicense`

### Dispatcher
- **Definition:** The registry that maps each Task dispatch key to the Workers registered for it.
- **Example:** Register Worker A for `ITask.ID("greet", emptySet())` → the Dispatcher returns A for that key.
- **Source:** `IDispatcher.kt` `IDispatcher`, `RegisterMode`; `AbcDispatcher.kt` `AbcDispatcher`

## Worker registration

### Registration Mode
- **Definition:** The rule a Dispatcher applies when registering a Worker for a key that already has a registration.
- **Example:** Register Worker A and then Worker B for one key with `ATTACH` → A executes before B, and B supplies the result when both calls return.
- **Source:** `IDispatcher.kt` `RegisterMode`; `AbcDispatcher.kt` `register`, `chain`

| Member | Definition | Reference | Literature | Tools |
|---|---|---|---|---|
| `REPLACE` | The new Worker replaces all Workers registered for the key. | none | none | none |
| `ATTACH` | The Dispatcher appends the new Worker so that all Workers for the key run in registration order. | none | none | none |
