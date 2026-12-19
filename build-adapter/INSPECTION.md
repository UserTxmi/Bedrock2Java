# E01-C · production-artifact inspection

The caller supplies a validated e01/v1 plan and an exact candidate from its own isolated build.
Inspect **the staged final file** only after the builder has reaped its processes. Never consume an input
pack, run a class, extract a JAR, classify a dev artifact by renaming it, or infer compilation from a plausible ZIP.
A successful inspection is structural evidence; a production receipt also needs a successful pinned Loom build.
Inspecting the initializer declaration, method body and resources does not verify that Minecraft registered an item
or applied the stack size. The seven-entry policy has synthetic coverage, not a new E01 Loom-positive result.
The output constructor knows the expected project paths and must compare its inventory with that exact set.

| In-process API | Rule |
|---|---|
| `ProductionJarInspector.inspect(Path jar, Ports.Plan plan)` | Exact filename, seven expected regular files, optional directory records only for ancestors. Checked JAR manifest, metadata/schema/versions, expected compiled Java 25 initializer, plan-specific model, item definition, translation and identical PNG bytes/digest. |
| `ProductionJarInspector.inventory(Path root)` | Secure directory handles, regular files only, no symlinks or extra empty directories; dedicated, already-isolated root. Return immutable slash-relative names and SHA-256s in sorted order. No absolute paths in errors or receipts. |

Inspection compares ZIP32 central records with local record names, extents, methods, lengths and CRC;
local members are read under actual expansion bounds. Caps: 2 MiB archive, 64 records, 128 KiB/member,
512 KiB expanded total. The sole permitted class is at most 16 KiB with at most 16 methods and 32 fields.
JDK 25 ClassFile.verify uses platform resources and **one** fixed destination-interface fact: Minecraft 26.3 `net/minecraft/core/Registry`. No archive, game, network or application class loader supplies type metadata. An unknown required destination or invalid stack still fails inspection. See the [D134 provenance, release-review trigger and isolated reversal](../docs/stages/01/sections/C/R4.md).
JSON uses strict UTF-8, duplicate-key detection, bounded documents and no trailing tokens.
No nested dependencies, source JAR, services, additional classes, alternate entrypoints or external paths.
The controlled inventory caps at 64 files, 64 directories, depth 16, 4 MiB/file and 16 MiB total.
The inspector currently requires POSIX link-count attributes; inventory also needs secure directory streams.
Unsupported hosts fail closed; this is not evidence for native Windows.

## Reuse and test

The [frozen e01/v1 contract](../docs/stages/01/CONTRACTS.md) and
[TECH-01 closure](../docs/research/TECH-01-CLOSURE.md) describe the expected receipt and differences
between structural, build and game evidence. The E01 metadata, IDs and limits are *not* TECH-01 v1.
Prefer JDK [ZIP](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/zip/ZipInputStream.html)
for bounded streaming and [class-file API](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/classfile/ClassFile.html)
for instruction and declaration checks over external executables, archive extractors or loading code.
A small ZIP32 index check supplements the streaming API, which alone does not reconcile a central directory.
Shared pinned Jackson validates the JSON; no new runtime/tool dependency, paid service, binary or license change.
Reassess the strict file set when the template or approved target changes; never broaden it just to pass a test.

After the project's verified bootstrap, on supported Linux/JDK 25:
```sh
./gradlew --no-daemon --offline -Psection=C :build-adapter:test --tests 'org.bedrock2java.e01.inspection.*'
```
Positive controls use Vectors.plan for Ruby, Azure and Lima plus independent Jackson resource fixtures and
inert JDK-generated class bytes. Negative controls cover metadata, targets, models, labels, class/body,
PNG, duplicated/absent/unexpected entries, name and size bounds, directory and file aliases, and preservation
of unrelated files. No test executes the constructed bytecode or supplies a substitute for Loom.
