# JARVIS v0.3 optional private AI gateway
Separate Vercel Node.js function, **not deployed by this code generation step**. v0.2's deployed backend only supports its original text contract. Deploy this v0.3 folder when approved to use context, tool proposals, visual Q&A and model profiles. GET /api/health is read-only, reports setup_required if the default profile isn't configured and never calls an AI provider. POST /api/ask denies unconfigured requests (503) and unauthenticated requests (401).

## Configuration — server environment only
- JARVIS_CLIENT_TOKEN: generate at least 32 random characters; keep private. This is the token entered in JARVIS; not an AI provider key.
- AI_PROVIDER: openai (default) or openrouter.
- OPENAI_API_KEY and OPENAI_MODEL if choosing OpenAI.
- OPENROUTER_API_KEY and OPENROUTER_MODEL if choosing OpenRouter.
- Optional AI_PROVIDER_FAST / AI_PROVIDER_SMART (defaults to AI_PROVIDER); each enabled model profile needs its server-side model env var e.g. OPENAI_MODEL_FAST / OPENROUTER_MODEL_SMART. Only configured profiles work; no client-chosen arbitrary model/URL and no silent fallback to a different cost/provider.
Use secure environment/secret settings on the hosted backend, never paste provider keys into the phone or public repo. Choose a model that supports Responses API, tool calling and/or image understanding as desired; provider/model availability and price vary. For OpenRouter, the adapter requests data_collection=deny, zdr=true and require_parameters=true, but this is not a guarantee of retention across every upstream provider; review OpenRouter privacy settings, safety-retention policies and provider terms. Configure key credit limits; choose model and budget explicitly. API usage can cost money independent of ChatGPT.

After deploying this exact backend folder to an authorized project, set server secrets, check health, then in JARVIS choose AI Q&A and enter your HTTPS /api/ask URL and **backend access token**. Token remains app-session memory only; endpoint saved locally. AI question content from the phone is bounded, credential-like requests blocked, image only explicit selected reviewed JPEG, context only recent opt-in AI text. No user memory, contacts, notification contents or accessibility screen content is automatically transmitted. Image secret detection is not reliable; do not upload sensitive images. Generated text/proposal is untrusted and never executes server or phone actions without local validation and review.

## Implementation / production hardening
Frameworkless Vercel Web Request/Response handler with fixed allowlisted provider URLs, constant-time auth token comparison, maximum request/question/history/JPEG/output sizes, short timeout, no automatic cost-bearing retries, sanitized errors, store:false and no server-side tool execution. Optional model tool proposal kind and arguments validated on server and Android. Image path disables tool proposals and prior chat context. No app-side provider credentials. No logging of prompt or key. A production deployment requires a durable quota/rate limiter and account-level spend controls, actual model capability tests, retention review and device acceptance. Configure these before exposing AI usage. This sample must not be considered a production billing guarantee.

Run `node --test` for mocked tests. No live requests are made. 
- OpenAI quickstart: https://developers.openai.com/api/docs/quickstart
- OpenAI key safety/production: https://developers.openai.com/api/docs/guides/production-best-practices
- OpenRouter Responses: https://www.openrouter.ai/docs/api_reference/responses/overview
- OpenRouter privacy and routing: https://openrouter.ai/docs/guides/routing/provider-selection
- Vercel Node runtime: https://vercel.com/docs/functions/runtimes/node-js
