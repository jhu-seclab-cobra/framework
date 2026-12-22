# COBRA Framework -- Concepts & Terminology

## 1. Context

**Problem Statement**
Static analysis and interpretation systems dispatch heterogeneous node types to specialized handlers. Without a structured dispatch mechanism, handlers become coupled to the traversal engine. A common abstraction decouples Task identification from Task execution.

**System Role**
The framework supplies Task scheduling, dispatch, Worker registration, annotation discovery, [OperandRead](glossary/glossary-dispatch.md#operandread) and [TransferResult](glossary/glossary-dispatch.md#transferresult). Callers choose payloads, continuation kinds and routing.

**Data Flow**
- **Inputs:** Tasks (typed units of work with identifiers) from analysis modules.
- **Outputs:** Results returned by Workers.
- **Connections:** [Analysis module] → [Dispatcher] → [Worker] → [Result]

**Scope Boundaries**
- **Owned:** Task identification, scheduling through a Task worklist, Worker licensing, Worker dispatch, [Registration Mode](glossary/glossary-dispatch.md#registration-mode), Workshop discovery, the generic `OperandRead` cases with their combinators, the generic `TransferResult` with its factory.
- **Not Owned:** Read payloads, continuation kinds and successor routing, concrete Task/result definitions, AST structures, analysis algorithms, graph construction, selection of child Tasks, concurrency.

## 2. Concepts

**Conceptual Diagram**
```
  Workshop ---- registers a Worker by dispatch key and Registration Mode ----> Dispatcher
  Analysis module ---- looks up a Worker by dispatch key ----> Dispatcher
  Analysis module ---- supplies a Task ----> Worker ---- returns a result ----> Analysis module
```

**Core Concepts**

- **Name:** [Task](glossary/glossary-dispatch.md#task)
  - **Role:** Gives the analysis module a unit of work to dispatch.
  - **Scope:** The Dispatcher uses the dispatch key to select a Worker. The Worker processes the payload.
  - **Relationships:** Tasks with different payloads can share a dispatch key and select the same registration.

- **Name:** [Task worklist](glossary/glossary-dispatch.md#task-worklist)
  - **Role:** Lets a parent defer a step until its children finish without using a recursive call for each child.
  - **Scope:** Orders Tasks and steps chosen by the caller.
  - **Relationships:** The caller supplies the function that runs a Task and may use a Dispatcher to select a Worker.

- **Name:** [Worker](glossary/glossary-dispatch.md#worker)
  - **Role:** Runs the Task processing supplied by an analysis module.
  - **Scope:** Execution only; excludes routing, discovery and traversal.
  - **Relationships:** A Workshop supplies Workers and a Dispatcher selects them.

- **Name:** [Dispatcher](glossary/glossary-dispatch.md#dispatcher)
  - **Role:** Decouples analysis code from the Worker that processes a Task.
  - **Scope:** Registration and lookup; excludes Task creation and Worker lifetime.
  - **Relationships:** A Workshop populates the Dispatcher; Registration Mode governs repeated keys.

- **Name:** [Registration Mode](glossary/glossary-dispatch.md#registration-mode)
  - **Role:** Makes repeated-key registration behavior explicit.
  - **Scope:** Replace or attach; excludes order across distinct keys.
  - **Relationships:** Selected per registration or by the license annotation.

- **Name:** [Workshop](glossary/glossary-dispatch.md#workshop)
  - **Role:** Groups Workers that share analysis resources.
  - **Scope:** Worker grouping, discovery and registration; excludes dispatch and traversal.
  - **Relationships:** For each license annotation on a Worker property, the Workshop registers the Worker with a Dispatcher under the corresponding dispatch key.

## 3. Contracts & Flow

**Data Contracts**
- **With analysis modules:** Modules define Tasks, Workers and license annotations. They register Workers through a Workshop or directly with a Dispatcher, then look up a Worker by the [dispatch key](design.md#itaskid) of a Task.
- **With traversal engines:** The analysis module chooses which Tasks to queue and when to resume each one. The optional Task worklist runs them synchronously in [depth-first order](spec.md). The caller manages concurrency.

**Internal Processing Flow**
A Workshop supplies registrations to a Dispatcher, the analysis module selects a Worker for a dispatch key, and the Worker returns the result. The [Workshop contract](design.md#abcworkshopw--iworker-) specifies how discovery determines registration order.

## 4. Scenarios

- **Typical:** A worklist-driven analyzer creates a Workshop with transfer functions for each AST node type. Each is annotated with a node-specific license. The Workshop discovers all licensed Workers and registers them in a Dispatcher. The worklist driver dispatches by node type during traversal.

- **Boundary:** None of the Worker properties in a Workshop have license annotations. The Workshop registers no Workers and leaves the Dispatcher’s registrations unchanged.

- **Interaction:** Two Workshops register Workers with the same Dispatcher. The driver can select Workers from either Workshop by dispatch key. If both Workshops use the same key, the [Registration Mode](glossary/glossary-dispatch.md#registration-mode) of the later registration determines which Workers run.

See [design.md](design.md) for type specifications and method signatures.
