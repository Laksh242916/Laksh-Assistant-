package in.laksh.jarvis;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;

/** An opt-in local overlay. No event capture, screenshot API, gesture injection, hidden execution or cloud access. */
public final class SafeScreenService extends AccessibilityService {
    private static volatile SafeScreenService instance;
    private WindowManager wm;
    private View overlay;
    private Handler ui=new Handler(Looper.getMainLooper());
    private boolean stopped=false;
    private static final int BG=0xff101d2c,CYAN=0xff47dce9,FG=0xffedf4fb;
    public static boolean ready(){return instance!=null;}
    public static void refresh(){SafeScreenService s=instance;if(s!=null)s.ui.post(s::showBubbleIfEnabled);}
    @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;wm=(WindowManager)getSystemService(WINDOW_SERVICE);showBubbleIfEnabled();}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){/* Deliberately ignore every event. No surveillance. */}
    @Override public void onInterrupt(){removeOverlay();}
    @Override public void onDestroy(){stopped=true;if(instance==this)instance=null;removeOverlay();super.onDestroy();}
    private boolean enabled(){return getSharedPreferences("jarvis_local",MODE_PRIVATE).getBoolean("bubble_enabled",false);}
    private boolean locked(){KeyguardManager k=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);return k!=null&&k.isDeviceLocked();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int r){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(r));d.setStroke(dp(1),CYAN);return d;}
    private void removeOverlay(){if(overlay!=null&&wm!=null){try{wm.removeView(overlay);}catch(Exception ignored){}overlay=null;}}
    private void attach(View v,int width){
        removeOverlay();if(!enabled()||stopped||locked()||wm==null)return;
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        p.gravity=Gravity.TOP|Gravity.END;p.x=dp(10);p.y=dp(95);
        try{wm.addView(v,p);overlay=v;}catch(Exception ignored){}
    }
    private Button action(String label,Runnable run){
        Button b=new Button(this);b.setText(label);b.setTextColor(FG);b.setAllCaps(false);b.setTextSize(13);b.setBackground(shape(BG,10));b.setPadding(dp(10),dp(7),dp(10),dp(7));b.setOnClickListener(v->run.run());return b;
    }
    private void showBubbleIfEnabled(){
        if(!enabled()||locked()){removeOverlay();return;}
        Button b=action("J",this::showMenu);b.setTextColor(CYAN);b.setTextSize(22);b.setContentDescription("JARVIS screen controls");attach(b,dp(56));
    }
    private LinearLayout panel(String title){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(10),dp(10),dp(10),dp(10));box.setBackground(shape(BG,14));
        TextView t=new TextView(this);t.setText(title);t.setTextColor(CYAN);t.setTextSize(15);box.addView(t);return box;
    }
    private void row(LinearLayout box,Button b){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(5);box.addView(b,p);}
    private void showMenu(){
        if(locked()){removeOverlay();return;}
        LinearLayout box=panel("JARVIS • local screen");
        row(box,action("Open assistant",()->{removeOverlay();Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);startActivity(i);ui.postDelayed(this::showBubbleIfEnabled,600);}));
        row(box,action("Read supported screen",()->runOnScreen("read")));
        row(box,action("Choose safe tap",()->runOnScreen("tap")));
        row(box,action("Scroll down",()->runOnScreen("down")));
        row(box,action("Scroll up",()->runOnScreen("up")));
        row(box,action("Hide bubble",()->{getSharedPreferences("jarvis_local",MODE_PRIVATE).edit().putBoolean("bubble_enabled",false).apply();removeOverlay();}));
        row(box,action("Close",this::showBubbleIfEnabled));attach(box,dp(246));
    }
    private void showText(String message){
        if(locked())return;
        LinearLayout box=panel("Local preview • not sent");
        TextView t=new TextView(this);t.setText(message);t.setTextColor(FG);t.setTextSize(13);t.setPadding(dp(4),dp(6),dp(4),dp(6));
        ScrollView sc=new ScrollView(this);sc.addView(t);box.addView(sc,new LinearLayout.LayoutParams(-1,dp(230)));
        row(box,action("Dismiss",this::showBubbleIfEnabled));attach(box,dp(300));
    }
    private static String label(AccessibilityNodeInfo n){
        CharSequence x=n.getText(),y=n.getContentDescription();
        return x!=null&&!x.toString().trim().isEmpty()?x.toString().trim():y==null?"":y.toString().trim();
    }
    private static final class Snapshot {
        String pkg;
        boolean denied=false;
        ArrayList<String> text=new ArrayList<>(),tappable=new ArrayList<>();
        ArrayList<AccessibilityNodeInfo> nodes=new ArrayList<>();
    }
    private Snapshot snapshot(){
        Snapshot result=new Snapshot();
        if(locked()||!enabled()){result.denied=true;return result;}
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null){result.denied=true;return result;}
        result.pkg=root.getPackageName()==null?"":root.getPackageName().toString();
        if(!SafeScreenPolicy.allowedApp(result.pkg)){result.denied=true;return result;}
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();queue.add(root);int inspected=0;
        LinkedHashSet<String> words=new LinkedHashSet<>(), taps=new LinkedHashSet<>();
        while(!queue.isEmpty()){
            AccessibilityNodeInfo n=queue.removeFirst();
            if(++inspected>350){result.denied=true;break;} // fail closed rather than omit unchecked nodes
            if(n.getPackageName()!=null&&!result.pkg.equals(n.getPackageName().toString())){result.denied=true;break;}
            if(n.isPassword()||SensitiveData.unsafeScreenLabel(label(n))||SensitiveData.unsafeScreenLabel(n.getContentDescription()==null?"":n.getContentDescription().toString())){result.denied=true;break;}
            if(n.isVisibleToUser()){
                result.nodes.add(n);String text=label(n);
                // Editable text fields can hold user data; never include their value or tap them.
                if(!n.isEditable()&&!text.isEmpty()&&text.length()<=180)words.add(text);
                if(!n.isEditable()&&n.isClickable()&&SafeScreenPolicy.allowedTap(result.pkg,text))taps.add(text);
            }
            for(int j=0;j<n.getChildCount();j++){AccessibilityNodeInfo child=n.getChild(j);if(child!=null)queue.addLast(child);}
        }
        if(result.denied){result.nodes.clear();result.text.clear();result.tappable.clear();return result;}
        result.text.addAll(words);result.tappable.addAll(taps);return result;
    }
    private void runOnScreen(String kind){
        removeOverlay();
        ui.postDelayed(()->{
            Snapshot s=snapshot();
            if(s.denied){showText("Screen blocked or unavailable. Supported apps are YouTube, Calculator and Wikipedia; authentication, payment, credential, private/unknown screens and locked device are denied.");return;}
            if(kind.equals("read")){
                StringBuilder out=new StringBuilder("Visible labels only:\n");int count=0;
                for(String t:s.text){if(++count>35)break;out.append(t).append("\n");}showText(out.toString());return;
            }
            if(kind.equals("tap")){
                if(s.tappable.isEmpty()){showText("No permitted, unambiguous tap label on this screen.");return;}
                LinearLayout box=panel("Tap one visible safe control");
                ScrollView sc=new ScrollView(this);LinearLayout rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);
                for(String label:s.tappable){row(rows,action(label,()->tapFresh(s.pkg,label)));}
                sc.addView(rows);box.addView(sc,new LinearLayout.LayoutParams(-1,dp(Math.min(260,s.tappable.size()*48))));
                row(box,action("Cancel",this::showBubbleIfEnabled));attach(box,dp(270));return;
            }
            int action=kind.equals("down")?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
            ArrayList<AccessibilityNodeInfo> choices=new ArrayList<>();
            for(AccessibilityNodeInfo n:s.nodes)if(n.isScrollable()&&(n.getActions()&action)!=0)choices.add(n);
            if(choices.size()!=1){showText("No single safe scroll area found. Scroll manually if several areas exist.");return;}
            boolean ok=choices.get(0).performAction(action);
            if(ok)showBubbleIfEnabled();else showText("The app declined scrolling.");
        },220);
    }
    private void tapFresh(String expectedPackage,String expectedLabel){
        removeOverlay();
        ui.postDelayed(()->{
            Snapshot s=snapshot();if(s.denied||!expectedPackage.equals(s.pkg)){showText("Screen changed or became sensitive; tap cancelled.");return;}
            ArrayList<AccessibilityNodeInfo> candidates=new ArrayList<>();
            for(AccessibilityNodeInfo n:s.nodes)if(n.isClickable()&&!n.isEditable()&&label(n).equals(expectedLabel)&&SafeScreenPolicy.allowedTap(s.pkg,expectedLabel))candidates.add(n);
            if(candidates.size()!=1){showText("Control changed or is ambiguous. Nothing tapped.");return;}
            boolean ok=candidates.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK);
            if(ok)showBubbleIfEnabled();else showText("The app declined the tap.");
        },220);
    }
}
