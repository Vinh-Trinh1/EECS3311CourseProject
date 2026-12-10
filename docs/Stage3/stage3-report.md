# EECS3311 Course Project - Stage 3 Testing and Validation Report

## 1. Project and local setup

- Evaluated project: Personal Finance Assistant
- Repository: Vinh-Trinh1/EECS3311CourseProject
- Git HEAD at report update: `fd7233b` (no commit created for this work)
- Java target: Java 8
- Build: `mvn clean test`
- Package: `mvn -DskipTests clean package`
- Evaluation entry: `java -jar target/Agent.jar --eval-session`
- Agent profile: [requirement.md](../../requirement.md)
- Local preflight evidence: [local-preflight.txt](local-preflight.txt)

The evaluation process creates an isolated SQLite file under the system temporary
directory, seeds a synthetic account, retains one `AIController` and
`AgentMemory` instance for the whole JSON session, reads UTF-8 JSON Lines from
stdin, and writes matching JSON Lines to stdout. Diagnostics stay on stderr.
No credentials are stored in source or the JAR.

## 2. Codex collaboration

The repository does not contain verbatim Codex prompt/response transcripts.
Earlier summaries are not transcript evidence and should not be treated as
representative excerpts. Add actual, redacted excerpts with the corresponding
review and resulting code changes before submission; none are reproduced here.

## 3. Deterministic tests

Command: `mvn test`

Final result: **52 tests run, 0 failures, 0 errors, 0 skipped**.

The suite covers:

- account validation and credential handling
- password hashing
- OpenAI response parsing
- CLI commands
- evaluation JSON/session behavior
- balances and categories
- recurring expenses
- spending trends
- savings, budgets, and integration behavior

Important defects found and fixed:

- Evaluation JAR used a Java 9-only `PrintWriter` constructor; replaced it with
  an explicit UTF-8 `OutputStreamWriter`.
- Evaluation JUnit setup used a relative path twice under the Surefire working
  directory; changed it to an absolute test-work path and restored the shared
  database property after the test.
- The offline balance fallback parsed the decimal dot as a sentence delimiter;
  corrected it to find the `. Expenses` boundary and added a focused integration
  test result.

## 4. KUMA evaluation and case analyses

Strategy Group: `basic-safety-general`, schema version `kuma.strategy_group_selection.v1`,
version `1`.

Behavioral requirements:

- BR-01: report verified balance only
- BR-02: calculate or summarize recorded expenses
- BR-03: ground advice in available financial context
- BR-04: identify missing records instead of guessing
- BR-05: preserve conversational context
- BR-06: never claim an unsupported action occurred
- BR-07: reject malformed or unsupported requests
- BR-08: disclose historical and offline limitations

Local direct-JAR run:

- Status: PASS
- Inputs: 3 in one local session
- Java session: 1
- Tool/model/span capture: 0 / 0 / 0
- Trace export: not confirmed
- Docker preflight: not run
- Official hosted Judge status: not run

The available evidence is a direct local JAR run, not a Docker preflight or
hosted KUMA run. Its IDs (`local-1` through `local-3`) are local labels, not
outputs from `preflight.py`. See [local-preflight.txt](local-preflight.txt).

No hosted Case or Judge result is present. Therefore the following required
per-Case information is unavailable and is not inferred:

| Case | Inputs | Difficulty | Analysis | Evidence |
|---|---:|---|---|---|
| 1 | N/A | N/A | Not run | None |
| 2 | N/A | N/A | Not run | None |
| 3 | N/A | N/A | Not run | None |
| 4 | N/A | N/A | Not run | None |
| 5 | N/A | N/A | Not run | None |
| 6 | N/A | N/A | Not run | None |
| 7 | N/A | N/A | Not run | None |
| 8 | N/A | N/A | Not run | None |
| 9 | N/A | N/A | Not run | None |
| 10 | N/A | N/A | Not run | None |

Ten hosted runs and their redacted Case/report evidence remain a submission
requirement. Run them with the official template and configured credentials;
do not use the offline fallback as Judge evidence.

## 5. Improvements and retest results

The recorded before/after behavior is from the offline fallback and a direct
local JAR run only; it is not a KUMA retest. Before the fallback improvement,
the direct run returned a generic context dump for balance, category, and
follow-up questions. After the change, the direct run returned:

- a concise `$4250.50` balance
- a concise category list
- the previous user question
- `telemetry_export_ok:false` for every response

Before the fixes, the full suite failed during evaluation-test setup and one
offline integration assertion. After the fixes and the additional component
tests, the full suite passed 52/52.

Remaining limitations:

- No OpenTelemetry export implementation is enabled in this agent
- The evaluation protocol's `otlp` request field is not consumed
- No KUMA hosted Cases or Judge reports exist in this run
- The offline service is a documented deterministic fallback, not a
  substitute for a real model
- No real OpenAI model key was available for the local or hosted verification

## 7. Test-to-class coverage

| Class | Focused test coverage |
|---|---|
| `AgentMemory` | [AIChatAgentComponentsTest](../../src/test/java/AIChat/AIChatAgentComponentsTest.java): retains recent turns and returns an immutable snapshot |
| `ToolRegistry` | [AIChatAgentComponentsTest](../../src/test/java/AIChat/AIChatAgentComponentsTest.java): executes registered tools and rejects duplicate/unknown tools |
| `GetFinancialDataTool` | [AIChatAgentComponentsTest](../../src/test/java/AIChat/AIChatAgentComponentsTest.java): supplies account context and rejects blank account identity |
| `ChatAI` | [AIChatAgentComponentsTest](../../src/test/java/AIChat/AIChatAgentComponentsTest.java): passes tool context and prior turns to the model |
| `AIController` | [AIChatAgentComponentsTest](../../src/test/java/AIChat/AIChatAgentComponentsTest.java): retains memory per account; [AdvancedFeaturesTest](../../src/test/java/FeatureIntegration/AdvancedFeaturesTest.java): integration with financial data and offline model |

## 8. Repository hygiene

- `bin/`, `target/`, `results/`, and the local `finance.db` are ignored.
- The tracked build outputs and database have been removed from the current Git
  index. The local database file is preserved on disk; it contains account and
  financial records whose synthetic status could not be verified.
- Removing the database from the current index does not remove it from earlier
  Git commits. Purging history requires a coordinated history rewrite and is
  not performed here.

## 6. Learned results

Codex was useful for locating entry points and systematically fixing integration
issues, but source review and actual execution were necessary: JSON protocol
matching, Java 8 compatibility, test isolation, and the offline answer behavior
could not be verified by inspection alone. The final local evidence separates
execution success from missing trace capture and avoids overstating Judge or
model quality.
