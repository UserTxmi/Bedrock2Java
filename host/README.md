# E01 host boundary

This module captures data and publishes an already-verified workspace. It does not interpret a pack, build a mod, sandbox the backend process, verify signer trust, or establish game runtime evidence.

## Choice of implementation (P01)

* The existing [Bedrock-Port-Toolkit data reader](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/reader.py) informed the comparison of input enumeration and budgets. Its parser/runtime is neither embedded nor executed.
* JDK [SecureDirectoryStream](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/nio/file/SecureDirectoryStream.html) can operate relative to an open directory. JDK [Files.move](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/nio/file/Files.html) does not guarantee that an atomic move refuses an existing target. Checking existence and then moving would leave a race. No such fallback is used.
* Use the JDK 25 [foreign linker](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/foreign/Linker.html) with the deployment's existing libc. No binary, JNI library or third-party runtime is shipped. [openat / O_PATH](https://man7.org/linux/man-pages/man2/open.2.html), [descriptor filesystem type](https://man7.org/linux/man-pages/man2/statfs.2.html), [fdinfo](https://man7.org/linux/man-pages/man5/proc_pid_fdinfo.5.html) and [renameat2 / RENAME_NOREPLACE](https://man7.org/linux/man-pages/man2/renameat2.2.html) provide the required operations in the narrow Linux implementation.

## Platform gate and trust

The native binding targets Linux x86-64 with the expected libc ABI, JDK 25 and trusted, native procfs. Probes must observe actual descriptor-pinned reads, link rejection and no-replace rename, including refusal to replace an empty directory. Missing native access, capabilities or local filesystem support is `HOST-001`. No permissions are changed, no tool is auto-installed, and security is never downgraded. The operator may explicitly grant the trusted application native access when launching it. The storage policy accepts only Linux ext-family or tmpfs magic; all other types are denied. The output filesystem itself must pass the publication probe. An unsupported OS is rejected before inspecting operator paths. On a supported host, anchored path metadata is necessary to check the selected roots; pack **contents** are not read until all gates pass.

The OS, JDK, deployment's temp directory, trusted local operator, selected output ancestors and backend implementation are trusted. Output ancestors must be owned by the operator or root; write access by others is permitted only with the sticky bit. The kernel holds work/parent directory identities. Private directories are created as 0700, not fixed up after exposure. No protection is claimed against a compromised kernel, a privileged actor, another malicious process with the same user identity, or power-loss durability. Publication is an atomic namespace change, not an fsync or crash-recovery guarantee.

**Windows:** Microsoft's [reparse points](https://learn.microsoft.com/en-us/windows/win32/fileio/reparse-points) and [file rename information](https://learn.microsoft.com/en-us/windows/win32/api/winbase/ns-winbase-file_rename_info) require handle-based reparse, identity, sharing and no-replace checks on a real Windows filesystem. No Windows adapter is shipped; the platform fails closed. A Linux-JVM policy-selector test is not native Windows evidence. Do not infer Windows support from Java source portability.

## Lifecycle and limits

1. Open one session for one transaction. Reject overlaps, occupied destinations and unsafe output/cache names. Traverse with single-component, no-follow, closed-on-exec handles. Neither symlinks nor special inodes are opened for data; ordinary files must have one link. The selected input mount ID cannot change beneath its root. Unknown, reserved and case-aliased names fail closed.
2. The scanner bounds depth to 6, files to 32, subdirectories to 64, bytes per file to 65,536 and pack bytes to 1,048,576. Check cancellation and deadline between operations; this is not an OS I/O watchdog. Check identity/timestamps before and after reads and confirm the inventory with a bounded metadata-only rewalk. Return immutable bytes. This is not an OS-wide filesystem snapshot.
3. Give the backend an empty private work root and a separate, operator-owned 0700 sibling cache named `.b2j-cache-v1`. A cache is not a source of trust in its contents; the producer still must verify tools and dependencies. The workspace carries no original input path. The backend owns process containment and termination; A does not claim either from filesystem permissions alone.
4. After backend completion, `verifiedOutputs()` independently enumerates the pinned work tree (never paths supplied by a receipt). It rejects aliases, links, extra empty directories, special files, mount transitions and oversized work: at most 256 entries, 24 components, 4 MiB/file and 16 MiB total. The application validates the returned bytes and producer receipt. The host remembers SHA-256 of each producer file. At commit, re-read within the same byte budgets (259 entries including three reports); require unchanged producer fingerprints and exactly the three additional nonempty root reports. One same-filesystem kernel rename publishes the entire directory only if the target is absent.
5. Failure never authorizes cleaning a user-selected destination, competing run, prior report or cache. Cleanup is bounded and limited to the newly created private staging identity. If cleanup cannot establish identity, leave the private remnant rather than widening deletion. When safe, the application may request a fresh private failure report. A later run starts anew.

## Reproduce on a supported Linux cloud

From the frozen project plus section A, provision the pinned JDK and private Gradle home as described in the stage TOOLS document, then run:

```sh
python3 gradle/bootstrap.py
java gradle/HostProbe.java
./gradlew --no-daemon -Psection=A :host:check --rerun-tasks
./gradlew --no-daemon -Psection=A -Pdelivery=true :host:check --rerun-tasks
```

The host probe reports JDK directory-stream availability, not authorization to process packs. The host module tests include an actual two-JVM publication race (two live cooperating processes gated after staging), private retry, cause-specific failures, budget edges and integrity rechecks. The Windows-only native guard test must be reported separately when no Windows host is used. Run the combined application + host delivery from the section report for end-to-end evidence.
