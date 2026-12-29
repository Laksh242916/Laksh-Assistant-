package in.laksh.jarvis;

/** Validate model proposals as untrusted data. No proposal is ever executed by this class. */
public final class ActionProposal {
    public static Command validate(String kind,String target,String body,int value,int minute){
        if(kind==null||target==null||body==null||target.length()>180||body.length()>1000||SensitiveData.hasCredential(target)||SensitiveData.hasCredential(body))return null;
        if(target.contains("://")||target.matches("(?s).*\\p{Cntrl}.*"))return null;
        Command.Kind k;try{k=Command.Kind.valueOf(kind);}catch(Exception ex){return null;}
        switch(k){
            case CALL: if(target.trim().isEmpty()||!body.isEmpty())return null;break;
            case WHATSAPP: case SMS: if(target.trim().isEmpty()||body.trim().isEmpty()||!SensitiveData.safeExternalMessage(body))return null;break;
            case YOUTUBE:case MAPS:case WEB_SEARCH:case LAUNCH_APP:case CALENDAR:
                if(target.trim().isEmpty()||!body.isEmpty())return null;break;
            case SETTINGS:
                if(!target.matches("wifi|bluetooth|airplane|display|battery|network|sound|general")||!body.isEmpty())return null;break;
            case ALARM: if(value<0||value>23||minute<0||minute>59||!target.isEmpty()||body.length()>80)return null;break;
            case TIMER: if(value<1||value>86400||!target.isEmpty()||body.length()>80)return null;break;
            case VOLUME: if(value<0||value>100||!target.isEmpty()||!body.isEmpty())return null;break;
            case FLASHLIGHT: if((value!=0&&value!=1)||!target.isEmpty()||!body.isEmpty())return null;break;
            case CAMERA: if(!target.isEmpty()||!body.isEmpty())return null;break;
            default:return null; // no memory, screen, notification, AI recursively or arbitrary functions
        }
        return new Command(k,target.trim(),body.trim(),value,minute);
    }
    public static String describe(Command c){
        switch(c.kind){
            case CALL:return "Call "+c.target;
            case WHATSAPP:case SMS:return c.kind+" draft to "+c.target+"\n"+c.body;
            case ALARM:return String.format(java.util.Locale.US,"Alarm at %02d:%02d",c.value,c.minute);
            case TIMER:return "Timer "+c.value+" seconds";
            case VOLUME:return "Media volume "+c.value+"%";
            case FLASHLIGHT:return "Flashlight "+(c.value==1?"on":"off");
            default:return c.kind.name().replace('_',' ')+" "+c.target;
        }
    }
}
