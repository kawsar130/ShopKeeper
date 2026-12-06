@AGENTS.md

# Claude Code notes

AGENTS.md (imported above) holds every project rule. This file adds only what is specific to Claude Code.

- Before saying a change is done, run `./gradlew qualityGate` and report the result. It takes a few minutes, so run it in the background.
- Run `./gradlew spotlessApply` before committing Kotlin changes; `qualityGate` fails on unformatted code.
- For modernization work, follow `docs/modernization/README.md`: one task per PR, tick its boxes and update the progress table in the same PR.
- Never edit `app/schemas/*.json` or `app/src/main/generated/**` by hand; they are generated.
