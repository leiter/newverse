import { before, after, beforeEach, describe, it } from "node:test";
import { assertFails, assertSucceeds } from "@firebase/rules-unit-testing";
import { createTestEnv, asUser, seed, SELLER, ALICE, MALLORY } from "./helpers.js";

/**
 * A screen the seller composes for the buy app (domain/model/ScreenSpec.kt):
 * today the home's feed. Public to every signed-in user, written only by its
 * seller. The rules hold the shape and the sizes; what a template accepts is the
 * app's to judge, and an app that cannot draw a spec falls back to its bundled
 * screen.
 */
describe("ui", () => {
  let env;
  const path = (sellerId, screen = "home") => `ui/${sellerId}/${screen}`;
  const home = (overrides = {}) => ({
    schema: 1,
    id: "home",
    template: "FEED",
    showHero: true,
    sections: [
      { id: "new", kind: "PRODUCTS", title: "Neu im Sortiment", subtitle: "", source: "badge:NEW", limit: 4, body: "", active: true },
      { id: "catalogue", kind: "CATALOGUE", title: "", subtitle: "", source: "", limit: 6, body: "", active: true },
    ],
    ...overrides,
  });

  before(async () => { env = await createTestEnv(); });
  after(async () => { await env.cleanup(); });
  beforeEach(async () => { await env.clearDatabase(); });

  it("lets the seller write their home and any signed-in buyer read it", async () => {
    await assertSucceeds(asUser(env, SELLER).ref(path(SELLER)).set(home()));
    await assertSucceeds(asUser(env, ALICE).ref(path(SELLER)).once("value"));
  });

  it("refuses an unauthenticated reader", async () => {
    await seed(env, (db) => db.ref(path(SELLER)).set(home()));
    await assertFails(env.unauthenticatedContext().database().ref(path(SELLER)).once("value"));
  });

  it("refuses anyone writing another seller's screen", async () => {
    await assertFails(asUser(env, MALLORY).ref(path(SELLER)).set(home()));
  });

  it("lets the seller take their screen away, which brings the bundled one back", async () => {
    await seed(env, (db) => db.ref(path(SELLER)).set(home()));
    await assertSucceeds(asUser(env, SELLER).ref(path(SELLER)).remove());
  });

  it("refuses a document that is no screen", async () => {
    const { template, ...noTemplate } = home();
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(noTemplate));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(home({ schema: "1" })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(home({ id: "other" })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER, "Home!")).set(home({ id: "Home!" })));
  });

  it("holds every section to its sizes", async () => {
    const withSection = (patch) => home({ sections: [{ ...home().sections[1], ...patch }] });
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(withSection({ title: "x".repeat(61) })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(withSection({ body: "x".repeat(281) })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(withSection({ limit: 13 })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(withSection({ id: "" })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(withSection({ script: "alert(1)" })));
    await assertSucceeds(asUser(env, SELLER).ref(path(SELLER)).set(withSection({ audience: "APPROVED_ONLY" })));
  });

  it("refuses more than ten sections and anything beside the screen", async () => {
    const many = Array.from({ length: 11 }, (_, i) => ({ id: `s${i}`, kind: "NOTICE", title: "t", body: "b" }));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(home({ sections: many })));
    await assertFails(asUser(env, SELLER).ref(path(SELLER)).set(home({ layout: "free" })));
  });
});
