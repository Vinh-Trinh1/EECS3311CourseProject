# Stage 3 validation assets

- Agent profile: [../../requirement.md](../../requirement.md) (kept at the repo root for the Docker build).
- Report: [stage3-report.md](stage3-report.md) / `stage3-report.pdf`.
- The ten official Case analyses, input counts, outcomes, and difficulty-field notes are in Section 4 of the report.
- The separate pre-change and post-prompt-fix trials and their submissions are
  preserved under `kuma-results/trial/`; neither counts toward the required ten
  official Cases.
- The ten official Case/report pairs and 30 step submissions are preserved in
  `kuma-results/official/`.
- The first ten-Case batch was interrupted by a KUMA service error after four
  reports. No run IDs or redacted reports from that pre-change batch could be
  recovered, so it is excluded and not represented in the official totals.

## Evidence checklist before pushing

For each of the ten runs keep the pair `run_<id>-case.json` and `run_<id>.json`, plus the
step submissions from `results/.kuma/runs/<run>/`. The copied evidence includes
only those files, not the ignored `results/` directory. Before committing:

1. Search the copied files for secrets: `grep -rniE "sk-|bearer|api[_-]?key|authorization|token" docs/Stage3/kuma-results`.
2. Remove or redact anything that matches. Never copy `results/` wholesale (it is git-ignored on purpose).
3. Record scan results and any omitted or redacted file in section 4 of the report.
4. Keep the original Judge outcomes (`pass`, `issue`, `insufficient_evidence`) unchanged.

`local-preflight.txt` contains the mock-model and real-model Docker
`preflight.py` commands and their output. The real preflight requires
`OPENAI_API_KEY` and `EVAL_REQUIRE_OPENAI=1`.
