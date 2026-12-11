# Stage 3 validation assets

- Agent profile: [../../requirement.md](../../requirement.md) (kept at the repo root for the Docker build).
- Report: [stage3-report.md](stage3-report.md) / `stage3-report.pdf`.
- Case analyses: copy [case-analysis-template.md](case-analysis-template.md) once per Case (01-10).
- Official evidence goes in `kuma-results/` (create it) after the hosted runs.

## Evidence checklist before pushing

For each of the ten runs keep the pair `run_<id>-case.json` and `run_<id>.json`, plus the
step submissions from `results/.kuma/runs/<run>/`. Before committing:

1. Search the copied files for secrets: `grep -rniE "sk-|bearer|api[_-]?key|authorization|token" docs/Stage3/kuma-results`.
2. Remove or redact anything that matches. Never copy `results/` wholesale (it is git-ignored on purpose).
3. List any omitted or redacted file in section 4 of the report.
4. Keep the original Judge outcomes (`pass`, `issue`, `insufficient_evidence`) unchanged.

`local-preflight.txt` records an earlier direct JAR run only. Replace it with the output of
the real Docker `preflight.py` run and the commands you used.
