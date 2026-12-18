# B2: typed source, item IR and payload plan

**Decision:** ADAPT the legacy reader/planner's *separation*; IMPLEMENT the experiment's narrow v1 types as JDK
records. No legacy or third-party code was copied; the domain has no external libraries. This is not the E01
domain model. The converter boundary is the frozen v1 contract, not the legacy toolkit or another section.

## Prior art and choices (P01)

The [pinned legacy reader](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/reader.py)
has a frozen Pack value, parses dependency versions/UUIDs and distinguishes invalid input. In the
[pinned planner](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/planner.py),
_dependencies resolves UUID **and version**; _Resources.texture resolves atlas keys to resource paths instead
of deriving filenames from item identifiers. Entry/Plan include origin and compatibility information across many
families. Its [MIT license](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/LICENSE)
allows reuse with notice, but copying the Python model would introduce a second runtime, fields outside the
one-item experiment and legacy defaults. B1 separately evaluates JSON tooling. Here we retain the concepts,
not the code, parser behavior, permissive defaults, atlas fallback or general graph traversal.

## Stages and ownership

1. The IO adapter strictly decodes JSON into Source: typed pack keys (UUID + three-component version), dependency
   list, relative item document, one identifier, plain display name, stack integer, icon key and atlas map.
   Source snapshots collections. The adapter checks file/JSON types, manifest/module roles and file-size limits.
2. interpret binds the RP dependency exactly by UUID and version, selects the icon by key, validates the identifier,
   display name, range and lexical texture path, and returns the typed Ir. There are no fixture names or filesystem
   reads. Origins for each property remain local to the converter.
3. The IO adapter resolves ir.sourcePng() **inside the allowed input** and validates bounded PNG bytes. Lexical path
   validation alone does not protect against filesystem symlinks. plan takes only the IR and optional *checked*
   bytes. Absent bytes produce the missing-texture error. Success yields a discrete six-field PayloadItem and
   independently owned bytes. SHA-256 is computed over the bytes that are selected for emission.
4. B4 owns JSON serialization and atomic creation of the two files. Additional origins never leak into that JSON.
   No case names, expected directory, classpaths, JAR generation or filesystem handles belong in these pure types.
   Only B6/harness verification may inspect expected outputs; tests here use independent, in-memory values.

| Payload concept | Origin in input (paths relative to INPUT; pointers relative to document) |
|---|---|
| id | BP item: /minecraft:item/description/identifier |
| name | BP item: /minecraft:item/components/minecraft:display_name/value |
| maxStackSize | BP item: /minecraft:item/components/minecraft:max_stack_size |
| icon bytes | Item icon key → RP/textures/item_texture.json#/texture_data/{escaped key}/textures → checked RP PNG |
| sha256 | SHA-256 of those unmodified bytes |
| schema and output icon filename | Constants of the frozen wire contract, never inferred from input |
| pack relation | BP/manifest.json#/dependencies/{index} matched to RP/manifest.json#/header |

Errors expose stable code, item identifier, portable source path and pointer. MANIFEST-001: RP dependency absent,
ambiguous or version-mismatched; ITEM-001/002/003: identifier/name/range respectively; ATLAS-001: absent key or
unresolved atlas entry; PATH-001: unsafe texture path; INPUT-001: unsafe item source location. TEXTURE-001 alone
in this domain denotes a resolved reference to a missing file and carries its actual RP path. Other decoding,
filesystem, invalid-PNG and output errors are handled by B4 and must not masquerade as the missing-file case.
No runtime game equivalence is inferred; unsupported input families and schemas are out of scope.

## D108: evidence

UTC 2026-12-18. The cloud B2 task started at 21:48:50. The assigned ref matched frozen
341a36ad1bb246c83429bcca4e02ef14f1eb56ef; all 27 entries in the shared SHA256SUMS verified.
The independent synthetic test fixture uses a new namespace, Unicode/quoted label, max stack 37, a pointer key
containing tilde and slash, and original 1×1 PNG bytes; it does not open any files. Its fixed hash was computed
independently via Python hashlib on the original synthetic bytes.

| Criterion | State | Observation |
|---|---|---|
| Frozen base | PASS | git rev-parse HEAD equals the supplied SHA before work. |
| All 27 shared files | PASS | sha256sum -c SHA256SUMS returned OK for every line. |
| Default system Java compiler with explicit release 21 | FAIL | The system compiler module reported release 21 not supported; not used for evidence of target compatibility. |
| Initial strict javac 25 compile | FAIL | A nonserializable field on a checked exception triggered -Xlint:serial; fixed by storing its two strings. |
| Corrected strict javac 25 compile | PASS | Temurin 25.0.5.1 compiler, --release 25 -Xlint:all -Werror, exit 0. |
| Runtime domain criteria | See rows below | ItemPipelineTest printed each result and exited 0. |
| Filesystem/Bedrock runtime isolation in B2 | UNTESTED | No IO here; see B4/B6 for converter-level checks. |

From experiments/tech-01/b with the section JDK selected, run:

    classes="$(mktemp -d)"
    "$JAVA_HOME/bin/javac" --release 25 -Xlint:all -Werror -d "$classes" \
      src/main/java/org/bedrock2java/tech01/b/domain/ItemPipeline.java \
      src/test/java/org/bedrock2java/tech01/b/domain/ItemPipelineTest.java
    "$JAVA_HOME/bin/java" -cp "$classes" org.bedrock2java.tech01.b.domain.ItemPipelineTest

| In-memory criterion | D108 |
|---|---|
| immutable decoded source snapshot | PASS |
| typed IR values pass through | PASS |
| key resolves to dynamic relative PNG | PASS |
| provenance points to selected dependency | PASS |
| provenance escapes JSON Pointer key | PASS |
| name and bytes have separate origins | PASS |
| planned bytes are independently owned | PASS |
| plan has interchange values | PASS |
| hash is independently known | PASS |
| independent property edit changes IR | PASS |
| explicit PNG suffix not doubled | PASS |
| missing texture maps to its actual relative source | PASS |
| missing RP dependency | PASS |
| same UUID not enough: require version | PASS |
| ambiguous duplicate RP reference | PASS |
| missing atlas key | PASS |
| unsafe atlas path: textures/../x | PASS |
| unsafe atlas path: /textures/p | PASS |
| unsafe atlas path: textures/./p | PASS |
| unsafe atlas path: textures//p | PASS |
| unsafe atlas path: textures\p | PASS |
| stack outside range: 0 | PASS |
| stack outside range: 65 | PASS |
| valid stack boundary: 1 | PASS |
| valid stack boundary: 64 | PASS |
| invalid identifier | PASS |
| control character in display name | PASS |
