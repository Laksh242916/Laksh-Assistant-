package in.laksh.jarvis;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.Manifest;
import android.content.pm.PackageManager;
import java.util.Calendar;

/** Optional inexact daily nudge. No notification inspection or network while scheduled. */
public final class BriefingReceiver extends BroadcastReceiver {
    private static final String DAILY="in.laksh.jarvis.DAILY_BRIEFING";
    private static final int RC=701;
    private static PendingIntent alarm(Context c){
        return PendingIntent.getBroadcast(c,RC,new Intent(c,BriefingReceiver.class).setAction(DAILY),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c,int hour,int minute){
        Calendar cal=Calendar.getInstance();cal.set(Calendar.HOUR_OF_DAY,hour);cal.set(Calendar.MINUTE,minute);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);
        if(cal.getTimeInMillis()<=System.currentTimeMillis())cal.add(Calendar.DAY_OF_YEAR,1);
        c.getSharedPreferences("jarvis_local",Context.MODE_PRIVATE).edit().putBoolean("briefing_enabled",true).putInt("briefing_hour",hour).putInt("briefing_min",minute).apply();
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am!=null)am.setInexactRepeating(AlarmManager.RTC_WAKEUP,cal.getTimeInMillis(),AlarmManager.INTERVAL_DAY,alarm(c));
    }
    static void cancel(Context c){
        c.getSharedPreferences("jarvis_local",Context.MODE_PRIVATE).edit().putBoolean("briefing_enabled",false).apply();
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am!=null)am.cancel(alarm(c));
    }
    @Override public void onReceive(Context c,Intent i){
        SharedPreferences p=c.getSharedPreferences("jarvis_local",Context.MODE_PRIVATE);
        if(!p.getBoolean("briefing_enabled",false))return;
        if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())){schedule(c,p.getInt("briefing_hour",8),p.getInt("briefing_min",0));return;}
        if(!DAILY.equals(i.getAction()))return;
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm==null)return;
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("briefing","Daily briefing",NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent launch=PendingIntent.getActivity(c,702,new Intent(c,MainActivity.class).setAction("in.laksh.jarvis.OPEN_BRIEFING"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"briefing"):new Notification.Builder(c);
        nm.notify(RC,b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("JARVIS daily briefing").setContentText("Tap to see your local briefing.").setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(launch).setAutoCancel(true).build());
    }
}
