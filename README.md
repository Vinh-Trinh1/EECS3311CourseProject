# EECS 3311 Personal Finance Assistant

## Project layout

- `src/main/java/` contains the application, grouped by feature package.
- `src/test/java/` contains the JUnit tests, using the same package structure.
- `docs/Stage1/` contains the course specification, diagrams, and design material.
- `pom.xml` defines the Java version and project dependencies.

The SQLite implementation lives in `DatabaseService.DatabaseService`; feature
controllers use it rather than owning persistence code.

## Build and launch

Install a JDK (Java 8 or newer) and Maven, then open a terminal in the project
root. Compile and run the test suite with:

```powershell
mvn clean test
```

Launch the Swing application (this is the default when no command is supplied):

```powershell
mvn exec:java
```

The application creates or opens `finance.db` in the project root. To launch the
GUI explicitly, use `mvn exec:java "-Dexec.args=gui"`.

### CLI

Build a self-contained executable JAR from the project root:

```powershell
mvn -DskipTests clean package
```

This creates `target/Agent.jar`, which includes the runtime dependencies and
starts the same application entry point as the GUI. Run it from the project
root so it uses the project's `finance.db`. This packaging command skips tests;
run `mvn clean test` separately when validating the project.

```powershell
java -jar target/Agent.jar --help
```

The supported commands and options are:

```powershell
java -jar target/Agent.jar gui
java -jar target/Agent.jar account create --email name@example.com --phone +15551234567 --password Secret123 --contact email
java -jar target/Agent.jar account login --identifier name@example.com --password Secret123
java -jar target/Agent.jar account verify --identifier name@example.com --code 123456
java -jar target/Agent.jar account status --identifier name@example.com --password Secret123
java -jar target/Agent.jar assistant chat --email name@example.com
java -jar target/Agent.jar assistant ask --email name@example.com --input task.txt
```

`account create` requires `--email`, `--phone`, and `--password`; `--contact`
is optional and defaults to `email`. `account login` and `account status`
require `--identifier` (an email or phone) and `--password`. `account verify`
requires `--identifier` and `--code`; `account status` only reports whether
credentials are valid and does not print account details. The login
verification code is printed to the application console for local development.

`assistant chat` starts an interactive session; enter `exit` or `quit` to end
it. `assistant ask` reads one UTF-8 question from `--input` and prints one
answer. Both assistant commands require an existing account's `--email`, load
that account's available financial context, and use the configured AI service.
For example, save a question such as `Summarize my current recorded spending.`
in `task.txt`, then run:

```powershell
Set-Content -Path task.txt -Value "Summarize my current recorded spending." -Encoding utf8
java -jar target/Agent.jar assistant ask --email name@example.com --input task.txt
```

Set `OPENAI_API_KEY` or configure `config.properties` before asking questions.
Passwords supplied as command-line options may be saved in shell history or
visible to other local processes; prefer the GUI when that is a concern.

The [Stage 2 feature documentation](docs/Stage2/feature-documentation.md)
summarizes each feature's original requirement and implementation, records
known differences, references screenshots in the Stage 2 report, and identifies
screenshots that should be replaced or supplemented.

## Stage 3 KUMA evaluation

The agent profile is [requirement.md](requirement.md) (repository root, because the
Docker build copies it). Do not commit API keys; pass them from your terminal only.

### 1. Build and test

```bash
mvn clean test                       # unit + integration tests
mvn -DskipTests clean package        # builds target/Agent.jar
cp target/Agent.jar my-agent.jar     # PowerShell: Copy-Item target/Agent.jar my-agent.jar
mkdir -p results                     # PowerShell: New-Item -ItemType Directory results -Force
docker build -t java-agent-eval:course .
```

`java -jar my-agent.jar --eval-session` reads one JSON line per Input
(`{"id","input","otlp":{...}}`) and writes one line
(`{"id","output","telemetry_export_ok"}`). One `AIController` (with its memory) and one
seeded evaluation database live for the whole session, so follow-up questions work.
Model calls and the `financial_data` tool execution are exported as OpenTelemetry
spans to the per-Input `otlp` endpoint; `telemetry_export_ok` is `true` only when the
export was confirmed.

### 2. Local preflight (no KUMA key, no hosted Judge)

Set your own questions; include a follow-up to exercise conversation state. To
verify OTLP export without a real model key, set `PREFLIGHT_MOCK_MODEL=1`; the
loopback fixture uses the Responses API and its canned reply is not model-quality
or KUMA Judge evidence. For an actual model call, provide `OPENAI_API_KEY` instead.

```bash
export PREFLIGHT_INPUTS='["What is my account balance?","How much did I spend on groceries?","What did I just ask?"]'
docker run --rm -e PREFLIGHT_INPUTS -e PREFLIGHT_MOCK_MODEL=1 \
  --mount "type=bind,source=$PWD/results,target=/results" \
  java-agent-eval:course python preflight.py
```

For a real OpenAI smoke test, replace `PREFLIGHT_MOCK_MODEL=1` with
`-e OPENAI_API_KEY -e EVAL_REQUIRE_OPENAI` after exporting `OPENAI_API_KEY`.
Expected last line: `Preflight: execution PASS; 3 Inputs in one Java session`.
Trace output should show model and tool spans. Neither preflight mode is a hosted
KUMA Case or Judge result.

### 3. Official evaluation (uses KUMA credits)

Confirm the Strategy Group coordinate in `requirement.md` exists first
(`kuma strategies list --output catalog.json`, see KUMA-Guide.pdf section 4). Then run
one Case per invocation, ten times (or use `scripts/run-official-cases.sh` /
`scripts/run-official-cases.ps1`):

```bash
read -rsp 'KUMA API key: ' KUMA_API_KEY; echo; export KUMA_API_KEY
export KUMA_MAX_STEPS=3
docker run --rm -e KUMA_API_KEY -e OPENAI_API_KEY -e EVAL_REQUIRE_OPENAI -e KUMA_MAX_STEPS \
  --mount "type=bind,source=$PWD/results,target=/results" java-agent-eval:course
unset KUMA_API_KEY
```

Each successful run prints `Run state: report_ready` and writes
`results/run_<id>-case.json`, `results/run_<id>.json` and `results/.kuma/`. The ten
Cases are counted by distinct run ID. Copy them into `docs/Stage3/kuma-results/`
after redaction (see [docs/Stage3/README.md](docs/Stage3/README.md)). `results/` itself
is git-ignored.

## OpenAI API configuration

The AI features use OpenAI's Responses API. In the repository root, copy
`config.properties.example` to `config.properties`, then set `openai.api.key`
to your API key. The local
`config.properties` is excluded by `.gitignore`; never commit or upload it.
The default model is `gpt-4.1-mini`. To choose another model available to your
API project, change `openai.model`. Environment variables `OPENAI_API_KEY` and
`OPENAI_MODEL`, when set, override the corresponding local configuration values.

In PowerShell, create the local configuration file with:

```powershell
Copy-Item config.properties.example config.properties
```

Alternatively, configure the values in a temporary PowerShell session:

```powershell
$env:OPENAI_API_KEY = "your-api-key"
$env:OPENAI_MODEL = "gpt-4.1-mini"
```

API calls require API billing/credits and send the relevant prompt (which can
include financial details) to OpenAI. Keep the key private.

## Local development verification codes

The application does not use Knock or an external email/SMS service. After a
successful password check, it prints the one-time verification code to the
application console. Codes expire after five minutes, are single-use, and three
failed attempts cause a 15-minute lockout.

Console delivery is for local development only: anyone with access to the
console can read the code. Do not use this delivery method in production. The
account still requires an email address, but the code is not sent by email.
