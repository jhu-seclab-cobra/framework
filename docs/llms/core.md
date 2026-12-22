# Core

> Task dispatch, Worker execution, and annotation-based licensing.

## Quick Start

```kotlin
import edu.jhu.cobra.framework.AbcDispatcher
import edu.jhu.cobra.framework.ITask
import edu.jhu.cobra.framework.IWorker

data class ExampleTask(override val uid: ITask.ID) : ITask
val task = ExampleTask(ITask.ID("example", emptySet()))
val dispatcher = AbcDispatcher<ExampleTask, Boolean>()
dispatcher.register(task.uid, IWorker { true })
check(checkNotNull(dispatcher.dispatch(task.uid)).work(task))
```

## API

- **`ITask`** — Unit of work with `uid: ITask.ID`.

- **`ITask.ID(license: String, props: Set<String>)`** — Dispatch key. Structural equality, case-sensitive.

- **`TaskWorklist<T : ITask>(runTask: TaskWorklist<T>.(T) -> Unit)`** — Runs each pushed Task with the worklist as receiver. Use one instance per concurrent traversal.

- **`TaskWorklist<T>.push(task: T): Unit`** — Queues a Task for `runTask`.

- **`TaskWorklist<T>.resume(task: T, step: () -> Unit): Unit`** — Queues a step of the Task after children queued before it in the same callback.

- **`TaskWorklist<T>.drain(): Unit`** — Runs pending work synchronously until empty. A nested call on the same instance throws `IllegalStateException`. A callback failure discards pending work and propagates to the caller.

- **`IWorker<T : ITask, R>`** — Processes a Task, returns a result. `fun interface`.

- **`IWorker<T, R>.work(task: T): R`** — Synchronous. Result type `R` determined by caller.

- **`OperandRead<out T>`** — Sealed read result with five cases: `Value<T>(value: T)` holds one delivered payload; `Missing` means the optional input was omitted; `Absent` means the requested binding is absent; `Bottom` means the completed read has no result; `Pending` means the query has yet to complete.

- **`inline fun <T, R> OperandRead<T>.mapRead(transform: (T) -> R): OperandRead<R>`** — Wraps the transformed payload in `Value`. Other cases pass through without calling `transform`.

- **`inline fun <T, R> OperandRead<T>.thenRead(next: (T?) -> OperandRead<R>): OperandRead<R>`** — Returns the dependent read of the payload, or of null for `Missing`. Returns `Pending` for incomplete input and `Bottom` for `Absent` or `Bottom` without calling `next`.

- **`inline fun <A, B, R> combineReads(left: OperandRead<A>, right: OperandRead<B>, finish: (A?, B?) -> R): OperandRead<R>`** — Calls `finish` once when both inputs supply arguments; otherwise returns `Pending` or `Bottom`.

- **`fun <T> Sequence<OperandRead<T>>.collectReads(): OperandRead<List<T?>>`** — Consumes a finite sequence once and returns the ordered list or the aggregate case.

- **`TransferResult<K : Any>`** — Exposes `continuations: Set<K>` and `completesWithoutSuccessor: Boolean`. The constructor is private; equality uses both properties.

- **`TransferResult.Factory<K : Any>(normal: K, exceptional: K)`** — Fixes the two kinds and supplies `applied` (normal only), `bottom` (no continuation), `noContinuation` (no continuation, completes without a successor) and `mayRaise` (normal then exceptional). Throws `IllegalArgumentException` for equal kinds.

- **`TransferResult.Factory<K>.noNormal(continuations: Set<K>): TransferResult<K>`** — Accepts a nonempty set excluding the normal kind. Throws `IllegalArgumentException` otherwise.

- **`RegisterMode`** — Selects the [Registration Mode](../glossary/glossary-dispatch.md#registration-mode) for a repeated key.

- **`IDispatcher<W : IWorker<*, *>>`** — Routes Tasks to Workers.

- **`IDispatcher<W>.dispatch(forTask: ITask.ID): W?`** — Returns registered Worker or null.

- **`IDispatcher<W>.dispatch(forTask: ITask.ID, fallback: ITask.ID): W?`** — Looks up `forTask`, then `fallback` on a miss. Returns null if neither key is registered.

- **`IDispatcher<W>.register(forTask: ITask.ID, toWorker: W, mode: RegisterMode = ATTACH): Unit`** — Binds Worker to Task ID per `mode`.

- **`AbcDispatcher<T : ITask, R>()`** — `IDispatcher<IWorker<T, R>>` implementation. `ATTACH` runs existing then new Worker and returns the new Worker's result.

- **`inline fun <T : ITask, R> IWorker<T, R>.workIn(task: T, scope: (commitIf: (R) -> Boolean, body: () -> R) -> R, noinline commitIf: (R) -> Boolean): R`** — Run the Worker inside the supplied scope.

- **`inline fun <P, N, R> readOne(position: P, read: (P) -> N, finish: (N) -> R): R`** — Read one position before finishing.

- **`inline fun <P, N, R> readTwo(first: P, second: P, read: (P) -> N, finish: (N, N) -> R): R`** — Read both positions in order.

- **`inline fun <P, N, R> readAll(positions: Sequence<P>, read: (P) -> N, finish: (List<N>) -> R): R`** — Pass the ordered results to the finish function.

- **`fun <T : ITask, R> IWorker<T, R>.continueIf(test: (R) -> Boolean, after: (R) -> R): IWorker<T, R>`** — Transform the result only when the predicate succeeds.

- **`AbcWorkshop<W : IWorker<*, *>>`** — Groups licensed Workers for registration.

- **`AbcWorkshop<W>.licensedWorkers(): Map<ITask.ID, W>`** — Returns the licensed Workers. Raises `IllegalStateException` when a licensed property is null.

- **`AbcWorkshop<W>.registerTo(dispatcher: IDispatcher<W>): Unit`** — Registers every licensed Worker, one registration per license annotation, with the annotation's `RegisterMode`.

- **`@WorkLicense`** — Meta-annotation for custom license annotation classes.

- **`WorkLicense.getTaskID(annotation: Annotation): ITask.ID`** — Extracts ID from annotation instance; `RegisterMode`-typed properties excluded. Raises `IllegalStateException` when the annotation class has no primary constructor.

- **`WorkLicense.getTaskID(cls: Class<*>, vararg props: String): ITask.ID`** — Constructs ID from class + props.

- **`WorkLicense.isTaskID(taskID: ITask.ID, forLicense: Class<*>): Boolean`** — Checks ID matches license class.

## Configuration

- Select registration behavior with `RegisterMode.REPLACE` or the default `ATTACH`.
- Declare at most one `RegisterMode` property on a custom license annotation; `registerTo` defaults to `ATTACH` when none is declared.
- Import `edu.jhu.cobra.framework.getTaskID` and `edu.jhu.cobra.framework.isTaskID` to call the `WorkLicense` companion extensions.

## Gotchas

- `@WorkLicense` targets `ANNOTATION_CLASS`. Applying it to a property is a compile error.
- `licensedWorkers()` and `registerTo()` use `kotlin-reflect`. The `kotlin-reflect` artifact must be on the classpath.
- `licensedWorkers()` reads `declaredMemberProperties`; inherited properties are not discovered.
- Tasks can share an `ITask.ID`. Direct construction accepts any `license` string. The [`Class.name` used by `WorkLicense.getTaskID`](../design.md#itaskid) distinguishes license classes with the same simple name in different packages.
- Default `register` mode is `ATTACH`: registering the same `ITask.ID` twice runs both Workers. Pass `RegisterMode.REPLACE` to overwrite.
- `licensedWorkers()` keeps the last reflected property for a duplicate key; `registerTo()` applies Registration Mode in reflection iteration order, with no source declaration order guarantee.
- `AbcDispatcher` is not thread-safe; synchronize shared use in the caller.
- An annotation with several `RegisterMode` properties violates the input contract; current discovery does not reject it, so never depend on which property it selects.
- `IWorker.work` is synchronous. Callers manage concurrency (coroutines, thread pools).
