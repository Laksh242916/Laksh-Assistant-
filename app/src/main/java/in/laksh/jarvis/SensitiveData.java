package in.laksh.jarvis;
import java.util.regex.Pattern;

/** Defense in depth. Does not claim reliable recognition of all secret-bearing content. */
public final class SensitiveData {
    private static final Pattern CREDENTIAL=Pattern.compile("(?iu)(?:\\b(?:otp|one[ -]?time(?:\\s+(?:code|password))?|password|passcode|passphrase|cvv|cvc|security\\s+code|verification\\s+code|upi\\s+pin|atm\\s+pin|bank\\s+pin|2fa|mfa|api\\s+key|secret\\s+key|recovery\\s+code|backup\\s+code)\\b|पासवर्ड|ओटीपी|पिन\\s*कोड|सुरक्षा\\s*कोड|वेरिफिकेशन\\s*कोड)");
    private static final Pattern FINANCE=Pattern.compile("(?iu)(?:\\b(?:pay(?:ment)?|checkout|purchase|billing|bank|credit\\s+card|debit\\s+card|upi|wallet|netbanking|sign\\s*in|log\\s*in|log\\s*out|account\\s+settings|verify\\s+identity|identity\\s+verification|authentication|subscribe|membership|transfer money|send money)\\b|भुगतान|पैसे\\s*भेज|बैंक|साइन\\s*इन|लॉग\\s*इन|सत्यापन)");
    private static final Pattern KEY=Pattern.compile("(?i)(?:sk-[a-z0-9_\\-]{12,}|gh[pousr]_[a-z0-9]{12,}|-----BEGIN [A-Z ]*PRIVATE KEY-----|bearer\\s+[a-z0-9_.\\-]{16,})");
    private static final Pattern LONG_NUMBER=Pattern.compile("(?<!\\d)(?:\\d[ -]?){13,19}(?!\\d)");
    public static boolean hasCredential(String text){return text!=null&&(CREDENTIAL.matcher(text).find()||KEY.matcher(text).find()||LONG_NUMBER.matcher(text).find());}
    public static boolean unsafeScreenLabel(String text){return text!=null&&(hasCredential(text)||FINANCE.matcher(text).find());}
    public static boolean safeForCloud(String text){
        if(text==null||text.isEmpty()||hasCredential(text))return false;
        return !Pattern.compile("(?iu)(?:read|show|extract|collect|send|share|copy)\\s+(?:my\\s+|the\\s+)?(?:screen|notification(?:s)?|contacts?|messages?|inbox|credentials?)").matcher(text).find();
    }
    public static boolean safeExternalMessage(String text){
        return text!=null&&!hasCredential(text)&&!text.matches("(?s).*\\b[0-9]{4,8}\\b.*");
        // Bare 4–8-digit codes are blocked conservatively in external drafts.
    }
}
