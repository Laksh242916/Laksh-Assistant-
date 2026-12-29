import assert from "node:assert/strict";
import {test} from "node:test";
import handler from "../api/health.js";
test("health does not contact any upstream or leak secrets",async()=>{
  delete process.env.OPENAI_API_KEY;delete process.env.OPENAI_MODEL;delete process.env.JARVIS_CLIENT_TOKEN;
  globalThis.fetch=()=>{throw Error("Unexpected network call")};
  const res=await handler.fetch(new Request("https://localhost.invalid/api/health"));
  assert.equal(res.status,200);
  assert.deepEqual(await res.json(),{status:"ok",ai:"setup_required"});
  process.env.OPENAI_API_KEY="test-key";process.env.OPENAI_MODEL="mock";process.env.JARVIS_CLIENT_TOKEN="x".repeat(32);
  const ready=await handler.fetch(new Request("https://localhost.invalid/api/health"));
  assert.deepEqual(await ready.json(),{status:"ok",ai:"configured"});
});
