# framework — Task dispatch documentation

| File | Content |
|---|---|
| [concept.md](concept.md) | Task, Task worklist, Worker, Workshop and Dispatcher roles |
| [design.md](design.md) | Public type, dispatch and license contracts |
| [design-worklist.md](design-worklist.md) | Task worklist API and caller example |
| [design-failure-recorder.md](design-failure-recorder.md) | Recorder of failures of units of work |
| [design-timed-scope.md](design-timed-scope.md) | Body run between a start step and a completion step |
| [design-history.md](design-history.md) | Bounded history with depth-bounded entry |
| [design-label-record.md](design-label-record.md) | Label record and call label lineage |
| [design-snapshot.md](design-snapshot.md) | Ordinal index and persistent snapshot API and caller example |
| [design-tables.md](design-tables.md) | Dependency tables: entry, tables, observer, caller example |
| [design-nested-evaluation.md](design-nested-evaluation.md) | evaluateNested: bounded evaluations per call stack and the hand-off to a new one |
| [design-sarif.md](design-sarif.md) | SARIF log builder: result, step and location types and the tree layout |
| [design-keyed-difference.md](design-keyed-difference.md) | itemsMissingFrom: the items of one list whose key another list lacks |
| [design-rollback.md](design-rollback.md) | Nested rollback API and caller example |
| [design-reuse.md](design-reuse.md) | Reuse table API and caller example |
| [design-selection.md](design-selection.md) | Selected targets API and caller example |
| [design-ranked-queues.md](design-ranked-queues.md) | Ranked queues API and caller example |
| [design-occurrence-memo.md](design-occurrence-memo.md) | Occurrence memo API and caller example |
| [design-immutable-stack.md](design-immutable-stack.md) | Immutable stack API and caller example |
| [design-scoped-result.md](design-scoped-result.md) | Scoped result: one result visible to a lookup during one synchronous step |
| [design-record-graph.md](design-record-graph.md) | Record graph traversal, union and retained IDs |
| [design-keyed-worklist.md](design-keyed-worklist.md) | Keyed worklist API and caller example |
| [design-live-counts.md](design-live-counts.md) | Live counts API and caller example |
| [design-active-entries.md](design-active-entries.md) | Active entries API and caller example |
| [design-rounds.md](design-rounds.md) | Repeated rounds API and caller example |
| [design-result-worklist.md](design-result-worklist.md) | Result worklist API and caller example |
| [design-postorder.md](design-postorder.md) | Post-order task worklist API and caller example |
| [design-active-frames.md](design-active-frames.md) | Active frame stack classes, group close and caller example |
| [design-operand-read.md](design-operand-read.md) | Operand read cases and combinators |
| [design-transfer-result.md](design-transfer-result.md) | Transfer result and factory |
| [design-worker-scope.md](design-worker-scope.md) | Scoped Worker calls |
| [design-worker-steps.md](design-worker-steps.md) | Ordered reads and conditional Worker continuation |
| [spec.md](spec.md) | Execution order and cleanup of pending Tasks and steps |
| [spec-snapshot.md](spec-snapshot.md) | Lookup, change and changed-key traversal steps, invariants and cost |
| [spec-tables.md](spec-tables.md) | Table evaluation order, invariants, termination |
| [spec-nested-evaluation.md](spec-nested-evaluation.md) | Count per call stack, hand-off steps, invariants and cost |
| [spec-rollback.md](spec-rollback.md) | Nested rollback rounds and undo order |
| [spec-reuse.md](spec-reuse.md) | Reuse correspondence between recorded and current inputs |
| [spec-selection.md](spec-selection.md) | Partial selection steps and invariants |
| [spec-ranked-queues.md](spec-ranked-queues.md) | Ranked queue order and complexity |
| [spec-occurrence-memo.md](spec-occurrence-memo.md) | Occurrence selection and invalidation |
| [spec-failure-recorder.md](spec-failure-recorder.md) | Failure recording steps |
| [spec-timed-scope.md](spec-timed-scope.md) | Start, body and completion order |
| [spec-history.md](spec-history.md) | Entry, bound and exit steps of the history |
| [spec-label-record.md](spec-label-record.md) | Label record and lineage steps |
| [spec-scoped-result.md](spec-scoped-result.md) | Scoped result execution |
| [spec-record-graph.md](spec-record-graph.md) | Visiting, union and collection steps |
| [spec-keyed-worklist.md](spec-keyed-worklist.md) | Keyed worklist enqueue and take steps |
| [spec-live-counts.md](spec-live-counts.md) | Live count update steps |
| [spec-active-entries.md](spec-active-entries.md) | Active entry lookup and entry steps |
| [spec-rounds.md](spec-rounds.md) | Round order, commit and rollback steps |
| [spec-result-worklist.md](spec-result-worklist.md) | Result worklist evaluation, reduction order and invariants |
| [spec-postorder.md](spec-postorder.md) | Post-order task walk order, invariants and complexity |
| [spec-active-frames.md](spec-active-frames.md) | Active frame registration, group, reader and group close steps |
| [spec-operand-read.md](spec-operand-read.md) | Read precedence and query order |
| [spec-transfer-result.md](spec-transfer-result.md) | Continuation sets and completion without a successor |
| [spec-worker-scope.md](spec-worker-scope.md) | Scope invocation order |
| [spec-worker-steps.md](spec-worker-steps.md) | Read and continuation order |
| [impl.md](impl.md) | Reflection API findings and build dependencies |
| [glossary/index.md](glossary/index.md) | Established terms and entry files |
| [llms.txt](llms.txt) | Agent-facing documentation entry point |
| [llms/index.md](llms/index.md) | Core API page and generated aggregate |
