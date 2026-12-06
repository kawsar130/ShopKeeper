#!/usr/bin/env bash
# PostToolUse hook (Edit|Write): formats the Kotlin file Claude Code just edited, with the same
# rules as ./gradlew spotlessApply (.editorconfig). Uses the ktlint CLI when the matching version is
# installed (fast); otherwise Spotless on that one file through the Gradle daemon (about 2 s when warm).
# Never fails the edit: formatting problems surface later in spotlessCheck.
set -u

file=$(jq -r '.tool_input.file_path // .tool_response.filePath // empty')
case "$file" in
  *.kt | *.kts) ;;
  *) exit 0 ;;
esac

root="${CLAUDE_PROJECT_DIR:-$(pwd)}"
case "$file" in
  "$root"/*) ;;
  *) exit 0 ;; # outside this repository
esac
case "$file" in
  */build/* | */generated/* | */.gradle/* | */.kotlin/*) exit 0 ;;
esac
[ -f "$file" ] || exit 0

cd "$root" || exit 0
# The CLI only when it is the version the build uses (gradle/libs.versions.toml); another
# version may format differently from spotlessCheck.
wanted=$(sed -n 's/^ktlint = "\(.*\)"$/\1/p' gradle/libs.versions.toml)
if command -v ktlint >/dev/null 2>&1 && [ -n "$wanted" ] && [ "$(ktlint --version 2>/dev/null)" = "$wanted" ]; then
  ktlint --format --editorconfig="$root/.editorconfig" "$file" >/dev/null 2>&1
else
  ./gradlew --quiet --offline spotlessApply -PspotlessIdeHook="$file" >/dev/null 2>&1
fi
exit 0
