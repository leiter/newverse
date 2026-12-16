#!/usr/bin/env python3
"""
The data half of bringing branch `humus` home (doc/plans/humus-branch.md, Phase 6):
what the root tree needs once the app reads it with DB_ROOT = "".

Prints one multi-path update for `firebase database:update /`; writes nothing
itself. Never overwrites what is set.

- articles/{seller}/{article}/badge = REGIONAL, for every article without a badge,
  so "Regional & frisch" stays on every card (Phase 3, "Article badge").
- brand/{seller}/theme = brands/bodenschaetze/theme.json, with --theme,
  only where no theme is stored. Optional: the app's bundled theme is the same
  value, so leaving it out changes nothing visible; writing it lets the seller
  edit the brand from a stored document.
- ui/...: nothing. No stored home means the bundled home, which is today's.

Rules go first: deploy database.rules.json (it accepts `badge`, `brand`, `ui`)
before applying the update.

    firebase database:get /articles --project <p> > articles.json
    firebase database:get /brand --project <p> > brand.json      # with --theme
    python3 firebase/scripts/bring-home-migration.py articles.json \
        [--theme <sellerId> brand.json] > update.json
    firebase database:update / update.json --project <p>
"""
import json
import os
import sys


def load(path):
    with open(path) as f:
        return json.load(f) or {}


def badge_updates(articles):
    return {
        f"articles/{seller}/{article}/badge": "REGIONAL"
        for seller, by_id in articles.items()
        for article, fields in (by_id or {}).items()
        if isinstance(fields, dict) and "badge" not in fields
    }


def theme_updates(seller, brand):
    if (brand.get(seller) or {}).get("theme"):
        return {}
    here = os.path.dirname(os.path.abspath(__file__))
    theme = load(os.path.join(here, "..", "..", "brands", "bodenschaetze", "theme.json"))
    return {f"brand/{seller}/theme": theme}


def main(argv):
    if len(argv) not in (2, 5) or (len(argv) == 5 and argv[2] != "--theme"):
        sys.exit(__doc__)
    update = badge_updates(load(argv[1]))
    badges = len(update)
    themes = {}
    if len(argv) == 5:
        themes = theme_updates(argv[3], load(argv[4]))
        update.update(themes)
    json.dump(update, sys.stdout, indent=1, ensure_ascii=False)
    print(f"{badges} articles get REGIONAL; {len(themes)} theme(s) written", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv)
