#!/usr/bin/env python3
"""
Gives every article that has no badge the REGIONAL badge, so nothing changes
visibly when the literal "Regional & frisch" becomes data
(doc/plans/humus-branch.md, Phase 3, "Article badge").

Reads an export of the `articles` node, prints the multi-path update for
`firebase database:update <root>`. Never overwrites a badge that is set.

    firebase database:get /humus/articles --project dev > articles.json
    python3 firebase/scripts/article-badge-migration.py articles.json > update.json
    firebase database:update /humus/articles update.json --project dev
"""
import json
import sys

articles = json.load(open(sys.argv[1])) or {}
update = {
    f"{seller}/{article}/badge": "REGIONAL"
    for seller, by_id in articles.items()
    for article, fields in (by_id or {}).items()
    if isinstance(fields, dict) and "badge" not in fields
}
json.dump(update, sys.stdout, indent=1, ensure_ascii=False)
print(f"{len(update)} articles get REGIONAL", file=sys.stderr)
