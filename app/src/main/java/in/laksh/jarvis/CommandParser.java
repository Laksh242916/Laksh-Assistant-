package in.laksh.jarvis;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static in.laksh.jarvis.Command.Kind.*;

/** Explicitly-scoped natural-language grammar. Extend by adding a Kind and a handler. */
public final class CommandParser {
    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static Matcher find(String pattern, String s) { return Pattern.compile(pattern, FLAGS).matcher(s); }
    private static String clean(String s) { return s.trim().replaceAll("^[,;:!?।\\s]+|[,;:!?।\\s]+$", "").trim(); }
    private static String stripPolite(String s) {
        return s.replaceFirst("(?iu)^(?:(?:hey|hi|okay|ok|bhaiya|bhai|jarvis|जार्विस|भैया|भाई|please|प्लीज)[,\\s]+)+", "").trim();
    }
    private static final String CONTACT_TO = "(?:ko|को|se|से)";
    private static final String MSG = "(?:message|msg|text|मैसेज|मेसिज|संदेश)";
    private static final String SEND = "(?:bhejo|bhej|send|karo|kar|भेजो|भेज|करो|कर)";
    private static final String WA = "(?:whats\\s*app|व्हाट्सऐप|व्हाट्सएप|वॉट्सऐप|वॉट्सएप|वॉट्सअप|व्हाट्सअप|वाट्सअप)";
    private static final String OPEN = "(?:open|launch|khol(?:o|na)?|chala(?:o|na)?|खोल(?:ो|ना)?|चला(?:ओ|ना)?)";
    private static final String SEARCH = "(?:search(?:\\s+(?:for|karo|kar))?|find|dhundho|dhoondho|ढूंढो|ढूँढो|सर्च(?:\\s+करो)?|खोजो|चला(?:ओ|ना)?|play|chalao|dikhao|दिखाओ)";
    private static final String POST = "(?:pe|par|on|पे|पर|में|mein|me)(?![\\p{L}\\p{M}])";
    private static final String CALL_WORD = "(?:call|phone|कॉल|फोन|फ़ोन)";
    private static final String CALL_VERB = "(?:lagao|laga(?:na|o)?|karo|kar(?:na)?|लगाओ|लगाना|लगा|करो|करना|कर)";
    public static Command parse(String input) {
        String s = stripPolite(input == null ? "" : input);
        if (s.isEmpty()) return Command.of(UNKNOWN);
        String low = s.toLowerCase(Locale.ROOT);
        if (low.matches("(?iu)(?:yes|yeah|haan|han|ha|confirm|ok|okay|हाँ|हां|हा|ठीक\\s*है|करो|yes\\s+please)")) return Command.of(CONFIRM);
        if (low.matches("(?iu)(?:no|cancel|stop|nahi|nahin|mat\\s*karo|नहीं|नही|रद्द|मत\\s*करो)")) return Command.of(CANCEL);

        Matcher ai=find("^(?:ask\\s+ai|ai\\s+se\\s+puchho|ai\\s+se\\s+pucho|एआई\\s+से\\s+पूछो|एआई\\s+से\\s+पूछना)\\s*[:;,]?\\s*(.+)$",s);
        if(ai.matches())return Command.target(ASK_AI,clean(ai.group(1)));

        if(low.matches("(?iu)(?:show\\s+memory|memory|show\\s+preferences|delete\\s+memory|मेमोरी|यादें\\s+दिखाओ)"))return Command.of(MEMORY_VIEW);
        if(low.matches("(?iu)(?:daily\\s+briefing|briefing|notification\\s+summary|show\\s+notifications|नोटिफिकेशन\\s+समरी|आज\\s+की\\s+ब्रीफिंग)"))return Command.of(BRIEFING);
        if(low.matches("(?iu)(?:visual\\s+question|ask\\s+about\\s+(?:an?\\s+)?(?:image|photo|screenshot)|image\\s+q\\s*&\\s*a|फोटो\\s+समझाओ)"))return Command.of(VISUAL);
        if(low.matches("(?iu)(?:advanced\\s+settings|advanced\\s+features|assistant\\s+settings|wake\\s+word|bubble|एडवांस्ड\\s+सेटिंग)"))return Command.of(ADVANCED);
        if(low.matches("(?iu)(?:next\\s+step|agla\\s+step|अगला\\s+स्टेप)"))return Command.of(NEXT_PLAN);
        if(low.matches("(?iu)(?:cancel\\s+plan|stop\\s+plan|प्लान\\s+बंद)"))return Command.of(CANCEL_PLAN);
        Matcher lookup=find("^(?:recall|search\\s+memory|याद\\s+करो)\\s+(.+)$",s);
        if(lookup.matches())return Command.target(MEMORY_FIND,clean(lookup.group(1)));
        Matcher mem=find("^(?:remember|save\\s+preference|याद\\s+रखो)\\s*[:;,]?\\s*(.+)$",s);
        if(mem.matches())return Command.target(MEMORY_ADD,clean(mem.group(1)));
        // Message commands have precedence. Keep body verbatim and never parse it as another action.
        Matcher waMatch = find(WA, s); Matcher msgMatch = find(MSG, s);
        boolean hasMsg = msgMatch.find();
        boolean whatsapp = waMatch.find() && (!hasMsg || waMatch.start() < msgMatch.start());
        String normalized = s;
        if (whatsapp) normalized = s.replaceFirst("(?iu)" + WA + "(?:\\s+" + POST + ")?", "").trim();
        boolean explicitSms = find("(?iu)(?:sms|एसएमएस)", normalized).find();
        if (explicitSms) normalized = normalized.replaceFirst("(?iu)(?:sms|एसएमएस)(?:\\s+" + POST + ")?", "").trim();
        if (whatsapp || explicitSms || find(MSG, normalized).find()) {
            Command.Kind kind = whatsapp ? WHATSAPP : SMS;
            String[] patterns = {
                "^(.+?)\\s+" + CONTACT_TO + "\\s*" + MSG + "(?:\\s+" + SEND + ")?$",
                "^(.+?)\\s+" + CONTACT_TO + "\\s*(?:" + MSG + "\\s*)?" + SEND + "\\s*[,;:।-]*\\s*(.*)$",
                "^(?:send|draft|write|भेजो)\\s+(?:" + MSG + "\\s+)?(?:to\\s+)?(.+?)\\s*[:;,।-]\\s*(.+)$",
                "^(?:" + MSG + "\\s*)?(?:" + SEND + "\\s+)?(?:to\\s+)?(.+?)\\s+" + CONTACT_TO + "\\s*[:;,।-]*\\s*(.+)$",
                "^(?:" + MSG + ")\\s+(?:to\\s+)?(.+?)\\s*[:;,।-]\\s*(.*)$",
                "^(.+?)\\s+" + CONTACT_TO + "\\s*" + MSG + "\\s*[:;,।-]*\\s*(.*)$",
                "^(?:" + MSG + ")(?:\\s+" + SEND + ")?\\s+(?:to\\s+)?(.+?)\\s*[,;:।-]\\s*(.+)$",
                "^(?:send|draft|write)\\s+(?:" + MSG + "\\s+)?to\\s+(.+?)\\s+(.+)$"
            };
            for (String p : patterns) {
                Matcher m = find(p, normalized);
                if (m.matches()) return Command.message(kind, clean(m.group(1)), m.groupCount() >= 2 ? m.group(2) : "");
            }
            // "message Rahul" is not a body-less autonomous send; ask for the text in UI.
            Matcher bare = find("^(?:" + MSG + "|send)(?:\\s+to)?\\s+(.+)$", normalized);
            if (bare.matches()) return Command.message(kind, clean(bare.group(1)), "");
            if (whatsapp && find(OPEN, s).find()) return Command.target(LAUNCH_APP, "WhatsApp");
            return Command.of(UNKNOWN);
        }

        Matcher m;
        if(find("^(?:"+CALL_WORD+")\\s+"+OPEN+"$",s).matches())return Command.target(LAUNCH_APP,"Phone");
        m = find("^(.+?)\\s+" + CONTACT_TO + "\\s*" + CALL_WORD + "(?:\\s+" + CALL_VERB + ")?$", s);
        if (m.matches()) return Command.target(CALL, clean(m.group(1)));
        m = find("^" + CALL_WORD + "(?:\\s+" + CALL_VERB + ")?(?:\\s+to)?\\s+(.+?)(?:\\s+" + CALL_VERB + ")?$", s);
        if (m.matches()) return Command.target(CALL, clean(m.group(1)));
        m = find("^(.+?)\\s+" + CALL_WORD + "\\s+" + CALL_VERB + "$", s);
        if (m.matches()) return Command.target(CALL, clean(m.group(1)));

        m = find("^(?:youtube|you\\s*tube|यूट्यूब|यू\\s*ट्यूब)(?:\\s+" + POST + ")?\\s*(.*?)$", s);
        if (m.matches()) {
            String q = stripSearch(m.group(1));
            return Command.target(q.isEmpty() ? LAUNCH_APP : YOUTUBE, q.isEmpty() ? "YouTube" : q);
        }
        m = find("^(.+?)\\s+(?:youtube|यूट्यूब)(?:\\s+" + POST + ")?(?:\\s+" + SEARCH + ")?$", s);
        if (m.matches()) return Command.target(YOUTUBE, stripSearch(m.group(1)));

        m = find("^(?:google\\s+maps|maps?|map|गूगल\\s+मैप्स|मैप्स|मैप)(?:\\s+" + POST + ")?\\s*(.*?)$", s);
        if (m.matches()) { String q=stripSearch(m.group(1)); return Command.target(q.isEmpty()?LAUNCH_APP:MAPS,q.isEmpty()?"Maps":q); }
        m = find("^(?:navigate\\s+to|route\\s+to|direction(?:s)?\\s+to|rasta\\s+batao|रास्ता\\s+बताओ)\\s+(.+)$",s);
        if(m.matches()) return Command.target(MAPS, clean(m.group(1)));

        m = find("^(?:google|गूगल|browser|ब्राउज़र)(?:\\s+" + POST + ")?\\s*(.*?)$",s);
        if(m.matches()) { String q=stripSearch(m.group(1)); return Command.target(q.isEmpty()?LAUNCH_APP:WEB_SEARCH,q.isEmpty()?"Chrome":q); }
        m = find("^(?:" + SEARCH + ")\\s+(.+)$",s);
        if(m.matches()) return Command.target(WEB_SEARCH, clean(m.group(1)));

        if (find("(?iu)(?:alarm|अलार्म|remind(?:er)?|रिमाइंडर|याद\\s+दिलाओ)", s).find()) {
            m=find("(\\d{1,2})(?:[:.](\\d{1,2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.|morning|evening|subah|shaam|सुबह|शाम|रात)?",s);
            String ascii=digits(s); m=find("(\\d{1,2})(?:[:.](\\d{1,2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.|morning|evening|subah|shaam|सुबह|शाम|रात)?",ascii);
            if(m.find()){
                int hour=Integer.parseInt(m.group(1)), min=m.group(2)==null?0:Integer.parseInt(m.group(2));
                String mer=m.group(3)==null?"":m.group(3).toLowerCase(Locale.ROOT);
                // Also recognize a morning/evening word before the hour.
                if(mer.isEmpty()) { if(find("(?:subah|सुबह|morning)",ascii).find()) mer="am"; else if(find("(?:shaam|शाम|evening|रात)",ascii).find()) mer="pm"; }
                if(!mer.isEmpty() && (hour<1 || hour>12)) return Command.of(UNKNOWN);
                if(mer.matches("pm|p\\.m\\.|evening|shaam|शाम|रात") && hour<12) hour+=12;
                if(mer.matches("am|a\\.m\\.|morning|subah|सुबह") && hour==12) hour=0;
                if(hour>=0&&hour<=23&&min>=0&&min<60) return Command.numeric(ALARM,hour,min,"JARVIS reminder");
                return Command.of(UNKNOWN);
            }
            if(find(OPEN,s).find()) return Command.target(LAUNCH_APP,"Clock");
            return Command.of(UNKNOWN);
        }
        if (find("(?iu)(?:timer|टाइमर|countdown)",s).find()){
            m=find("(\\d{1,4})\\s*(seconds?|secs?|सेकंड|मिनट|minutes?|mins?|hours?|hrs?|घंटे|घंटा)?",digits(s));
            if(m.find()){int num=Integer.parseInt(m.group(1));String unit=m.group(2)==null?"minutes":m.group(2).toLowerCase(Locale.ROOT);
                long seconds=(long)num*(unit.matches("seconds?|secs?|सेकंड")?1:unit.matches("hours?|hrs?|घंटे|घंटा")?3600:60);
                if(seconds>=1&&seconds<=86400) return Command.numeric(TIMER,(int)seconds,-1,"JARVIS timer");
            }
            return Command.of(UNKNOWN);
        }
        if(find("(?iu)(?:flashlight|flash\\s*light|torch|टॉर्च|फ्लैशलाइट|फ्लैश)",s).find()){
            if(find("(?iu)(?:off|band|बंद|बन्द)",s).find()) return Command.numeric(FLASHLIGHT,0,-1,"");
            if(find("(?iu)(?:on|chalu|चालू|turn\\s+on|जलाओ)",s).find()) return Command.numeric(FLASHLIGHT,1,-1,"");
            return Command.of(UNKNOWN);
        }
        if(find("(?iu)(?:volume|आवाज|आवाज़|वॉल्यूम|वाल्यूम)",s).find()){
            m=find("(\\d{1,3})\\s*(?:%|percent|प्रतिशत)?",digits(s)); if(m.find()){int p=Integer.parseInt(m.group(1)); if(p<=100) return Command.numeric(VOLUME,p,-1,""); return Command.of(UNKNOWN);}
            if(find("(?iu)(?:mute|म्यूट|silent|zero)",s).find()) return Command.numeric(VOLUME,0,-1,"");
            if(find("(?iu)(?:up|increase|badh|बढ़|बढ)",s).find()) return Command.numeric(VOLUME,-2,-1,"");
            if(find("(?iu)(?:down|decrease|kam|कम)",s).find()) return Command.numeric(VOLUME,-3,-1,"");
            return Command.of(UNKNOWN);
        }
        if(find("(?iu)(?:camera|कैमरा)",s).find()&&find(OPEN+"|photo|फोटो",s).find()) return Command.of(CAMERA);
        m=find("^(?:calendar|कैलेंडर)(?:\\s+"+POST+")?\\s*(?:add|event|जोड़ो|एड)?\\s*(.*)$",s);
        if(m.matches()){String title=stripSearch(m.group(1));return Command.target(title.isEmpty()?LAUNCH_APP:CALENDAR,title.isEmpty()?"Calendar":title);}
        m=find("^(?:add|create|schedule)\\s+(?:calendar\\s+)?(?:event|meeting)\\s*[:;,]?\\s*(.*)$",s);
        if(m.matches()) return Command.target(CALENDAR,clean(m.group(1)));
        m=find("^(?:note|save\\s+note|नोट|लिखो)\\s*[:;,]?\\s*(.+)$",s);
        if(m.matches()) return Command.target(NOTE,clean(m.group(1)));
        if(low.matches("(?iu)(?:notes|show\\s+notes|नोट्स|नोट\\s+दिखाओ)")) return Command.of(NOTES);
        if(low.matches("(?iu).*(?:what\\s+time|time\\s+kya|kitne\\s+baje|कितने\\s+बजे|समय\\s+क्या|टाइम\\s+क्या).*")) return Command.of(TIME);
        if(low.matches("(?iu).*(?:what\\s+date|today'?s\\s+date|aaj\\s+ki\\s+date|आज\\s+की\\s+तारीख|क्या\\s+तारीख).*")) return Command.of(DATE);

        String setting=null;
        if(find("(?iu)(?:wifi|wi-fi|वाईफाई|वाई\\s*फाई)",s).find()) setting="wifi";
        else if(find("(?iu)(?:bluetooth|ब्लूटूथ)",s).find()) setting="bluetooth";
        else if(find("(?iu)(?:airplane|flight\\s+mode|एयरप्लेन|फ्लाइट\\s+मोड)",s).find()) setting="airplane";
        else if(find("(?iu)(?:display|brightness|डिस्प्ले|ब्राइटनेस)",s).find()) setting="display";
        else if(find("(?iu)(?:battery|बैटरी)",s).find()) setting="battery";
        else if(find("(?iu)(?:mobile\\s+data|network|इंटरनेट|मोबाइल\\s+डेटा)",s).find()) setting="network";
        else if(find("(?iu)(?:sound\\s+settings|notification\\s+settings|नोटिफिकेशन)",s).find()) setting="sound";
        else if(find("(?iu)(?:settings|सेटिंग्स|सेटिंग)",s).find()) setting="general";
        if(setting!=null) return Command.target(SETTINGS,setting);
        m=find("^"+OPEN+"\\s+(.+)$",s); if(m.matches())return Command.target(LAUNCH_APP,clean(m.group(1)));
        m=find("^(.+?)\\s+"+OPEN+"$",s);if(m.matches())return Command.target(LAUNCH_APP,clean(m.group(1)));
        if(low.matches("(?iu)(?:help|commands|what can you do|मदद|क्या कर सकते हो)")) return Command.of(HELP);
        return Command.of(UNKNOWN);
    }
    private static String stripSearch(String value){
        String t=clean(value);
        t=t.replaceFirst("(?iu)^"+SEARCH+"\\s+","");
        t=t.replaceFirst("(?iu)\\s+(?:ka|ki|ke|का|की|के)\\s+(?:video|वीडियो)\\s+"+SEARCH+"$","");
        t=t.replaceFirst("(?iu)\\s+"+SEARCH+"$","");
        t=t.replaceFirst("(?iu)^"+OPEN+"$","");
        return clean(t);
    }
    private static String digits(String text) {
        StringBuilder b=new StringBuilder();
        for(char c:text.toCharArray()){int n=Character.digit(c,10);b.append(n<0?c:(char)('0'+n));}
        return b.toString();
    }
}
