package in.laksh.jarvis;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.*;

/** Opt-in, on-demand counts only; does not inspect notification extras, titles or text. */
public final class BriefingListener extends NotificationListenerService {
    private static volatile BriefingListener connected;
    public static boolean ready(){return connected!=null;}
    @Override public void onListenerConnected(){connected=this;}
    @Override public void onListenerDisconnected(){if(connected==this)connected=null;}
    @Override public void onDestroy(){if(connected==this)connected=null;super.onDestroy();}
    // Intentionally no onNotificationPosted/Removed recording; never collect a history.
    public static String summary(){
        BriefingListener s=connected;
        if(s==null)return "Notification access is off or unavailable. Enable it only if you want local counts.";
        try{
            StatusBarNotification[] active=s.getActiveNotifications();
            if(active==null)return "No notification counts available.";
            TreeMap<String,Integer> counts=new TreeMap<>();int total=0;
            for(StatusBarNotification n:active){
                if(n==null||n.getPackageName().equals(s.getPackageName())||n.isOngoing())continue;
                String pkg=n.getPackageName(), label;
                try{label=s.getPackageManager().getApplicationLabel(s.getPackageManager().getApplicationInfo(pkg,0)).toString();}
                catch(Exception e){label="Other apps";}
                // App names only; never retrieve Notification.getNotification() or extras.
                counts.put(label,counts.getOrDefault(label,0)+1);total++;
            }
            StringBuilder out=new StringBuilder("Active notifications: "+total+" (not necessarily unread).");
            ArrayList<Map.Entry<String,Integer>> arr=new ArrayList<>(counts.entrySet());arr.sort((a,b)->Integer.compare(b.getValue(),a.getValue()));
            for(int i=0;i<Math.min(arr.size(),10);i++)out.append("\n").append(arr.get(i).getKey()).append(": ").append(arr.get(i).getValue());
            if(arr.size()>10)out.append("\nOther apps: ").append(arr.size()-10);
            return out.toString();
        }catch(SecurityException ex){return "Android denied notification access.";}
    }
}
