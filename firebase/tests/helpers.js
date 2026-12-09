import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { initializeTestEnvironment } from "@firebase/rules-unit-testing";

/**
 * Rules file under test. Override with RULES_FILE to run the same suite
 * against an older ruleset, e.g. to confirm a fix actually changed something.
 */
const rulesPath = fileURLToPath(
  new URL(process.env.RULES_FILE ?? "../database.rules.json", import.meta.url)
);

/**
 * Node every test path hangs under. Unset, the suite runs at the database root as
 * always; DB_ROOT=humus (with the generated humus rules) runs the very same tests
 * against the /humus copy of the tree -- `npm run test:humus`.
 */
const dbRoot = (process.env.DB_ROOT ?? "").replace(/^\/+|\/+$/g, "");

/** A database whose ref(path) resolves under dbRoot; ref() is dbRoot itself. */
const rooted = (db) => {
  if (!dbRoot) return db;
  return new Proxy(db, {
    get(target, prop) {
      if (prop === "ref") {
        return (path = "") => {
          const rel = String(path).replace(/^\/+|\/+$/g, "");
          return target.ref(rel ? `${dbRoot}/${rel}` : dbRoot);
        };
      }
      const value = Reflect.get(target, prop);
      return typeof value === "function" ? value.bind(target) : value;
    }
  });
};

/** A context whose database() is rooted. */
const rootedContext = (ctx) => {
  const database = ctx.database.bind(ctx);
  ctx.database = () => rooted(database());
  return ctx;
};

export async function createTestEnv() {
  const env = await initializeTestEnvironment({
    projectId: "newverse-rules-test",
    database: {
      host: "127.0.0.1",
      port: 9000,
      rules: readFileSync(rulesPath, "utf8")
    }
  });
  if (!dbRoot) return env;
  const authenticated = env.authenticatedContext.bind(env);
  const unauthenticated = env.unauthenticatedContext.bind(env);
  const disabled = env.withSecurityRulesDisabled.bind(env);
  env.authenticatedContext = (...args) => rootedContext(authenticated(...args));
  env.unauthenticatedContext = (...args) => rootedContext(unauthenticated(...args));
  env.withSecurityRulesDisabled = (fn) => disabled((ctx) => fn(rootedContext(ctx)));
  return env;
}

/** A signed-in user. Anonymous guests are indistinguishable from these. */
export const asUser = (env, uid) => env.authenticatedContext(uid).database();

/** Seed data bypassing the rules, the way the app would have written it. */
export const seed = (env, fn) => env.withSecurityRulesDisabled((ctx) => fn(ctx.database()));

/** Conversation ids are derived, not random: Conversation.createId(). */
export const conversationId = (a, b) => [a, b].sort().join("_");

export const SELLER = "sellerUid00000000000000000";
export const ALICE = "aliceUid000000000000000000";
export const BOB = "bobUid00000000000000000000";
/** The attacker: a guest who tapped "Continue as guest". */
export const MALLORY = "malloryUid0000000000000000";
