package in.laksh.jarvis;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Read-only local contact lookup; ambiguity is returned, never resolved by a hidden default. */
public final class ContactResolver {
    public static final class Contact {
        public final String name, number, normalized, label;
        public final int score;
        Contact(String name,String number,String normalized,String label,int score){
            this.name=name; this.number=number; this.normalized=normalized; this.label=label; this.score=score;
        }
    }
    static String norm(String input) {
        if(input==null)return "";
        return Normalizer.normalize(input.trim().toLowerCase(Locale.ROOT),Normalizer.Form.NFKC)
            .replaceAll("[^\\p{L}\\p{M}\\p{N}]+"," ").trim();
    }
    static String alias(String s) {
        s=norm(s);
        s=s.replaceAll("(?iu)\\s+(?:bhai|bhaiya|bhiya|sir|ji|भाई|भैया|जी)$","");
        String[][] map={{"राहुल","rahul"},{"पापा","papa"},{"मम्मी","mummy"},{"मम्मा","mummy"},{"माँ","mummy"}};
        for(String[] a:map)if(s.equals(a[0]))return a[1];
        return s;
    }
    static int score(String query,String display){
        String q=norm(query), n=norm(display);
        if(q.isEmpty()||n.isEmpty())return 0;
        if(n.equals(q))return 100;
        String aq=alias(q),an=alias(n);
        if(aq.equals(an)&&!aq.isEmpty()) return 96;
        if(n.startsWith(q+" ")||an.startsWith(aq+" "))return 85;
        if(Arrays.asList(n.split(" ")).contains(q)||Arrays.asList(an.split(" ")).contains(aq))return 80;
        if(q.length()>=3&&n.startsWith(q))return 65;
        return 0;
    }
    static boolean isPhoneNumber(String q){
        if(q==null || !q.trim().matches("[+0-9() .-]+"))return false;
        int digits=q.replaceAll("\\D","").length();
        return digits>=7&&digits<=15;
    }
    public static List<Contact> search(Context context,String query) {
        if(isPhoneNumber(query))return Collections.singletonList(new Contact("Entered number",query,query,"",100));
        ContentResolver cr=context.getContentResolver();
        String[] projection={ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,ContactsContract.CommonDataKinds.Phone.LABEL};
        List<Contact> results=new ArrayList<>();
        try(Cursor cursor=cr.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,projection,null,null,null)){
            if(cursor!=null)while(cursor.moveToNext()){
                String name=cursor.getString(0), number=cursor.getString(1), normalized=cursor.getString(2);
                int score=score(query,name);
                if(score<1||!isPhoneNumber(number))continue;
                String label=ContactsContract.CommonDataKinds.Phone.getTypeLabel(context.getResources(),cursor.getInt(3),cursor.getString(4)).toString();
                results.add(new Contact(name,number,normalized,label,score));
            }
        }
        results.sort((a,b)->Integer.compare(b.score,a.score));
        Map<String,Contact> unique=new LinkedHashMap<>();
        if(!results.isEmpty()){
            int top=results.get(0).score;
            for(Contact c:results){
                if(c.score<top-15)continue;
                String key=norm(c.name)+"|"+c.number.replaceAll("\\D","");
                if(!unique.containsKey(key))unique.put(key,c);
            }
        }
        return new ArrayList<>(unique.values());
    }
    /** Only Indian local mobile numbers get the +91 default; explicit international numbers remain intact. */
    public static String international(Contact contact){
        String candidate=contact.normalized!=null&&contact.normalized.startsWith("+")?contact.normalized:contact.number;
        String digits=candidate.replaceAll("\\D","");
        if(candidate.trim().startsWith("+")&&digits.length()>=8&&digits.length()<=15)return digits;
        if(digits.matches("91[6-9][0-9]{9}"))return digits;
        if(digits.matches("0[6-9][0-9]{9}"))return "91"+digits.substring(1);
        if(digits.matches("[6-9][0-9]{9}"))return "91"+digits;
        return "";
    }
}
