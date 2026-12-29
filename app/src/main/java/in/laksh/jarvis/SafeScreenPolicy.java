package in.laksh.jarvis;
import java.util.*;
import java.util.regex.Pattern;

/** Narrowly scoped screen policy. No user or model can extend the allowlist at runtime. */
public final class SafeScreenPolicy {
    private static final Set<String> APPS=new HashSet<>(Arrays.asList("com.google.android.youtube","com.google.android.calculator","com.android.calculator2","org.wikipedia"));
    private static final Set<String> TAPS=new HashSet<>(Arrays.asList("search","search youtube","play","pause","next","previous","close","back","show more","show less","expand","collapse","clear","delete","equals","plus","minus","multiply","divide","decimal point","percent","0","1","2","3","4","5","6","7","8","9","=","+","-","×","÷",".","ac","c"));
    public static boolean allowedApp(String pkg){return pkg!=null&&APPS.contains(pkg);}
    public static boolean safeLabel(String text){return text!=null&&!SensitiveData.unsafeScreenLabel(text);}
    public static boolean allowedTap(String pkg,String label){
        if(!allowedApp(pkg)||!safeLabel(label))return false;
        String s=label.trim().toLowerCase(Locale.ROOT);
        if(s.matches("(?iu)(?:सर्च|खोज|चलाएं|चलाएँ|रोकें|अगला|पिछला|बंद|वापस|और दिखाएं|और दिखाएँ)"))return true;
        if(!TAPS.contains(s))return false;
        boolean calc=pkg.equals("com.google.android.calculator")||pkg.equals("com.android.calculator2");
        if(s.matches("[0-9=+\\-×÷.]|ac|c|equals|plus|minus|multiply|divide|decimal point|percent|clear|delete"))return calc;
        return true;
    }
}
