# Contribution workflow

Use English in engineering artifacts and Spanish for director communications. Keep commits focused. Preserve unique work remotely before cleanup. Never rewrite approved or shared history.

## Stage lifecycle

1. Prepare reviewed contracts, test inputs, expected outputs and independent write scopes in advance. Freeze one base SHA. The director authorizes execution.
2. Create stage/01 from that base and section/01-a, section/01-b, section/01-c from the same SHA. Use task/01-a-t01 for concurrent work, fix/01-a-001 for corrections, research/tech-01 for experiments and hotfix/001 for authorized stable fixes. Substitute the actual stage number.
3. Use isolated worktrees. Integrate verified task commits internally, squashing where useful. Push meaningful checkpoints. Open one PR per section targeting stage/01. Link issues for defects. Do not expose private test inputs.
4. DOT 01 coordinates E01, DOT 02 E02, DOT 03 E03, then repeat by numeric stage. Assign an integrator explicitly for research and UI-01. A coordinator delegates all technical actions. Early integration may proceed without changing sibling contracts or requiring pending sections to consume new work.
5. Use merge commits for section and stage PRs. Run full integration on the resulting tree. Resolve conflicts in a scoped branch with retesting. Open one stage PR to main. Record candidate SHA, tree, toolchain, artifact hashes and results. Director tests on their PC. Changes invalidate affected checks and require a fresh candidate and acceptance.
6. Only after explicit director approval integrate the verified tree into main. Verify tree identity and tag the approved commit. Decide each public Release separately. Version by SemVer independently of stage IDs.

## GitHub setup checklist · pending

- Review least-privilege identities and repository-scoped access. Separate owner and automation credentials where possible. Verify actual actors before enabling required approvals. An author cannot self-approve.
- Protect main against direct writes, deletion and force pushes. Require PRs, resolved discussions, real checks, director authorization and no autonomous merge. Restrict bypass permissions. Confirm actual enforcement with a harmless test branch.
- Protect stage/* against direct development pushes, deletion and force pushes. Allow designated integration via PR. Keep task/section writes scoped. Activate required status checks only after corresponding workflows exist.
- Use focused tests for tasks, contracts and architecture on section PRs, combined Linux/Windows checks on integration and the applicable full corpus for candidates. Avoid giving untrusted PRs write credentials. No workflow is installed by this kit.

## Commit example

    feat(bedrock-reader): parse behavior pack manifests

    Stage: E01
    Section: E01-A
    Task: E01-A-T03
    Coordinator: DOT-01

Use feat, fix, refactor, test, docs, perf, build, ci, chore or revert. Keep plans in Markdown, defects in Issues and integrations in PRs.
