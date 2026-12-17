import { test } from "node:test";
import assert from "node:assert/strict";
import { ehIdPublico } from "../lib/idPublico.ts";

test("aceita o UUID que a API devolve, em minúsculas ou maiúsculas", () => {
  assert.equal(ehIdPublico("57838219-4565-4727-9931-466f49cc566f"), true);
  assert.equal(ehIdPublico("57838219-4565-4727-9931-466F49CC566F"), true);
});

test("recusa o id numérico antigo e textos que não são UUID", () => {
  assert.equal(ehIdPublico("42"), false);
  assert.equal(ehIdPublico(""), false);
  assert.equal(ehIdPublico("57838219-4565-4727-9931"), false);
  assert.equal(ehIdPublico("../admin"), false);
});
