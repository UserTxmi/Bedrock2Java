# B-R1.1 · Enforce the interchange profile before publication

**Scope:** Section B Linux experiment, D121. No sibling code, joint integration, candidate version changes or production/Windows support. Source work was isolated on one local branch from the known PR #6 head. The previously accepted research evidence is unchanged.

## What changed

- The typed source → IR step accepts only complete ASCII identifiers of up to 160 characters. The namespace and every path component have length 1–100, and cannot be empty, end with a period, or have a reserved device stem (including a following extension). Reserved stems are exactly `con`, `prn`, `aux`, `nul`, `com1`–`com9` and `lpt1`–`lpt9`. All characters remain subject to the frozen lowercase character set. Display names use Java `isBlank`, count ≤256 Unicode code points and reject ISO controls, isolated surrogates and the Unicode FORMAT category. No normalization, truncation or replacement is performed.
- Each PNG axis is 1–256. At most 1 MiB of input and 256 chunks are permitted; CRCs, one bounded compressed pixel stream, legal scanline lengths/filters and final JDK pixel decode remain required. Accepted PNG bytes are emitted unchanged. ImageIO may ignore ancillary metadata; a successful decode alone does not establish metadata validity. Following the [PNG Recommendation, §§5.6 and 11.2–11.3](https://www.w3.org/TR/2025/REC-png-3-20250624/), B now checks type, uniqueness, position, length and supported values before IDAT. It still refuses unrecognized ancillary chunks, animation and compressed text/profiles. In this narrow experiment, indexed PNGs need a full palette for their bit depth, cHRM is limited to standard sRGB chromaticities, pHYs to positive signed-range densities with unit 0/1, and joint gAMA/sRGB must have standard gamma. Thus **some otherwise valid PNGs are refused**, not silently rewritten. This is not a general-purpose PNG validator or an assertion that all static PNGs are supported.
- The writer measures the actual serialized UTF-8 `item.json` once, before creating the stage. It refuses >8192 bytes and writes the exact measured bytes. The frozen six-field, original-PNG publication is unchanged. Normal valid source names and IDs are tighter than that byte cap; a separate adapter-level test deliberately constructs internal synthetic Plans to exercise both sides of the boundary. It is not presented as a valid Bedrock input.
- Private Linux parents, immutable copied inputs, held directory handles and the single directory rename remain in use. If another converter wins the rename, the losing writer now returns `OUTPUT-001`/3 **only after a positive, handle-relative occupancy recheck**. Other move failures remain errors. On standard Windows, the directory-stream capability test is **expected** to yield `HOST-001` on a provider without `SecureDirectoryStream`. That is an inference from the check, **not execution on Windows**. No port, permission changes, or crash-durability guarantee were added.

## Reproduce

From a clean checkout, use the section's pinned Temurin 25.0.5.1+2 / Gradle 9.8.2 profile, provisioned B-only cache and no network for replay. From `experiments/tech-01/b/`:

```sh
python3 -B build.py --cache "$B_CACHE" --offline
python3 -B tests/r1_profile.py --jar build/libs/converter.jar \
  --jdk "$B_CACHE/jdk-25.0.5.1+2" --cases ../../../docs/research/TECH-01/shared/cases
```

The 41 CLI criteria and one separately labeled publication-adapter criterion are independent of sibling sections. For each invalid profile case the CLI must emit exactly the designated error code, exit 3, leave stdout empty and leave both an absent destination and an earlier **real Ruby payload** unchanged without staging residue. The Missing case checks exit 2, its complete typed JSON object and historical one-line UTF-8 stdout bytes, a separate stderr diagnostic, and no change to previous output. Positive cases compare the values, exact fields/types, UTF-8 byte count, lowercase SHA-256 and unchanged input PNG independently. The adapter is compiled and run under the child isolation policy with only synthetic input, the JAR and runtime. Use suitable Linux isolation; never substitute an unrestricted invocation.

## Observations (UTC, 2026-12-18)

Before product edits, a fresh gradle build of the known section head reproduced the historical JAR; its initial 30-case contract subset had **18 PASS, 12 FAIL** (the old converter accepted out-of-profile values). The immutable baseline JAR was retained privately and tested again with the final expanded harness so the comparison uses the same checks on both builds. [Individual D108 checks, timestamp, JAR, source commit and tree](../evidence/r1-profile.json):

| Trial | Tested source commit | JAR SHA-256 | Outcomes |
|---|---|---|---|
| Original, expanded matrix | `9606e736feda9b982b6061234df90fc6bae0743e` | `a04992d1040a2590f0c7bead2fe0e7509b63ad3b5b8ae21e7671a36d23540266` | 25 PASS; 17 FAIL |
| Corrected R1.1 branch, identical matrix | `0dda489db845481601ac4108c08ad4ca19a3d3ee` | `4ceef7db8b1444143247dd23e6bf96449fbc559a598a2fa6814285a953a9e0fb` | 42 PASS |
| Exactly 1 MiB of invalid-signature bytes, versus 1 MiB + 1 | same corrected build | same | PASS: former reached PNG validation (`TEXTURE-002`); latter was refused by the input byte budget (`LIMIT-001`). A *valid* PNG exactly 1 MiB was **UNTESTED**. |
| Genuine valid 256-chunk static image, versus 257 chunks | same corrected build | same | PASS: exact bytes preserved for 256, `TEXTURE-002` for 257. |
| 8192 vs 8193 actual serialized bytes (adapter only) | same corrected build | same | PASS: inclusive boundary, exact UTF-8 content, earlier paired payload preserved. |
| Windows, hostile host mutations, crash/reboot, game runtime, general PNG conformance | none | none | UNTESTED/out of scope. |

The 27 frozen SHA256SUMS entries were reverified after execution. These are worker-branch checks; the sole section integrator is responsible for the assembled and remotely published tree and independent review.
