#!/usr/bin/env bash
# Serve the Sortiment page locally.
#
# A plain file:// open will not work: app.js fetches catalog.json, and a fetch from
# a file:// origin is blocked as cross-origin. So: any static server will do, and
# Python's is already installed.
#
#   web/sortiment/serve.sh          -> http://localhost:8099
#   web/sortiment/serve.sh 9000     -> a different port
#
# Bound to localhost on purpose. The page is not published, and §7.2 of
# doc/design/catalogue-on-cutthecrap-subdomain.md is why: public prices bring the
# Preisangabenverordnung in, and none of its three items is on the page yet.

set -euo pipefail

PORT="${1:-8099}"
DIR="$(cd "$(dirname "$0")" && pwd)"

if [ ! -f "${DIR}/catalog.json" ]; then
	echo "catalog.json fehlt. Erzeugen mit:" >&2
	echo "  ./gradlew :shared:testSellDebugUnitTest --tests '*SortimentCatalogTest' --rerun" >&2
	exit 1
fi

echo "Sortiment auf http://localhost:${PORT}  (Strg-C beendet es)"
exec python3 -m http.server "${PORT}" --bind 127.0.0.1 --directory "${DIR}"
