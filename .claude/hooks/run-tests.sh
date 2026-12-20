#!/usr/bin/env bash
# Hook Stop: si hay cambios en archivos .java sin commitear, ejecuta los tests de Maven.
# Si fallan, sale con código 2: Claude recibe el error y sigue trabajando para arreglarlo.

input=$(cat)

# Evita bucles: si Claude ya está continuando por este mismo hook, no se vuelve a bloquear.
if printf '%s' "$input" | grep -q '"stop_hook_active"[[:space:]]*:[[:space:]]*true'; then
    exit 0
fi

cd "${CLAUDE_PROJECT_DIR:-.}" || exit 0

# Sin cambios en .java (modificados o nuevos) → nada que comprobar.
if [ -z "$(git status --porcelain -- '*.java')" ]; then
    exit 0
fi

# Si este mismo estado del código ya pasó los tests, no se repiten.
stamp="target/.claude-tests-ok"
sig=$( { git diff HEAD -- '*.java'; git ls-files -o --exclude-standard -z -- '*.java' | xargs -0 -r cat; } | sha1sum | cut -d' ' -f1 )
if [ -f "$stamp" ] && [ "$(cat "$stamp")" = "$sig" ]; then
    exit 0
fi

if out=$(./mvnw -q test 2>&1); then
    mkdir -p target
    printf '%s' "$sig" > "$stamp"
    exit 0
fi

{
    echo "Los tests de Maven fallan con los cambios actuales. Arréglalos antes de terminar:"
    printf '%s\n' "$out" | grep -E '\[ERROR\]|Tests run:|expected|Exception' | grep -v 'Help 1\|surefire-reports\|dump files\|re-run Maven\|full stack trace\|possible solutions\|cwiki' | head -40
} >&2
exit 2
