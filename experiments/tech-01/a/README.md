# TECH-01 A · Cloud build and publication

**Finding:** this managed Linux host built, tested and packaged a two-module Java 25 project from a clean checkout,
then rebuilt from cached dependencies in Gradle offline mode. The experiment is sufficient for **section A’s Java smoke
workflow**, not for a complete Fabric build, disconnected-machine portability, playable conversion, or integration.
Native Windows, gameplay and E01 were not executed.

Frozen base: `341a36ad1bb246c83429bcca4e02ef14f1eb56ef`; section: `research/tech-01-a`;
PR destination: `research/tech-01`. Only `experiments/tech-01/a/` is part of the section diff. All 27 frozen checksums
passed before experiments. No pre-existing section changes were overwritten. ENV-01 was consulted; its default Java 21
runtime limitations were addressed by an isolated, digest-verified JDK 25, not a system upgrade.

## Evidence by task

| Task | Primary evidence | What was established; scope boundary |
|---|---|---|
| A1 | [Toolchain checks](evidence/a1.md), [pins and digests](toolchain.json), [wrapper checksums](wrapper.SHA256SUMS) | Temurin 25.0.5.1+2, real release-25 compile and JAR launch, Gradle 9.8.2 with positive and negative digest checks. Verified exact Mojang metadata, Loom/Loader/Fabric API POMs and JARs; did not combine them into a mod. |
| A2 | [Publication test](publication/README.md), [immutable Git objects](publication/objects.json) | A separate authorized branch added, updated and removed a two-file UTF-8/synthetic PNG pair. Three exact parent/full-tree and byte comparisons. Final auxiliary tree equals frozen base; no force or merge. |
| A3 | [Resources, protocol and recovery](evidence/a3.md) | Nine visible CPUs, 10,206,448 KiB visible RAM, initially ~5.22 GB scratch and ~19.87 GB separate disk available. No measurable cgroup quota; same-instance marker and fresh remote recovery are separate results. Reboot/replacement untested. |
| A4 | [Smoke project](smoke), [build evidence](evidence/a4.md) | Jackson Databind 2.23.1, JUnit 6.1.3; three named tests and zero skips/errors/failures per successful phase. Strict Gradle verification, real classfile major 69, two JARs and a ZIP with identical hashes across cold, warm and offline. |
| A5 | [Linux and Windows runbook](RUNBOOK.md), [independent replay](evidence/a5.md), [measured values](evidence/runbook-linux.json) | Clean Linux bootstrap and build procedure independently exercised, including generated launcher. Pinned Windows archive verified; running it and the proposed Windows CI job remains UNTESTED. |
| A6 | [Independent review](evidence/a6.md) | Separate reviewers checked publication history, dependency hashes and section scope. No reviewer claims independent GitHub identity: the connector acted as UserTxmi. PR handoff records final immutable Git head and readback. |

## Headline build measurements

Primary repeated series in the same Linux cloud, empty Gradle home for cold; retained cache with `clean`,
`--no-build-cache`, `--rerun-tasks`, strict verification, two workers maximum for warm/offline.
The number of Gradle workers is independent of the number of research subagents. See A4/A5 for other
samples and measurement limitations.

| | Cold | Warm | Offline (Gradle) |
|---|---:|---:|---:|
| Wall time (s) | 58.822 | 15.904 | 13.975 |
| Sampled sum of process RSS (KiB) | 1,166,744 | 770,968 | 781,008 |
| Separate Linux runbook reproduction (s) | 46.792 | 13.680 | 12.682 |

The sampled sum is not a cgroup peak or reserved memory. Dependency cache: 71 regular files, 4,493,943 logical
bytes; wrapper cache: 719 files, 170,459,209 logical bytes. These are subsets of total Gradle home usage.
A prepared-cache Gradle offline build passed; an isolated OS-network namespace could not provide loopback for
Gradle IPC under existing restrictions. Do not infer full network-disconnected execution. If that is an acceptance
criterion use a runner that preserves loopback while denying outbound traffic.

## Integrity and operating limits

`wrapper.SHA256SUMS` refers to **checkout bytes** under the repository’s attributes. A checked-out `gradlew.bat`
has CRLF while Git stores an LF blob. For API transport use canonical bytes from `git cat-file blob <oid>`
and preserve modes, not arbitrary checkout copies. The 34 smoke dependency hashes were compared against Maven
Central's published sidecars; checksum equality against the same publisher is not an independent signature.
Temurin binaries and dependency caches were **not** committed. The checked-in binary is the verified Gradle wrapper JAR.

Use the [section manifest](SHA256SUMS) from this directory with `sha256sum -c SHA256SUMS`
on the stated checkout configuration. It covers section files except this self-referential manifest.
The exact final commit, PR link and remote verification live **outside this commit**, in the PR/Spanish handoff.
No release, sibling merge, joint research integration, stage acceptance or global permission change was performed.
