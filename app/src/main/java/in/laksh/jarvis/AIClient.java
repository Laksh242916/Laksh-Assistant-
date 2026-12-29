package in.laksh.jarvis;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Optional text/image client. Only reviewed user inputs go to the configured HTTPS backend. */
public final class AIClient {
  public static final class Result {
    public final String answer;
    public final Command proposal;
    Result(String answer,Command proposal){this.answer=answer;this.proposal=proposal;}
  }
  public static boolean validEndpoint(String endpoint) {
    try {
      URL u=new URL(endpoint);
      return "https".equalsIgnoreCase(u.getProtocol()) && !u.getHost().isEmpty()
        && !u.getHost().equalsIgnoreCase("api.openai.com") && u.getUserInfo()==null
        && u.getQuery()==null && u.getRef()==null;
    } catch(Exception e){return false;}
  }
  public static Result ask(String endpoint,String token,String question,JSONArray context,String imageBase64,String profile)throws Exception {
    if(!validEndpoint(endpoint)||token.length()<20||question.length()>1500||!SensitiveData.safeForCloud(question))throw new IOException("Invalid config or sensitive question");
    if(imageBase64!=null&&imageBase64.length()>470000)throw new IOException("Image too large");
    HttpsURLConnection c=(HttpsURLConnection)new URL(endpoint).openConnection();
    c.setConnectTimeout(10000);c.setReadTimeout(35000);c.setInstanceFollowRedirects(false);
    c.setRequestMethod("POST");c.setDoOutput(true);
    c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Accept","application/json");
    JSONObject payload=new JSONObject().put("question",question);
    if(context!=null&&context.length()>0)payload.put("context",context);
    if(imageBase64!=null)payload.put("image",imageBase64);
    if("fast".equals(profile)||"smart".equals(profile))payload.put("profile",profile);
    byte[] data=payload.toString().getBytes(StandardCharsets.UTF_8);
    c.setFixedLengthStreamingMode(data.length);
    try {
      try(OutputStream out=c.getOutputStream()){out.write(data);}
      if(c.getResponseCode()!=200)throw new IOException("Backend error");
      ByteArrayOutputStream buf=new ByteArrayOutputStream();byte[] block=new byte[4096];
      try(InputStream in=c.getInputStream()){int n;while((n=in.read(block))!=-1){if(buf.size()+n>64000)throw new IOException("Response too large");buf.write(block,0,n);}}
      JSONObject json=new JSONObject(new String(buf.toByteArray(),StandardCharsets.UTF_8));
      String a=json.optString("answer","").trim();JSONObject p=json.optJSONObject("proposal");Command action=null;
      if(p!=null){
        action=ActionProposal.validate(p.optString("kind",""),p.optString("target",""),p.optString("body",""),p.optInt("value",-1),p.optInt("minute",-1));
        if(imageBase64!=null)action=null; // images never generate native action proposals
      }
      if(a.isEmpty()&&action==null)throw new IOException("Empty/invalid answer");
      if(SensitiveData.hasCredential(a))a="The answer contained a credential-like detail and was withheld.";
      return new Result(a.length()>6000?a.substring(0,6000)+"…":a,action);
    }finally{c.disconnect();}
  }
}
