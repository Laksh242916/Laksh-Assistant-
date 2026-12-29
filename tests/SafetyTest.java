package in.laksh.jarvis;
import java.util.*;
import static in.laksh.jarvis.Command.Kind.*;
public final class SafetyTest {
  static int passed;
  static void check(boolean condition,String label){if(!condition)throw new AssertionError(label);passed++;}
  public static void main(String[] args){
    check(SensitiveData.hasCredential("OTP 123456"),"OTP detected");
    check(SensitiveData.hasCredential("password is something"),"password detected");
    check(SensitiveData.hasCredential("ओटीपी १२३४५६"),"Hindi OTP detected");
    check(SensitiveData.hasCredential("sk-12345678901234567"),"API secret detected");
    check(!SensitiveData.safeForCloud("read my screen"),"private screen request blocked");
    check(!SensitiveData.safeForCloud("send notifications"),"notification request blocked");
    check(SensitiveData.safeForCloud("explain the graph"),"ordinary question");
    check(!SensitiveData.safeExternalMessage("123456"),"bare code blocked");
    check(SensitiveData.safeExternalMessage("when will you return"),"ordinary draft");
    check(!SafeScreenPolicy.allowedApp("com.whatsapp"),"private app blocked");
    check(!SafeScreenPolicy.allowedApp("com.android.settings"),"settings blocked");
    check(SafeScreenPolicy.allowedApp("com.google.android.youtube"),"allowed video app");
    check(!SafeScreenPolicy.allowedTap("com.google.android.youtube","Subscribe"),"subscribe blocked");
    check(!SafeScreenPolicy.allowedTap("com.google.android.youtube","Share"),"share blocked");
    check(SafeScreenPolicy.allowedTap("com.google.android.youtube","Play"),"play allowed");
    check(SafeScreenPolicy.allowedTap("com.android.calculator2","5"),"calculator digit");
    check(!SafeScreenPolicy.allowedTap("com.google.android.youtube","5"),"digit blocked outside calculator");
    check(!SafeScreenPolicy.safeLabel("Sign in"),"auth screen blocked");
    check(!SafeScreenPolicy.safeLabel("UPI PIN"),"payment screen blocked");
    check(ActionProposal.validate("CALL","Friend","",-1,-1)!=null,"call proposal");
    check(ActionProposal.validate("UNLOCK","","",-1,-1)==null,"arbitrary action blocked");
    check(ActionProposal.validate("WHATSAPP","Friend","OTP 123456",-1,-1)==null,"secret send blocked");
    check(ActionProposal.validate("SMS","Friend","123456",-1,-1)==null,"code send blocked");
    check(ActionProposal.validate("VOLUME","","",200,-1)==null,"invalid volume");
    check(ActionProposal.validate("ALARM","","",25,30)==null,"invalid alarm");
    check(ActionProposal.validate("SETTINGS","wifi","",-1,-1)!=null,"wifi proposal");
    check(ActionProposal.validate("SETTINGS","security","",-1,-1)==null,"security setting blocked");
    check(ActionProposal.validate("LAUNCH_APP","https://example.com","",-1,-1)==null,"URI injection blocked");
    check(ActionProposal.validate("MEMORY_ADD","private","",-1,-1)==null,"model cannot store memory");
    check(LocalPlan.parse("Plan: volume 30 percent; what time is it; YouTube pe graph theory").size()==3,"plan parsed");
    check(LocalPlan.parse("Plan: volume 30 percent; unlock phone").isEmpty(),"unsupported plan rejected");
    check(LocalPlan.parse("Plan: volume 30 percent; SMS Friend ko message karo, OTP 123456").isEmpty(),"secret plan rejected");
    check(LocalPlan.autoLowRisk(CommandParser.parse("Volume 20")),"volume low risk");
    check(!LocalPlan.autoLowRisk(CommandParser.parse("Call Friend")),"call never auto low risk");
    check(CommandParser.parse("Remember language = Hindi").kind==MEMORY_ADD,"memory add");
    check(CommandParser.parse("show memory").kind==MEMORY_VIEW,"memory view");
    check(CommandParser.parse("Recall language").kind==MEMORY_FIND,"memory retrieval");
    check(CommandParser.parse("notification summary").kind==BRIEFING,"briefing");
    check(CommandParser.parse("visual question").kind==VISUAL,"image picker");
    check(CommandParser.parse("next step").kind==NEXT_PLAN,"next step");
    check(CommandParser.parse("cancel plan").kind==CANCEL_PLAN,"cancel plan");
    Command message=CommandParser.parse("WhatsApp pe Friend ko message karo, Where are you?");
    check(message.kind==WHATSAPP&&message.body.equals("Where are you?"),"preserve punctuation");
    System.out.println(passed+" safety / plan / memory grammar cases passed");
  }
}
