import assert from "node:assert/strict";
import {test} from "node:test";
import handler,{validateProposal} from "../api/ask.js";
const token="test-only-private-token-32-characters-aaaaaaaa";
process.env.JARVIS_CLIENT_TOKEN=token;process.env.OPENAI_API_KEY="test-only-not-a-real-key";process.env.OPENAI_MODEL="mock-model";
const req=(body,auth=token,method="POST")=>new Request("https://localhost.invalid/api/ask",{method,headers:{authorization:"Bearer "+auth,"content-type":"application/json"},...(method==="POST"?{body:JSON.stringify(body)}:{})});
let calls=0;let last;
function mock(out){globalThis.fetch=async(url,opts)=>{calls++;assert.equal(url,"https://api.openai.com/v1/responses");assert.equal(opts.headers.Authorization,"Bearer test-only-not-a-real-key");last=JSON.parse(opts.body);assert.equal(last.store,false);assert.equal(last.max_output_tokens,850);assert.ok(["mock-model","mock-fast"].includes(last.model));return new Response(JSON.stringify({output:out}),{status:200});};}
const answerOut=[{type:"message",content:[{type:"output_text",text:"A graph has vertices and edges."}]}];
mock(answerOut);
test("GET rejected without upstream",async()=>{assert.equal((await handler.fetch(req(null,token,"GET"))).status,405);assert.equal(calls,0)});
test("Unauthenticated rejected",async()=>{assert.equal((await handler.fetch(req({question:"Explain a graph"},"wrong"))).status,401);assert.equal(calls,0)});
test("Extra action fields and secret-like query rejected",async()=>{for(const body of [{question:"Explain a graph",action:"call"},{question:"OTP 123456"},{question:"read my screen"}])assert.equal((await handler.fetch(req(body))).status,400);assert.equal(calls,0)});
test("Overlong question rejected",async()=>{assert.equal((await handler.fetch(req({question:"x".repeat(1501)}))).status,400);assert.equal(calls,0)});
test("Mock valid text answer",async()=>{const r=await handler.fetch(req({question:"Explain a graph"}));assert.equal(r.status,200);assert.deepEqual(await r.json(),{answer:"A graph has vertices and edges."});assert.equal(last.input[0].content,"Explain a graph");assert.equal(last.tools[0].name,"propose_phone_action");});
test("Opt-in prior context passed",async()=>{await handler.fetch(req({question:"continue",context:[{role:"user",text:"Explain trees"},{role:"assistant",text:"Trees are connected acyclic graphs."}]}));assert.equal(last.input.length,3);assert.equal(last.input[0].content,"Explain trees");});
test("Reject private or invalid context",async()=>{let n=calls;for(const context of [[{role:"system",text:"hi"}],[{role:"user",text:"password is bad"}],[{role:"user",text:"hi",private:"x"}]])assert.equal((await handler.fetch(req({question:"Explain trees",context}))).status,400);assert.equal(calls,n)});
const valid={kind:"CALL",target:"Friend",body:"",value:-1,minute:-1};
test("Model proposal returned but never executed",async()=>{mock([{type:"function_call",name:"propose_phone_action",arguments:JSON.stringify(valid)}]);const r=await handler.fetch(req({question:"Please call my friend"}));assert.deepEqual(await r.json(),{answer:"",proposal:valid});});
test("Only configured model profiles accepted",async()=>{let n=calls;assert.equal((await handler.fetch(req({question:"Explain trees",profile:"arbitrary"}))).status,400);assert.equal((await handler.fetch(req({question:"Explain trees",profile:"smart"}))).status,503);assert.equal(calls,n);process.env.OPENAI_MODEL_FAST="mock-fast";mock(answerOut);assert.equal((await handler.fetch(req({question:"Explain trees",profile:"fast"}))).status,200);assert.equal(last.model,"mock-fast");});
test("Bad proposals rejected",()=>{for(const bad of [{...valid,kind:"UNLOCK"},{...valid,kind:"SETTINGS",target:"authentication"},{...valid,kind:"SMS",body:"OTP 123456"},{...valid,kind:"CALL",target:"tel://x"},{...valid,kind:"ALARM",target:"",value:99,minute:0}])assert.equal(validateProposal(bad),null)});
test("Image Q&A uses no tools or context",async()=>{mock(answerOut);const jpg=Buffer.concat([Buffer.from([0xff,0xd8,0xff]),Buffer.alloc(20,0),Buffer.from([0xff,0xd9])]).toString("base64");const r=await handler.fetch(req({question:"Describe the diagram",image:jpg,context:[{role:"user",text:"old"}]}));assert.equal(r.status,200);assert.equal(last.tools,undefined);assert.equal(last.input.length,1);assert.equal(last.input[0].content[1].type,"input_image");});
test("Invalid image rejected without upstream",async()=>{let n=calls;assert.equal((await handler.fetch(req({question:"Describe it",image:"not-image"}))).status,400);assert.equal(calls,n)});
test("OpenRouter profile uses fixed provider endpoint with privacy preferences",async()=>{
  process.env.AI_PROVIDER_SMART="openrouter";process.env.OPENROUTER_API_KEY="mock-router-key";process.env.OPENROUTER_MODEL_SMART="provider/mock-vision";
  globalThis.fetch=async(url,opts)=>{assert.equal(url,"https://openrouter.ai/api/v1/responses");assert.equal(opts.headers.Authorization,"Bearer mock-router-key");const p=JSON.parse(opts.body);assert.equal(p.model,"provider/mock-vision");assert.deepEqual(p.provider,{data_collection:"deny",zdr:true,require_parameters:true});return new Response(JSON.stringify({output:answerOut}),{status:200});};
  assert.equal((await handler.fetch(req({question:"Explain trees",profile:"smart"}))).status,200);
});
test("Upstream failure sanitized",async()=>{globalThis.fetch=async()=>new Response("private detail",{status:429});const r=await handler.fetch(req({question:"Explain a graph"}));assert.equal(r.status,502);assert.deepEqual(await r.json(),{error:"AI upstream unavailable"});});

test("Diagnostic logs contain only fixed labels and status; no credentials or question or upstream text",async()=>{
  const logs=[]; const warn=console.warn; console.warn=(...args)=>logs.push(args);
  try {
    const privateQuestion="A private diagnostic sentence about geography";
    const r1=await handler.fetch(req({question:privateQuestion},"wrong-sensitive-auth"));
    assert.equal(r1.status,401); assert.deepEqual(await r1.json(),{error:"Unauthorized"});
    for(const status of [400,401,402,403,404,429,500,503]) {
      globalThis.fetch=async()=>new Response("upstream private body",{status});
      const r=await handler.fetch(req({question:privateQuestion}));
      assert.equal(r.status,502);assert.deepEqual(await r.json(),{error:"AI upstream unavailable"});
    }
    globalThis.fetch=async()=>new Response(JSON.stringify({output:[]}),{status:200});
    const empty=await handler.fetch(req({question:privateQuestion}));
    assert.deepEqual(await empty.json(),{error:"No answer produced"});
    globalThis.fetch=async()=>{const e=new Error("private transport detail");e.name="TimeoutError";throw e;};
    assert.deepEqual(await (await handler.fetch(req({question:privateQuestion}))).json(),{error:"AI request unsuccessful"});
    globalThis.fetch=async()=>new Response("private malformed payload",{status:200});
    assert.deepEqual(await (await handler.fetch(req({question:privateQuestion}))).json(),{error:"AI request unsuccessful"});
    assert.deepEqual(logs,[["[jarvis-ai]","auth_rejected",401],...[400,401,402,403,404,429,500,503].map(status=>["[jarvis-ai]","upstream_http_failure",status]),["[jarvis-ai]","upstream_empty_output",502],["[jarvis-ai]","upstream_timeout",502],["[jarvis-ai]","upstream_transport_or_decode_failure",502]]);
  }finally{console.warn=warn;}
});
