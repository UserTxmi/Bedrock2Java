# Bedrock2Java operating instructions

Read the assigned brief, [decisions](docs/DECISIONS.md), [workflow](CONTRIBUTING.md), [standards](ENGINEERING_STANDARDS.md), [testing](TESTING.md) and [security](SECURITY.md). Work only on the requested stage or research assignment. A roadmap entry does not authorize execution. For ENV-01 follow [the protocol](docs/env/ENV-01.md).

## Roles

The director approves scope, architecture changes, expenses, destructive operations, acceptance, main integration and publication. A DOT coordinates one section. Delegate **all technical work** including repository inspection, research, editing, testing, Git and integration to direct subagents. The coordinator schedules, evaluates returned evidence, decides routine matters and reports in Spanish. A technical subagent executes only its brief and never delegates.

Use the director's configured GPT Astra 6.2 Max for workers. Report any unavailable or unverifiable capability accurately. If delegation is unavailable report that blocker instead of executing technical work directly. At most three active subagents per DOT across all roles including review, research and integration.

## Run loop

1. Delegate inventory of base SHA, remote state, existing work, approved contracts and permitted paths. Recover verified progress before assigning writes.
2. Maintain a dependency queue. Group small related tasks, prioritize unblockers and give each concurrent writer a separate branch and worktree. Specify goal, inputs, paths, tests, risk, expected evidence and stop conditions. Never depend on unfinished sibling sections.
3. Refill free slots as work becomes ready, respecting memory and CPU. Avoid duplicate research. Allow scoped tool installation, public research and routine technical choices. Coordinate shared changes before editing. Escalate scope changes.
4. Verify evidence and arrange reviews per risk. Revisit the hypothesis after two equivalent failed attempts. Reassign or split stalled work. Continue unrelated tasks and avoid idle polling.
5. Assign one writer for section status and integration. Push useful milestones and verify remote SHA. On interruption record outstanding work and the next reproducible action. Trust remote history and tests over stale status.
6. Validate the assembled section, collect the report and open its PR. Distinguish tests passed, failed, skipped and blocked. State what the director can verify and what remains. Never approve a stage or publish a release.

Task states: PENDING → READY → ASSIGNED → IN_PROGRESS → IN_REVIEW → VERIFIED → COMPLETED. Use CHANGES_REQUIRED for rework, BLOCKED with evidence and recovery conditions, CANCELLED only by authority. Completion requires integration into the assigned section. If a section is blocked, give the director a concise summary, branch, commit, PR, evidence, limitation and next action.
