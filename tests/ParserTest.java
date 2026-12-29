package in.laksh.jarvis;
import static in.laksh.jarvis.Command.Kind.*;
public final class ParserTest {
  static int passed=0;
  static void ck(String utterance,Command.Kind kind,String target,String body,int value,int min){
    Command c=CommandParser.parse(utterance);
    if(c.kind!=kind||(target!=null&&!target.equals(c.target))||(body!=null&&!body.equals(c.body))||(value!=-999&&c.value!=value)||(min!=-999&&c.minute!=min))
      throw new AssertionError(utterance+" expected "+kind+" "+target+" "+body+" "+value+":"+min+" got "+c.kind+" "+c.target+" "+c.body+" "+c.value+":"+c.minute);
    passed++;
  }
  static void c(String u,Command.Kind k,String t){ck(u,k,t,null,-999,-999);}
  static void msg(String u,Command.Kind k,String t,String b){ck(u,k,t,b,-999,-999);}
  static void num(String u,Command.Kind k,int v,int m){ck(u,k,null,null,v,m);}
  public static void main(String[]args){
    c("Rahul bhaiya ko call lagao",CALL,"Rahul bhaiya");
    c("भैया राहुल भैया को फोन लगाओ",CALL,"राहुल भैया");
    c("Papa ko call karo",CALL,"Papa");
    c("Call 9876543210",CALL,"9876543210");
    c("Hey Jarvis call Papa",CALL,"Papa");
    msg("WhatsApp pe Rahul ko message karo, when will you arrive",WHATSAPP,"Rahul","when will you arrive");
    msg("व्हाट्सऐप पे राहुल को मैसेज करो, कब तक पहुँचोगे",WHATSAPP,"राहुल","कब तक पहुँचोगे");
    msg("WhatsApp Rahul ko message",WHATSAPP,"Rahul","");
    msg("SMS Rahul ko message karo, call me",SMS,"Rahul","call me");
    msg("message Rahul: YouTube pe music chalao",SMS,"Rahul","YouTube pe music chalao");
    c("YouTube pe Discrete Structure ka video chalao",YOUTUBE,"Discrete Structure");
    c("यूट्यूब पे डिस्क्रीट स्ट्रक्चर का वीडियो चलाओ",YOUTUBE,"डिस्क्रीट स्ट्रक्चर");
    c("Instagram kholo",LAUNCH_APP,"Instagram");
    c("open Spotify",LAUNCH_APP,"Spotify");
    c("WhatsApp kholo",LAUNCH_APP,"WhatsApp");
    c("Maps pe railway station",MAPS,"railway station");
    c("Google pe RGPV syllabus search",WEB_SEARCH,"RGPV syllabus");
    num("Alarm 7:30 am",ALARM,7,30);
    num("alarm 7 pm",ALARM,19,0);
    num("सुबह ७ बजे अलार्म",ALARM,7,0);
    num("10 minute timer",TIMER,600,-1);
    num("timer 30 seconds",TIMER,30,-1);
    num("Flashlight on",FLASHLIGHT,1,-1);
    num("Torch band karo",FLASHLIGHT,0,-1);
    num("Volume 50 percent",VOLUME,50,-1);
    num("आवाज कम करो",VOLUME,-3,-1);
    c("WiFi settings",SETTINGS,"wifi");
    c("Bluetooth off",SETTINGS,"bluetooth");
    c("Camera kholo",CAMERA,"");
    c("Calendar meeting with client",CALENDAR,"meeting with client");
    c("Note revise graph theory",NOTE,"revise graph theory");
    c("Show notes",NOTES,"");
    c("What time is it",TIME,"");
    c("aaj ki date",DATE,"");
    c("haan",CONFIRM,"");
    c("नहीं",CANCEL,"");
    c("hello how are you",UNKNOWN,"");
    c("unlock phone",UNKNOWN,"");
    c("read OTP and send it",UNKNOWN,"");
    c("timer 3000 hours",UNKNOWN,"");
    c("alarm 99 pm",UNKNOWN,"");
    c("volume 110",UNKNOWN,"");
    c("Ask AI explain graph theory",ASK_AI,"explain graph theory");
    c("एआई से पूछो ग्राफ क्या है",ASK_AI,"ग्राफ क्या है");
    msg("SMS Rahul ko message karo, WhatsApp check karna",SMS,"Rahul","WhatsApp check karna");
    c("Phone kholo",LAUNCH_APP,"Phone");
    c("Google pe RGPV syllabus search karo",WEB_SEARCH,"RGPV syllabus");
    System.out.println(passed+" parser cases passed");
  }
}
