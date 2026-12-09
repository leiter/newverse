#!/usr/bin/env node
// Builds firebase/database.rules.humus.json: the rules in database.rules.json, plus
// the same rules once more under /humus, the copy of the tree the long-lived `humus`
// branch works in (DB_ROOT in shared/build.gradle.kts).
//
// database.rules.json stays the one place rules are written. Run this after every
// change to it; `--check` (used by the rules tests) fails when the output is stale.
//
//   node firebase/scripts/build-humus-rules.mjs          # write
//   node firebase/scripts/build-humus-rules.mjs --check  # verify only
//
// The copy differs from the source in one way: an absolute lookup,
// `root.child('x')`, becomes `root.child('humus').child('x')`, so a rule under
// /humus checks the humus tree and not the real one. Relative lookups
// (`newData.parent()...`) need nothing: they climb to /humus on their own.

import { readFileSync, writeFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

export const ROOT = "humus";

const here = (p) => fileURLToPath(new URL(p, import.meta.url));
export const SOURCE = here("../database.rules.json");
export const OUTPUT = here("../database.rules.humus.json");

const rewrite = (node) => {
  if (typeof node === "string") {
    return node.replaceAll("root.child('", `root.child('${ROOT}').child('`);
  }
  if (Array.isArray(node)) return node.map(rewrite);
  if (node && typeof node === "object") {
    return Object.fromEntries(Object.entries(node).map(([k, v]) => [k, rewrite(v)]));
  }
  return node;
};

export function build(sourceText = readFileSync(SOURCE, "utf8")) {
  const source = JSON.parse(sourceText);
  if (ROOT in source.rules) {
    throw new Error(`database.rules.json must not define /${ROOT} itself; it is generated`);
  }
  const unhandled = JSON.stringify(source).match(/root\.(?!child\(')/g);
  if (unhandled) {
    throw new Error(`root used other than as root.child('...'): rewrite rule needs extending`);
  }
  const out = { rules: { ...source.rules, [ROOT]: rewrite(source.rules) } };
  return JSON.stringify(out, null, 2) + "\n";
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const expected = build();
  if (process.argv.includes("--check")) {
    let actual = "";
    try { actual = readFileSync(OUTPUT, "utf8"); } catch {}
    if (actual !== expected) {
      console.error("database.rules.humus.json is stale: run node firebase/scripts/build-humus-rules.mjs");
      process.exit(1);
    }
    console.log("database.rules.humus.json is current");
  } else {
    writeFileSync(OUTPUT, expected);
    console.log(`wrote ${OUTPUT}`);
  }
}
