import { before, after, beforeEach, describe, it } from "node:test";
import { readFileSync } from "node:fs";
import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { createTestEnv, asUser, seed, SELLER, ALICE, MALLORY } from "./helpers.js";

/**
 * A seller's brand: today its theme document, the look the buy app is drawn
 * with (ui/theme/spec/ThemeSpec.kt). Public to every signed-in user, because
 * every buyer's app needs it before anything else; written only by the seller
 * it belongs to. The document's inner shape is validated by the app, which
 * falls back to the bundled theme on anything it cannot resolve; the rules
 * only make sure it is a theme document at all.
 */
describe("brand", () => {
  let env;
  const OTHER_SELLER = "otherSellerUid000000000000";

  const theme = () =>
    JSON.parse(readFileSync(new URL("../brand/bodenschaetze.theme.json", import.meta.url), "utf8"));

  const themePath = (sellerId) => `brand/${sellerId}/theme`;

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => { await env.clearDatabase(); });

  it("lets the seller write their own theme", async () => {
    await assertSucceeds(asUser(env, SELLER).ref(themePath(SELLER)).set(theme()));
  });

  it("lets any signed-in buyer read it", async () => {
    await seed(env, (db) => db.ref(themePath(SELLER)).set(theme()));
    await assertSucceeds(asUser(env, ALICE).ref(themePath(SELLER)).once("value"));
  });

  it("refuses an unauthenticated reader", async () => {
    await seed(env, (db) => db.ref(themePath(SELLER)).set(theme()));
    await assertFails(env.unauthenticatedContext().database().ref(themePath(SELLER)).once("value"));
  });

  it("refuses anyone writing another seller's theme", async () => {
    await assertFails(asUser(env, MALLORY).ref(themePath(SELLER)).set(theme()));
    await assertFails(asUser(env, OTHER_SELLER).ref(themePath(SELLER)).set(theme()));
  });

  it("refuses a document that is not a theme", async () => {
    const { palette, ...noPalette } = theme();
    await assertFails(asUser(env, SELLER).ref(themePath(SELLER)).set(noPalette));
    await assertFails(asUser(env, SELLER).ref(themePath(SELLER)).set({ ...theme(), schema: "1" }));
    await assertFails(asUser(env, SELLER).ref(themePath(SELLER)).set({ ...theme(), id: "x".repeat(65) }));
  });

  it("refuses anything beside the theme", async () => {
    await assertFails(asUser(env, SELLER).ref(`brand/${SELLER}/secret`).set("x"));
  });

  const identityPath = (sellerId) => `brand/${sellerId}/identity`;
  const identity = (overrides = {}) => ({
    schema: 1,
    displayName: "Bodenschätze",
    logo: "bundled:logo_mark",
    tagline: { de: "Frisch vom Feld", en: "Fresh from the field" },
    privacyUrl: { de: "https://leiter.github.io/newverse/de/privacy.html" },
    ...overrides,
  });

  it("lets the seller write their identity and any signed-in user read it", async () => {
    await assertSucceeds(asUser(env, SELLER).ref(identityPath(SELLER)).set(identity()));
    await assertSucceeds(asUser(env, ALICE).ref(identityPath(SELLER)).once("value"));
  });

  it("refuses an identity written by someone else", async () => {
    await assertFails(asUser(env, MALLORY).ref(identityPath(SELLER)).set(identity()));
  });

  it("refuses an identity without a usable name", async () => {
    const { displayName, ...nameless } = identity();
    await assertFails(asUser(env, SELLER).ref(identityPath(SELLER)).set(nameless));
    await assertFails(asUser(env, SELLER).ref(identityPath(SELLER)).set(identity({ displayName: "" })));
    await assertFails(asUser(env, SELLER).ref(identityPath(SELLER)).set(identity({ displayName: "x".repeat(41) })));
  });

  it("refuses a privacy link that is not https, and fields it does not know", async () => {
    await assertFails(asUser(env, SELLER).ref(identityPath(SELLER)).set(identity({ privacyUrl: { de: "http://x" } })));
    await assertFails(asUser(env, SELLER).ref(identityPath(SELLER)).set(identity({ script: "x" })));
  });

  it("lets the seller remove their theme, which brings back the bundled one", async () => {
    await seed(env, (db) => db.ref(themePath(SELLER)).set(theme()));
    await assertSucceeds(asUser(env, SELLER).ref(themePath(SELLER)).remove());
  });
});
