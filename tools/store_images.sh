#!/usr/bin/env bash
# Rebuilds the README / store images from the plain screenshots in docs/images/store/screens/.
#
#   tools/store_images.sh            # uses Playwright's headless shell, Chrome, Brave or Chromium
#   CHROME=/path/to/browser tools/store_images.sh
#
# Writes, in docs/images/store/: 01-home.png … 08-dark.png (captioned, 1080×1920, in listing order) and
# feature-graphic.png (1024×500). The layout lives in tools/store_images.html. The plain screenshots have the
# status bar cropped off and are 820 px wide.
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${CHROME:-}" ]; then
  # The headless shell comes first: full browsers can hang on macOS while the display is asleep.
  for c in "$HOME"/Library/Caches/ms-playwright/chromium_headless_shell-*/*/*headless*shell \
           "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" \
           "/Applications/Brave Browser.app/Contents/MacOS/Brave Browser" \
           "/Applications/Chromium.app/Contents/MacOS/Chromium" \
           google-chrome chromium chromium-browser; do
    if [ -x "$c" ] || command -v "$c" >/dev/null 2>&1; then CHROME="$c"; break; fi
  done
fi
[ -n "${CHROME:-}" ] || { echo "No Chromium-based browser found; set CHROME=/path/to/browser" >&2; exit 1; }

page="file://$PWD/tools/store_images.html"
out=docs/images/store
profile=$(mktemp -d) # a throwaway profile, so a browser that is already open is left alone
trap 'rm -rf "$profile"' EXIT
enc() { python3 -c 'import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))' "$1"; }
render() { rm -f "$2"
  "$CHROME" --headless=new --user-data-dir="$profile" --no-first-run --hide-scrollbars --force-device-scale-factor=1 \
  --window-size="$1" --virtual-time-budget=3000 --screenshot="$PWD/$2" "$3" >/dev/null 2>&1 </dev/null || true
  [ -s "$2" ] || { echo "Could not render $2" >&2; exit 1; }
  echo "$2"; }

# name | screenshot | title | subtitle
while IFS='|' read -r name shot title subtitle; do
  render 1080,1920 "$out/$name.png" "$page?shot=$shot&title=$(enc "$title")&subtitle=$(enc "$subtitle")"
done <<'SHOTS'
01-home|home|Room for what matters|What fills your phone, at a glance
02-clean|clean|Review, then clean|Only what is safe is ticked for you
03-done|done|Gone in a moment|Watch the space come back
04-duplicates|duplicates|One copy is enough|Exact duplicates, one always stays
05-similar|similar|Keep the best shot|Photos taken moments apart
06-storage|storage|Where the space went|Apps, videos, photos and the rest
07-apps|apps|Every app, weighed|App, data and cache, side by side
08-dark|dark|Easy at night|Light, dark or automatic
SHOTS
render 1024,500 "$out/feature-graphic.png" "$page?feature=1"
