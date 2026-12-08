# EECS3311 Course Project - Stage 3 Testing and Validation Report

## 1. Project and local setup

- Evaluated project: Personal Finance Assistant
- Repository: Vinh-Trinh1/EECS3311CourseProject
- Git HEAD at start: `6b9a646`
- Java target: Java 8
- Build: `mvn clean test`
- Package: `mvn -DskipTests clean package`
- Evaluation entry: `java -jar target/Agent.jar --eval-session`
- Agent profile: [requirement.md](requirement.md)
- Local preflight evidence: [local-preflight.txt](local-preflight.txt)

The evaluation process creates an isolated SQLite file under the system temporary
directory, seeds a synthetic account, retains one `AIController` and
`AgentMemory` instance for the whole JSON session, reads UTF-8 JSON Lines from
stdin, and writes matching JSON Lines to stdout. Diagnostics stay on stderr.
No credentials are stored in source or the JAR.

## 2. Codex collaboration

Representative collaboration:

1. Repository/entry-point review prompt: "Identify the real agent entry point,
   session state, model configuration, and build command." I reviewed the
   existing `Main`, `CliMain`, `AIController`, `AgentMemory`, database service,
   and AI factory, and accepted an integration that routed
   `--eval-session` to a dedicated evaluation entry rather than changing normal
   GUI/CLI behavior.
2. Integration prompt: "Adapt the evaluation example while preserving state and
   matching response IDs." I reviewed the generated `EvalMain` and
   `EvalSession`, accepted separate classes for testability, and verified with
   JUnit that conversation inputs share state and empty input is rejected.
3. Verification prompt: "Build and run Docker preflight." I reviewed the
   compilation and test failures, fixed a Java 8 `PrintWriter` constructor issue,
   an evaluation test database path issue, and an offline-balance parsing issue,
   then reran the suite.

Every code change was reviewed as a source diff and validated through the
smallest relevant test or package command.

## 3. Deterministic tests

Command: `mvn clean test`

Final result: **47 tests run, 0 failures, 0 errors, 0 skipped**.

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

Local Docker preflight:

- Status: PASS
- Inputs: 3
- Java session: 1
- Tool/model/span capture: 0 / 0 / 0
- Trace export: not confirmed
- Official hosted Judge status: not available

The environment did not contain `KUMA_API_KEY` or `OPENAI_API_KEY`, so ten
hosted Cases could not be generated or judged without fabricating evidence.
The report therefore does not claim ten completed KUMA runs. The local evidence
is shared in [local-preflight.txt](local-preflight.txt). This is an explicit
submission omission requiring credentials and rerunning the official commands.

## 5. Improvements and retest results

Before the offline fallback improvement, a three-turn direct run returned a
generic context dump for balance, category, and follow-up questions. After the
change, the direct run returned:

- a concise `$4250.50` balance
- a concise category list
- the previous user question
- `telemetry_export_ok:false` for every response

Before the fixes, the full suite failed during evaluation-test setup and one
offline integration assertion. After the fixes, the full suite passed 47/47.

Remaining limitations:

- No OpenTelemetry export implementation is enabled in this agent
- No KUMA hosted Cases or Judge reports exist in this run
- The offline service is a documented deterministic fallback, not a
  substitute for a real model
- No real OpenAI model key was available for the local or hosted verification

## 6. Learned results

Codex was useful for locating entry points and systematically fixing integration
issues, but source review and actual execution were necessary: JSON protocol
matching, Java 8 compatibility, test isolation, and the offline answer behavior
could not be verified by inspection alone. The final local evidence separates
execution success from missing trace capture and avoids overstating Judge or
model quality.
