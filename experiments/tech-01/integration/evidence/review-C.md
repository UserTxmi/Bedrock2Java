# D124 partial independent review · composition and conversion

The reviewer did not author the assembly, conversion launcher, A/B/C components, or their regression suites. The reviewer authored the I4 measurement runner and does **not** independently certify that file or its own I4 measurements.

| Criterion | D108 | Independent observation |
|---|---|---|
| I2 raw tree, modes and checkout | PASS | Recomputed the Git tree directly from the three ordered subtree entries (binary object header + entries), separately from the assembly's temporary index. Result: `aae5e5196819d1ad07f48adfdd61e82e2b96fb73`. For every pinned path, compared the actual composition bytes with `git cat-file blob` at its source revision and verified executable bits; BAT checkout CRLF matched canonical LF with only the prescribed conversion. A 33 files / 1 executable; B 42 / 0; C 45 / 3, 120 total. |
| Input and build-code separation in launcher | PASS (inspection) | `assemble.py` and `cases.py` at `32c8777cda0ec0eb2261b47ff7dea04619de51f6`: frozen refs, allowed modes, scoped extraction, canonical hash checks, absolute private roots; only input is copied, with the single controlled temporary mutation. File oracles are read in the verifier after B, not passed as input to B/C. |
| Fail-closed conversion dispatch | PASS (inspection) | Each conversion calls the pinned preflight and child harness. Positive reads of input/JAR, negative access to oracle paths and socket denial are required. Read-only JDK, input and JAR; separate output mount. A nonzero converter may enter only the specific Missing verification, cannot invoke the emitter, and cannot generate a build admission. C failure cannot produce an admission. |
| Prior output preservation | Design reviewed | Missing compares files, modes, sizes and hashes of both output trees; an earlier valid payload/project is tested without rebasing success on its presence. Report absence of a real previous production mod if that was not available. A static call-tree review is not an execution receipt. |

The reviewed launcher is strict: unexpected failures cannot become PASS. Findings before release: bind each I4 admission to the full I3 project and payload digests; include the trusted generator's `report.html` and `conversion.log` in the exact pre-build file set. Both were addressed in the candidate I4 runner and require independent review by its non-author.

## Main run readback: I3

The reviewer independently reopened the original bytes from the five explicitly admitted absolute paths and parsed the seven-case event evidence, without searching for old outputs. These checks are additive to the second worker's clean reproduction:

- **PASS** for Ruby both roots, Azure both roots and mutated Ruby: each six-file source/resource manifest matched the actual files byte for byte. The copied Bedrock texture, real converter's output PNG, generated resource and frozen verifier oracle had equal bytes/digests. The input file inventory matched the pristine case for the four normal runs.
- **PASS** for the mutation input boundary: independent comparison of the entire Ruby copy identified one changed path, `BP/items/probe.json`, with only the intended byte change from 16 to 5. The reviewed measured item/receipt now carries 5 while the texture and item ID remain unchanged.
- **PASS** for each Missing trace: common audited dispatch entered only the converter, exited 2, and its parsed failure object matched the frozen oracle exactly; stderr identified `TEXTURE-001`. Before-and-after output inventories matched. No emission, build admission or downstream invocation. The second attempt deliberately encountered a previous real payload and project. There was no real previous production mod JAR available at Missing time, so preservation of such a JAR is **UNTESTED**, not a fabricated pass.
