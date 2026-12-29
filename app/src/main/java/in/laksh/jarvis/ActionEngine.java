package in.laksh.jarvis;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.camera2.*;
import android.media.AudioManager;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.MediaStore;
import android.provider.Settings;
import java.text.DateFormat;
import java.util.*;
import static in.laksh.jarvis.Command.Kind.*;

/** Auditable action dispatcher. Every handler maps a typed command to an Android API. */
public final class ActionEngine {
    interface Handler { void run(Command cmd); }
    private final MainActivity host;
    private final EnumMap<Command.Kind,Handler> registry=new EnumMap<>(Command.Kind.class);
    ActionEngine(MainActivity host){
        this.host=host;
        registry.put(CALL,this::contactAction);
        registry.put(WHATSAPP,this::contactAction);
        registry.put(SMS,this::contactAction);
        registry.put(YOUTUBE,this::youtube);
        registry.put(MAPS,this::maps);
        registry.put(WEB_SEARCH,this::search);
        registry.put(LAUNCH_APP,c->launchApp(c.target));
        registry.put(ALARM,this::alarm);
        registry.put(TIMER,this::timer);
        registry.put(SETTINGS,this::settings);
        registry.put(FLASHLIGHT,this::torch);
        registry.put(VOLUME,this::volume);
        registry.put(CAMERA,c->launch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),"Opening camera. Take the photo yourself."));
        registry.put(CALENDAR,this::calendar);
        registry.put(NOTE,c->host.saveNote(c.target));
        registry.put(NOTES,c->host.showNotes());
        registry.put(TIME,c->host.say("It is "+DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date())+"."));
        registry.put(DATE,c->host.say("Today is "+DateFormat.getDateInstance(DateFormat.FULL).format(new Date())+"."));
        registry.put(HELP,c->host.showHelp());
        registry.put(ASK_AI,c->host.askAi(c.target));
        registry.put(MEMORY_ADD,c->host.savePreference(c.target));
        registry.put(MEMORY_VIEW,c->host.showMemory());
        registry.put(MEMORY_FIND,c->host.findMemory(c.target));
        registry.put(NEXT_PLAN,c->host.runPlanNext());
        registry.put(CANCEL_PLAN,c->host.cancelPlan());
        registry.put(BRIEFING,c->host.showBriefing());
        registry.put(VISUAL,c->host.chooseVisual());
        registry.put(ADVANCED,c->host.showAdvanced());
    }
    public void dispatch(Command command){
        Handler h=registry.get(command.kind);
        if(h==null){host.say("I didn't recognise that action. Try a specific command or tap Examples.");return;}
        try{h.run(command);}catch(Exception e){host.say("This action could not be completed on your device. "+e.getClass().getSimpleName()+".");}
    }
    private boolean launch(Intent i,String message){
        try{host.startActivity(i); host.say(message); return true;}
        catch(ActivityNotFoundException|SecurityException e){host.say("No compatible app or permission available for this action.");return false;}
    }
    private void contactAction(Command c){
        if(SensitiveData.hasCredential(c.target)||((c.kind==WHATSAPP||c.kind==SMS)&&!c.body.isEmpty()&&!SensitiveData.safeExternalMessage(c.body))){
            host.say("Credential or verification-code content is blocked. No external action was opened.");return;
        }
        if(c.target.isEmpty()){host.say("Tell me the exact contact name or number.");return;}
        if((c.kind==WHATSAPP||c.kind==SMS)&&c.body.isEmpty()){host.askMessage(c);return;}
        Runnable lookup=()->{
            List<ContactResolver.Contact> matches;
            try{matches=ContactResolver.search(host,c.target);}catch(SecurityException ex){host.say("Contacts access is unavailable. Type a phone number instead.");return;}
            if(matches.isEmpty()){host.say("No exact or close contact match for "+c.target+". Try the saved name or type the number.");return;}
            if(matches.size()==1){reviewContact(c,matches.get(0));return;}
            ArrayList<String> labels=new ArrayList<>();
            int max=Math.min(matches.size(),10);
            for(int i=0;i<max;i++){ContactResolver.Contact x=matches.get(i);labels.add(x.name+" • "+x.label+" • "+x.number);}
            host.choose("Choose the right contact",labels,index->reviewContact(c,matches.get(index)));
        };
        if(ContactResolver.isPhoneNumber(c.target)) lookup.run();
        else host.ensurePermission(Manifest.permission.READ_CONTACTS,"To find this person, allow contact access. No contacts are sent by JARVIS.",lookup,()->host.say("Contact access denied. You can type a number instead."));
    }
    private void reviewContact(Command c,ContactResolver.Contact person){
        String displayed=person.name+" ("+person.number+")";
        if(c.kind==CALL){
            host.confirm("Call "+displayed+"?",()->{
                Runnable direct=()->launch(new Intent(Intent.ACTION_CALL,Uri.fromParts("tel",person.number,null)),"Phone app opened the confirmed call.");
                Runnable dial=()->launch(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",person.number,null)),"Number ready in dialer. Tap Call.");
                host.ensurePermission(Manifest.permission.CALL_PHONE,"Allow direct calls only after you confirm. Otherwise the dialer can be opened.",direct,dial);
            });
        }else if(c.kind==WHATSAPP){
            String intl=ContactResolver.international(person);
            if(intl.isEmpty()){host.say("WhatsApp needs an international number. Use the number with its +country code.");return;}
            host.confirm("WhatsApp draft to "+displayed+"\n\n"+c.body+"\n\nOpen draft? Tap Send in WhatsApp after checking.",()->{
                Uri uri=new Uri.Builder().scheme("https").authority("wa.me").appendPath(intl).appendQueryParameter("text",c.body).build();
                String pkg=installed("com.whatsapp")?"com.whatsapp":installed("com.whatsapp.w4b")?"com.whatsapp.w4b":null;
                if(pkg==null){host.say("WhatsApp is not installed. No message sent.");return;}
                Intent i=new Intent(Intent.ACTION_VIEW,uri).setPackage(pkg);
                if(!launch(i,"WhatsApp draft opened. Check recipient and tap Send; JARVIS has not sent it."))host.say("WhatsApp could not open the draft. No message sent.");
            });
        }else{
            host.confirm("SMS draft to "+displayed+"\n\n"+c.body+"\n\nOpen draft? Tap Send in Messages.",()->{
                Intent i=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",person.number,null)).putExtra("sms_body",c.body);
                launch(i,"SMS draft opened. JARVIS has not sent it.");
            });
        }
    }
    private boolean installed(String pkg){
        try{host.getPackageManager().getPackageInfo(pkg,0);return true;}catch(PackageManager.NameNotFoundException e){return false;}
    }
    private void youtube(Command c){
        if(c.target.isEmpty()){launchApp("YouTube");return;}
        Uri uri=new Uri.Builder().scheme("https").authority("www.youtube.com").appendPath("results").appendQueryParameter("search_query",c.target).build();
        Intent i=new Intent(Intent.ACTION_VIEW,uri);
        if(installed("com.google.android.youtube"))i.setPackage("com.google.android.youtube");
        launch(i,"Opening YouTube results for "+c.target+". Choose the video to play.");
    }
    private void maps(Command c){
        Uri uri=Uri.parse("geo:0,0?q="+Uri.encode(c.target));
        Intent i=new Intent(Intent.ACTION_VIEW,uri);
        try{host.startActivity(i);host.say("Opening map results for "+c.target);}
        catch(ActivityNotFoundException|SecurityException e){
            Uri fallback=new Uri.Builder().scheme("https").authority("www.google.com").path("/maps/search/").appendQueryParameter("api","1").appendQueryParameter("query",c.target).build();
            launch(new Intent(Intent.ACTION_VIEW,fallback),"Opening browser map results.");
        }
    }
    private void search(Command c){
        Uri uri=new Uri.Builder().scheme("https").authority("www.google.com").appendPath("search").appendQueryParameter("q",c.target).build();
        launch(new Intent(Intent.ACTION_VIEW,uri),"Opening search for "+c.target+".");
    }
    private void alarm(Command c){
        Intent i=new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,c.value).putExtra(AlarmClock.EXTRA_MINUTES,c.minute)
            .putExtra(AlarmClock.EXTRA_MESSAGE,c.body).putExtra(AlarmClock.EXTRA_SKIP_UI,false);
        launch(i,String.format(Locale.US,"Review alarm at %02d:%02d in your Clock app.",c.value,c.minute));
    }
    private void timer(Command c){
        Intent i=new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,c.value).putExtra(AlarmClock.EXTRA_MESSAGE,c.body)
            .putExtra(AlarmClock.EXTRA_SKIP_UI,false);
        launch(i,"Review "+c.value+" second timer in your Clock app.");
    }
    private void settings(Command c){
        String action;
        switch(c.target){
            case "wifi": action=Settings.ACTION_WIFI_SETTINGS;break;
            case "bluetooth": action=Settings.ACTION_BLUETOOTH_SETTINGS;break;
            case "airplane": action=Settings.ACTION_AIRPLANE_MODE_SETTINGS;break;
            case "display": action=Settings.ACTION_DISPLAY_SETTINGS;break;
            case "battery": action=Settings.ACTION_BATTERY_SAVER_SETTINGS;break;
            case "network": action=Settings.ACTION_WIRELESS_SETTINGS;break;
            case "sound": action=Settings.ACTION_SOUND_SETTINGS;break;
            default: action=Settings.ACTION_SETTINGS;
        }
        launch(new Intent(action),"Opening "+c.target+" settings. Android leaves the actual switch to you.");
    }
    private void torch(Command c){
        host.ensurePermission(Manifest.permission.CAMERA,"Allow camera access only for the flashlight.",()->{
            try{
                CameraManager cm=(CameraManager)host.getSystemService(Context.CAMERA_SERVICE);
                if(cm==null)throw new IllegalStateException();
                for(String id:cm.getCameraIdList()){
                    CameraCharacteristics cc=cm.getCameraCharacteristics(id);
                    if(Boolean.TRUE.equals(cc.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){
                        cm.setTorchMode(id,c.value==1);host.say(c.value==1?"Flashlight on.":"Flashlight off.");return;
                    }
                }
                host.say("No flashlight is available.");
            }catch(Exception ex){host.say("Flashlight was unavailable, possibly because another app is using the camera.");}
        },()->host.say("Camera permission denied. You can use the system flashlight shortcut."));
    }
    private void volume(Command c){
        AudioManager am=(AudioManager)host.getSystemService(Context.AUDIO_SERVICE);
        if(am==null){host.say("Volume control unavailable.");return;}
        try{
            int max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            if(c.value==-2) am.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_RAISE,AudioManager.FLAG_SHOW_UI);
            else if(c.value==-3) am.adjustStreamVolume(AudioManager.STREAM_MUSIC,AudioManager.ADJUST_LOWER,AudioManager.FLAG_SHOW_UI);
            else am.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(max*c.value/100f),AudioManager.FLAG_SHOW_UI);
            int pct=max==0?0:Math.round(am.getStreamVolume(AudioManager.STREAM_MUSIC)*100f/max);
            host.say("Media volume is now "+pct+" percent.");
        } catch(SecurityException e){host.say("This device blocked changing volume.");}
    }
    private void calendar(Command c){
        if(c.target.isEmpty()){host.say("Say calendar and an event title.");return;}
        Intent i=new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,c.target);
        launch(i,"Opening calendar draft. Check the date, time and title, then save it.");
    }
    private static String appAlias(String q){
        String n=ContactResolver.norm(q);
        String[][] aliases={{"व्हाट्सऐप","whatsapp"},{"व्हाट्सएप","whatsapp"},{"वॉट्सऐप","whatsapp"},{"वॉट्सअप","whatsapp"},{"वाट्सअप","whatsapp"},{"यूट्यूब","youtube"},{"यू ट्यूब","youtube"},{"क्रोम","chrome"},{"इंस्टाग्राम","instagram"},{"मैप्स","maps"},{"कैलेंडर","calendar"},{"कैमरा","camera"},{"फोन","phone"},{"कॉन्टैक्ट","contacts"},{"घड़ी","clock"},{"गैलरी","gallery"},{"फोटो","photos"},{"कैमरा ऐप","camera"},{"गूगल मैप्स","maps"}};
        for(String[] a:aliases)if(n.equals(a[0]))return a[1];
        return n.replaceAll("(?iu)\\s+(?:app|ऐप)$","");
    }
    private void launchApp(String target){
        String q=appAlias(target);
        if(q.equals("camera")){launch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),"Opening camera.");return;}
        Intent filter=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> all=host.getPackageManager().queryIntentActivities(filter,0);
        List<ResolveInfo> possible=new ArrayList<>();int top=0;
        for(ResolveInfo x:all){
            String pkg=x.activityInfo.packageName;if(pkg.equals(host.getPackageName()))continue;
            String label=appAlias(x.loadLabel(host.getPackageManager()).toString());
            int score=label.equals(q)?100:label.startsWith(q+" ")?90:label.contains(q)&&q.length()>2?60:0;
            if(score<=0)continue;
            if(score>top){possible.clear();top=score;}if(score==top)possible.add(x);
        }
        if(possible.isEmpty()){host.say("I couldn't find "+target+" among visible installed apps. Try its exact name.");return;}
        if(possible.size()==1){launchResolved(possible.get(0));return;}
        ArrayList<String> labels=new ArrayList<>();for(ResolveInfo r:possible)labels.add(r.loadLabel(host.getPackageManager())+" ("+r.activityInfo.packageName+")");
        host.choose("Which app?",labels,index->launchResolved(possible.get(index)));
    }
    private void launchResolved(ResolveInfo r){
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName,r.activityInfo.name);
        launch(i,"Opening "+r.loadLabel(host.getPackageManager())+".");
    }
}
