package in.laksh.jarvis;
import java.util.*;
import java.util.regex.Pattern;

/** Explicit semicolon/then-separated multi-step plan. Reject entire plan when any step is unsupported. */
public final class LocalPlan {
    private static final Pattern PREFIX=Pattern.compile("(?iu)^(?:plan|do these|multi task|मल्टी टास्क|प्लान)\\s*:\\s*");
    public static boolean requested(String s){return s!=null&&PREFIX.matcher(s.trim()).find();}
    public static List<Command> parse(String text){
        if(!requested(text)||SensitiveData.hasCredential(text))return Collections.emptyList();
        String normalized=PREFIX.matcher(text.trim()).replaceFirst("");
        String[] steps=normalized.split("(?iu)\\s*(?:;|\\bthen\\b|और फिर|फिर)\\s*");
        if(steps.length<2||steps.length>5)return Collections.emptyList();
        ArrayList<Command> result=new ArrayList<>();
        for(String step:steps){
            Command c=CommandParser.parse(step);
            switch(c.kind){
                case CALL:case WHATSAPP:case SMS:case YOUTUBE:case MAPS:case WEB_SEARCH:case LAUNCH_APP:case ALARM:case TIMER:case SETTINGS:case FLASHLIGHT:case VOLUME:case CAMERA:case CALENDAR:case TIME:case DATE:
                    break;
                default:return Collections.emptyList();
            }
            if((c.kind==Command.Kind.SMS||c.kind==Command.Kind.WHATSAPP)&&(!SensitiveData.safeExternalMessage(c.body)||c.body.isEmpty()))return Collections.emptyList();
            result.add(c);
        }
        return result;
    }
    public static boolean autoLowRisk(Command c){
        return c.kind==Command.Kind.VOLUME||c.kind==Command.Kind.TIME||c.kind==Command.Kind.DATE;
    }
}
