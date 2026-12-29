// Model and provider selection is server-only; no arbitrary URL or model from Android.
export function providerConfig(profile="default"){
  if(!["default","fast","smart"].includes(profile))return null;
  const suffix=profile==="default"?"":"_"+profile.toUpperCase();
  const kind=(process.env["AI_PROVIDER"+suffix]||process.env.AI_PROVIDER||"openai").toLowerCase();
  if(kind!=="openai"&&kind!=="openrouter")return null;
  const prefix=kind==="openai"?"OPENAI":"OPENROUTER";
  const key=process.env[prefix+"_API_KEY"];
  const model=process.env[prefix+"_MODEL"+suffix];
  if(!key||!model)return null;
  return {kind,key,model,url:kind==="openai"?"https://api.openai.com/v1/responses":"https://openrouter.ai/api/v1/responses"};
}
export function configured(){return (process.env.JARVIS_CLIENT_TOKEN||"").length>=32&&Boolean(providerConfig());}
