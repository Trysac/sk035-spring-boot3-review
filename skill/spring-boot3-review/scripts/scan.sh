#!/bin/sh
# Usage: sh scan.sh <path>   Exit 0 clean, 1 findings, 2 usage or input error.
set -eu
case "${1:-}" in
  ""|-h|--help) echo "usage: sh scan.sh <path>"; [ "${1:-}" = "" ] && exit 2; exit 0 ;;
esac
target=$1
[ -e "$target" ] || { echo "error: path not found: $target" >&2; exit 2; }
here=$(dirname "$0")
tmp=$(mktemp)
trap 'rm -f "$tmp"' EXIT INT TERM
if [ -d "$target" ]; then
  root=${target%/}
  find "$root" -type f \( -name '*.java' -o -name '*.kt' -o -name 'application*.yml' -o -name 'application*.yaml' -o -name 'application*.properties' \) \
    | grep -v -e '/build/' -e '/target/' -e '/out/' -e '/\.git/' -e '/src/test/' | sort > "$tmp" || true
else
  root=$(dirname "$target")
  echo "$target" > "$tmp"
fi
[ -s "$tmp" ] || { echo "error: no Java, Kotlin or application config files under $target" >&2; exit 2; }
rc=0
# shellcheck disable=SC2046
awk -v root="$root" -f "$here/scan.awk" $(cat "$tmp") || rc=$?
[ "$rc" -eq 0 ] && echo "No findings."
exit "$rc"
