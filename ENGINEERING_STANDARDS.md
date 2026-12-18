# Engineering standards

| ID | Rule |
|---|---|
| P01 | Search existing solutions and the reference toolkit before custom work. |
| P02 | Write clear names and readable code. |
| P03 | Apply SOLID to keep responsibilities and dependencies explicit. |
| P04 | Avoid duplicate domain rules. |
| P05 | Choose the simplest sufficient design. |
| P06 | Build only capabilities with a current use. |
| P07 | Separate technical concerns and domain families. |
| P08 | Depend on contracts at infrastructure boundaries. |
| P09 | Prefer composition where it simplifies behavior. |
| P10 | Detect invalid states early and preserve recoverable work. |
| P11 | Favor immutable value types. |
| P12 | Ensure deterministic transformations. |
| P13 | Declare dependencies, defaults and fallbacks explicitly. |
| P14 | Design for independent tests. |
| P15 | Trace conversions to original source properties. |

Use PascalCase for Java types, camelCase for methods and variables, UPPER_SNAKE_CASE for constants, lowercase packages and kebab-case modules. Name tests with the Test suffix. Explain intent and exceptions. Review methods above 50 lines, classes above 500, more than six parameters, complexity above 15, nesting above four and lines over 120 characters. Aim for 30/300/4/10/3/120 respectively. Justify exceptions instead of splitting mechanically.

## Review effort

R0 documentation and R1 low-risk local code require self-checks and appropriate automation. R2 readers and generators allow selective grouped review. R3 shared contracts, graph planning, archives and concurrency require an independent reviewer. R4 isolation, code execution and destructive operations require reinforced independent review of misuse cases. Validate every section. Audit the full section for architectural, security, contract, recurring failure or complex integration risks.

## Completion

- Task — satisfy scope and contracts, run tests, document limitations, show evidence and integrate.
- Section — assemble all tasks, verify contracts and integration, resolve blockers and submit report and PR.
- Stage — integrate three sections, rerun applicable regressions, deliver a reproducible candidate with Spanish instructions and obtain director acceptance.

## Output

Stable diagnostic codes such as TEXTURE-001 carry severity (TRACE, DEBUG, INFO, WARNING, ERROR, FATAL), item, property, source, cause, impact, action and remedy. Distinguish EXACT, EQUIVALENT, APPROXIMATE, PARTIAL, UNSUPPORTED and INVALID from ANALYZED, GENERATED, COMPILED, RUNTIME_TESTED and MANUALLY_VERIFIED evidence. Report only observed evidence. Include editable organized Java, resources, Gradle wrapper, versions, README, report.json, report.html and conversion.log. Prevent silent fallbacks, test-specific hacks and weakened assertions.
