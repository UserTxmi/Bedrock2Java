# TECH-01 C2: independent emitter

A Java 25 CLI reads the frozen v1 JSON + PNG contract and **generates** an editable Fabric project. It does not read Bedrock packs, call section B, load Minecraft, invoke Gradle, run an input script, or claim runtime registration. Source and payload are never copied to a remote service. The new project can be moved; its build has no path back to the emitter.

## Reproduce

From this directory on Linux/macOS with a full JDK 25, Python 3.10+, and a fresh private output directory (`OUT`). Set `JAVA_HOME` and prepend its `bin` to `PATH`. On Windows call `python build.py` and use the verified JDK; execution on Windows remains untested here.

```sh
# OUT must be an existing private scratch directory outside the checkout.
CASES="$(git rev-parse --show-toplevel)/docs/research/TECH-01/shared/cases"
export EMITTER_DEP_CACHE="$OUT/deps"
sh build.sh ../control "$OUT/emitter.jar"
java -jar "$OUT/emitter.jar" "$CASES/ruby/expected/payload" "$OUT/ruby"
java -jar "$OUT/emitter.jar" "$CASES/azure/expected/payload" "$OUT/azure"
python3 tests/EmitterTest.py "$OUT/emitter.jar" "$CASES"
```

The output project's parent must exist; the output itself **must not exist**, even as an empty directory. Input and output cannot overlap and no symlink in either path is accepted. Use input and output parents controlled by the operator, not a directory another user/process can change during emission. No mutable pre-existing project is supported. Usage errors exit 64; input, destination, plan or write errors exit nonzero with distinct diagnostic prefixes. The missing case has no valid payload; its converter-level exit 2 and TEXTURE-001 belong to B, not this CLI.

## Sources, mappings and bounds

| Contract source | Generated result |
|---|---|
| schema | Require literal integer 1; no unknown/duplicate keys or trailing JSON. The version does not become runtime code. |
| id | JavaPoet supplies quoted namespace/path arguments for `Identifier.fromNamespaceAndPath`. The common initializer makes an item key in `Registries.ITEM`, assigns `Item.Properties.setId`, and calls `Registry.register`. Resource paths derive from validated segments and a client-item model references the item model and texture. |
| maxStackSize | Integer 1–64 emitted into `stacksTo`; no silent coercion from decimal or string. |
| name | Plain Unicode text, emitted by a JSON writer into `en_us.json`. Nested paths follow vanilla's slash-to-dot translation key convention. No name is interpolated into executable Java, Gradle, HTML or shell. |
| icon, sha256 | Literal `icon.png`, SHA-256 in lowercase, bounded regular PNG, exact bytes preserved for `assets/N/textures/item/P.png`. |

The schema is v1 **only**. Exactly two regular entries are allowed. We cap JSON at 8 KiB, PNG at 1 MiB / 256×256 / 1,024 chunks, name at 256 Unicode code points, and identifier at 160 ASCII characters (100 per segment). Paths reject empty, dot, parent and reserved Windows segments, colon outside the namespace separator and trailing dots. PNG signature, framing, chunk CRCs, terminal IEND, dimensions and actual decoding are checked. These are explicit experiment limits, not general Bedrock support. Trusted source/template and nine file checksums are embedded when building; the emitter takes no build input from a payload. First builds need network for the two pinned public libraries; preloading their verified JARs in `EMITTER_DEP_CACHE` makes emitter packaging independent of the network. The game build and its caches are separate.

## P01 / TECH-11 decisions

- **ADAPT** the fixed [Fabric example](https://github.com/FabricMC/fabric-example-mod/tree/2ae3675a718835ca03da63c7d5da92766e26ddbb) through C1's reviewed template. `template.sha256` approves the wrapper, both scripts, versions, build files and notices only. The wrapper is reproduced byte-for-byte and checks its distribution. Keep the entrypoint, ID and resources generated instead of shipping sample code.
- **ADAPT** the registry/resource approach, not the implementation, from the [previous generator](https://github.com/UserTxmi/Bedrock-Port-Toolkit/blob/1bff68b54b457e1f44313786a6a34a3035e6f7e7/bedrock_port/generator.py) (pinned revision). It illustrates named item keys/Loom and a template covering unrelated asset families. Do not import it, its broad Python conversion path or its older Fabric API. The [official Fabric item guide](https://docs.fabricmc.net/develop/items/first-item) confirms the item definition, model, texture, key registration and stack setting for 26.3. Compilation and runtime require independent evidence.
- **INTEGRATE** [Palantir JavaPoet](https://github.com/palantir/javapoet) 0.24.0 (Apache-2.0) to emit a type, interface, method, imports and escaped string literals rather than splicing source from input. Pinned SHA-256: `5c3e67c253150147ddd553f5ec36c5bd2febbf6d49141f7dd5871df97c73eb21`. This dependency is in the emitter JAR only: zero runtime dependency in either generated mod.
- **INTEGRATE** [Jackson Core](https://github.com/FasterXML/jackson-core) 2.23.1 (Apache-2.0; included component licenses retained); SHA-256 `1c12e69c46a89eef0d503b7e34bf9c9571e7e1d1b01e700b64bfea6f09c9b0c2`. Its streaming parser supports strict duplicate detection, exact token types and explicit read limits without databind or polymorphic deserialization. Schema v1 is implemented by a small explicit validator, not a claim of JSON Schema implementation.
- **DEFER** [Gson](https://github.com/google/gson) 2.13.2 (Apache-2.0; comparator only). `tests/ParserComparison.java` tests a strict streaming alternative with explicit schema/member/number handling. Both strategies classified the same seven samples; Jackson's built-in duplicate detector is preferable to maintaining per-object duplicate sets if fields expand. Revisit if the IR evolves into nested/optional structures, schema version negotiation is required, the target changes, or a pinned dependency needs a security update.

All three Maven Central downloads matched the published SHA-1 at acquisition and the locally recorded SHA-256. Packaging enforces the **SHA-256** pins; hashes establish byte identity, not an independent publisher signature. Unpacked library classes plus upstream notices are in the emitter JAR, not shipped in game projects. No proprietary game files are included. Pinned Gradle wrapper, game build, control build and the runtime protocol are documented separately.

To reproduce the parser comparison on Linux (with Java 25 and the two packaging dependencies in the same isolated cache):

```sh
curl -fLsS https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.13.2/gson-2.13.2.jar -o "$EMITTER_DEP_CACHE/gson-2.13.2.jar"
echo "dd0ce1b55a3ed2080cb70f9c655850cda86c206862310009dcb5e5c95265a5e0  $EMITTER_DEP_CACHE/gson-2.13.2.jar" | sha256sum -c -
java -cp "$EMITTER_DEP_CACHE/*" tests/ParserComparison.java
```

[Observed evidence and limitations](RESULTS.md). On changes to toolchain or template, review actual bytes and rebuild/reset the pins intentionally, never by accepting an unknown checksum in a failing run.
