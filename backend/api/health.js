// A read-only reachability check. Never contacts AI providers or exposes secrets.
import { configured } from "../config.js";
export default { async fetch(request) {
  if(request.method!=="GET"&&request.method!=="HEAD")return new Response(null,{status:405,headers:{"Cache-Control":"no-store"}});
  const ready=configured();
  const headers={"Cache-Control":"no-store","Content-Type":"application/json"};
  return new Response(request.method==="HEAD"?null:JSON.stringify({status:"ok",ai:ready?"configured":"setup_required"}),{status:200,headers});
}};
