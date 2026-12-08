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

Build the evaluation JAR and run the one-line JSON session locally:

```powershell
mvn clean test
mvn -DskipTests clean package
Get-Content -Encoding utf8 task-inputs.jsonl | java -jar target/Agent.jar --eval-session
```

Each input line must contain `{"id":"<id>","input":"<question>","otlp":{...}}`.
The process writes one matching JSON response per input and keeps the
`AIController` conversation and evaluation SQLite state for the life of the
process. The evaluation database is isolated under the system temporary
directory unless `FINANCE_DB_PATH` is set. Set `OPENAI_API_KEY` to use the real
OpenAI service; otherwise the process deliberately uses the repository's
offline financial-assistant implementation.

The agent profile is [docs/Stage3/requirement.md](docs/Stage3/requirement.md).
The Stage 3 report will be written to
`docs/Stage3/stage3-report.pdf`.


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
