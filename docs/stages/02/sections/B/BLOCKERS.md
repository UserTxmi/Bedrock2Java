# E02-B · Blockers and limits

No open implementation or interface blocker for B1–B4. Scope is **observable View → source inventory**. Director review is pending on [draft #20](https://github.com/UserTxmi/Bedrock2Java/pull/20); no acceptance or integration is implied.

| Item / D108 | Observed vs. expected, scope and action |
|---|---|
| Physical-only evidence · UNTESTED by B | Two physical inputs differing only by an empty internal container can have the same leaf map. View has no entry for an empty container, empty directory, compressed size, CRC or archive metadata. B can reject a *visible* container with leaves but no manifest, not distinguish invisible ones. Physical capture belongs to A; no shared change or assumed physical proof. |
| Sanitized Fault detail · PASS for B's code-only contract | Typed Fault exposes a stable code only. Do not infer file/private paths from exceptions; downstream handler supplies its own appropriate user-facing context. |
| Cancellation · PASS cooperative / UNTESTED hard preemption | Monotonic clock and interrupt checks between bounded operations. Initial immutable View construction, trusted class loading, upstream capture, and asynchronous hard termination are not measured as part of B's reader bound. JVM's 256 MiB maximum heap is not a process RSS cap or universal memory guarantee. |
| Linux test evidence · PASS within limits | In-memory typed test & socket-denied subprocess are distinct. Private checkout + Gradle offline does not itself prove runtime confinement. Linux namespace-only isolation was unavailable; explicit socket refusal was checked instead. Other OS, native Windows, whole-product I/O, physical archives, CLI/graphs/reports, actual Graves or game: UNTESTED here. |
| Git CLI credential · BLOCKED / remote path · PASS | Noninteractive Git push dry-run rc 128, no usable shell credential. Used authenticated Git data API with expected-head, force=false and exact tree check. No credential fetched or exposed; no change to access or CI. |

## R1 · issue #23

No open B-side correctness blocker observed on the [reviewed correction](R1.md). Native HTTPS push is still BLOCKED (noninteractive dry-run status 128); the existing authorized Git data API route does not need shell credentials. The typed pre-copy observation uses one valid padded manifest and a warmed Linux/HotSpot thread counter: it excludes a whole payload clone on that path, not allocations by other processes or the upstream creation of a View. B does not validate the physical capture or resolve the graph. Those and non-Linux evidence remain UNTESTED here; #23 stays open for the director.
