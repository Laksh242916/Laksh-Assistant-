package in.laksh.jarvis;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Bitmap;
import android.net.Uri;
import android.provider.MediaStore;
import org.json.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;
import java.util.regex.*;
import static in.laksh.jarvis.Command.Kind.*;

/** Local voice assistant UI. No app-side cloud account, no accessibility service or hidden action. */
public final class MainActivity extends Activity {
    private static final int BG=Color.rgb(10,17,29), PANEL=Color.rgb(18,30,47), PANEL2=Color.rgb(22,41,59),
        CYAN=Color.rgb(71,220,233), TEXT=Color.rgb(237,244,251), DIM=Color.rgb(155,176,194), GREEN=Color.rgb(109,235,175), RED=Color.rgb(255,150,153);
    private static final int PERMISSION=101, ROLE=102, SPEECH_FALLBACK=103, PICK_IMAGE=104, TAKE_IMAGE=105;
    private LinearLayout root,messages,review;
    private ScrollView scroll;
    private EditText input;
    private TextView status,mic;
    private Button language, aiButton;
    private boolean speaking=true,ttsReady=false,listening=false,destroyed=false;
    private String speechLanguage="en-IN";
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private ActionEngine engine;
    private Runnable permissionYes,permissionNo,pendingConfirm;
    private boolean permissionInFlight;
    private String aiEndpoint="", aiToken="",aiProfile="default";
    private boolean aiBusy=false;
    private java.util.concurrent.ExecutorService aiWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private Command pendingMessage;
    private IntConsumer pendingChoice;
    private int choiceCount;
    private Handler ui=new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private MemoryStore memory;
    private boolean foreground=false,contextAllowed=false,wakeArmed=false;
    private long wakeDeadline;
    private SpeechRecognizer wakeRecognizer;
    private final ArrayList<JSONObject> aiHistory=new ArrayList<>();
    private final ArrayDeque<Command> planQueue=new ArrayDeque<>();


    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("jarvis_local",MODE_PRIVATE);
        memory=new MemoryStore(this);
        speechLanguage=prefs.getString("language","en-IN");
        speaking=prefs.getBoolean("speaking",true);
        aiEndpoint=prefs.getString("ai_endpoint","");
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        createUI();
        engine=new ActionEngine(this);
        tts=new TextToSpeech(this,result->{
            if(destroyed)return;
            ttsReady=result==TextToSpeech.SUCCESS;
            if(ttsReady){setTtsLanguage();}
        });
        bubble("JARVIS","Ready. Speak or type a command. I’ll ask before placing calls or opening message drafts.","",false);
        if(Intent.ACTION_ASSIST.equals(getIntent().getAction()))ui.postDelayed(this::startVoice,350);
        if("in.laksh.jarvis.OPEN_BRIEFING".equals(getIntent().getAction()))ui.postDelayed(this::showBriefing,300);
    }

    @Override public void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        setIntent(intent);
        if(Intent.ACTION_ASSIST.equals(intent.getAction()))ui.postDelayed(this::startVoice,250);
        if("in.laksh.jarvis.OPEN_BRIEFING".equals(intent.getAction()))ui.postDelayed(this::showBriefing,250);
    }

    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable rounded(int fill,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));
        if(stroke!=0)d.setStroke(dp(1),stroke);return d;
    }
    private TextView label(String text,int color,int size,boolean bold){
        TextView v=new TextView(this);v.setText(text);v.setTextColor(color);v.setTextSize(size);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return v;
    }
    private Button button(String text,int bg,int color){
        Button b=new Button(this);b.setText(text);b.setTextColor(color);b.setTextSize(13);b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setBackground(rounded(bg,Color.rgb(42,62,82),12));
        b.setMinHeight(dp(42));b.setPadding(dp(8),dp(8),dp(8),dp(8));return b;
    }
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void margin(View v,int top,int bottom){
        LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)v.getLayoutParams();p.topMargin=dp(top);p.bottomMargin=dp(bottom);v.setLayoutParams(p);
    }
    private void createUI(){
        root=vertical();root.setPadding(dp(16),dp(10),dp(16),dp(8));root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int top=insets.getSystemWindowInsetTop(), bottom=insets.getSystemWindowInsetBottom();
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bar=insets.getInsets(WindowInsets.Type.systemBars());top=bar.top;bottom=Math.max(bar.bottom,insets.getInsets(WindowInsets.Type.ime()).bottom);}
            v.setPadding(dp(16),top+dp(10),dp(16),bottom+dp(8));return insets;
        });
        LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.HORIZONTAL);head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv=new ImageView(this);iv.setImageResource(getResources().getIdentifier("ic_launcher","drawable",getPackageName()));
        head.addView(iv,new LinearLayout.LayoutParams(dp(56),dp(56)));
        LinearLayout title=vertical();TextView h=label("J A R V I S",CYAN,24,true),sub=label("PERSONAL ASSISTANT • V0.3",DIM,11,true);
        title.addView(h);title.addView(sub);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button help=button("Examples",PANEL,TEXT);head.addView(help,new LinearLayout.LayoutParams(dp(88),dp(42)));help.setOnClickListener(v->showHelp());
        root.addView(head,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout control=new LinearLayout(this);control.setOrientation(LinearLayout.HORIZONTAL);control.setGravity(Gravity.CENTER_VERTICAL);
        Button role=button("Set as assistant",PANEL,TEXT);control.addView(role,new LinearLayout.LayoutParams(0,dp(42),1));
        role.setOnClickListener(v->requestAssistantRole());
        language=button(speechLanguage.equals("hi-IN")?"Hindi":"Hinglish",PANEL,CYAN);
        LinearLayout.LayoutParams langp=new LinearLayout.LayoutParams(dp(85),dp(42));langp.leftMargin=dp(6);control.addView(language,langp);
        language.setOnClickListener(v->{speechLanguage=speechLanguage.equals("hi-IN")?"en-IN":"hi-IN";prefs.edit().putString("language",speechLanguage).apply();language.setText(speechLanguage.equals("hi-IN")?"Hindi":"Hinglish");setTtsLanguage();say("Recognition language changed.");});
        Switch speaker=new Switch(this);speaker.setText("Voice");speaker.setTextColor(DIM);speaker.setTextSize(11);speaker.setChecked(speaking);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,-2);sp.leftMargin=dp(8);control.addView(speaker,sp);
        speaker.setOnCheckedChangeListener((b,checked)->{speaking=checked;prefs.edit().putBoolean("speaking",checked).apply();if(!checked&&tts!=null)tts.stop();});
        root.addView(control,new LinearLayout.LayoutParams(-1,-2));margin(control,10,10);
        LinearLayout advancedRow=new LinearLayout(this);
        aiButton=button("AI Q&A • OFF",PANEL,DIM);advancedRow.addView(aiButton,new LinearLayout.LayoutParams(0,dp(40),1));aiButton.setOnClickListener(v->configureAI());
        Button adv=button("Advanced",PANEL2,CYAN);LinearLayout.LayoutParams advp=new LinearLayout.LayoutParams(0,dp(40),1);advp.leftMargin=dp(7);advancedRow.addView(adv,advp);adv.setOnClickListener(v->showAdvanced());
        root.addView(advancedRow,new LinearLayout.LayoutParams(-1,dp(40)));margin(advancedRow,0,7);

        status=label("●  READY  •  LOCAL ACTIONS",GREEN,11,true);root.addView(status);margin(status,0,7);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);
        messages=vertical();messages.setPadding(0,dp(3),0,dp(6));scroll.addView(messages,new ScrollView.LayoutParams(-1,-2));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        review=vertical();review.setVisibility(View.GONE);review.setBackground(rounded(PANEL,Color.rgb(53,107,124),14));review.setPadding(dp(12),dp(10),dp(12),dp(10));root.addView(review,new LinearLayout.LayoutParams(-1,-2));margin(review,6,6);
        LinearLayout compose=new LinearLayout(this);compose.setOrientation(LinearLayout.HORIZONTAL);compose.setGravity(Gravity.CENTER_VERTICAL);
        input=new EditText(this);input.setHint("Type a command…");input.setHintTextColor(DIM);input.setTextColor(TEXT);input.setTextSize(16);
        input.setBackground(rounded(PANEL,Color.rgb(43,66,87),14));input.setPadding(dp(12),dp(12),dp(12),dp(12));input.setSingleLine(false);input.setMaxLines(3);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEND){submitInput();return true;}return false;});
        compose.addView(input,new LinearLayout.LayoutParams(0,-2,1));
        Button send=button("Run",PANEL2,CYAN);LinearLayout.LayoutParams sr=new LinearLayout.LayoutParams(dp(64),dp(52));sr.leftMargin=dp(7);compose.addView(send,sr);send.setOnClickListener(v->submitInput());
        root.addView(compose,new LinearLayout.LayoutParams(-1,-2));margin(compose,2,8);
        mic=label("●   TAP TO SPEAK",BG,17,true);mic.setGravity(Gravity.CENTER);mic.setBackground(rounded(CYAN,0,30));mic.setContentDescription("Tap to speak a voice command");mic.setClickable(true);mic.setFocusable(true);
        root.addView(mic,new LinearLayout.LayoutParams(-1,dp(58)));mic.setOnClickListener(v->{if(wakeArmed)stopWakeMode();else if(listening)stopVoice();else startVoice();});
        TextView foot=label("Local controls • opt-in cloud and screen access",DIM,10,false);foot.setGravity(Gravity.CENTER);root.addView(foot);margin(foot,7,1);
        setContentView(root);root.requestApplyInsets();
    }

    private void bubble(String who,String text,String caption,boolean user){
        if(destroyed)return;
        LinearLayout box=vertical();box.setBackground(rounded(user?PANEL2:PANEL,Color.rgb(37,57,76),14));
        box.setPadding(dp(12),dp(9),dp(12),dp(11));
        box.addView(label(who,user?GREEN:CYAN,11,true));TextView content=label(text,TEXT,15,false);content.setTextIsSelectable(true);box.addView(content);margin(content,4,0);
        if(!caption.isEmpty())box.addView(label(caption,DIM,10,false));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(7);p.leftMargin=user?dp(22):0;p.rightMargin=user?0:dp(12);messages.addView(box,p);
        while(messages.getChildCount()>36)messages.removeViewAt(0);
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    void say(String text){
        bubble("JARVIS",text,"",false);
        speak(text);
        status.setText("●  READY  •  LOCAL ACTIONS");status.setTextColor(GREEN);
    }
    private void speak(String text){
        if(speaking&&ttsReady&&tts!=null&&!listening){tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"jarvis-"+System.currentTimeMillis());}
    }
    private void setTtsLanguage(){
        if(ttsReady&&tts!=null){int r=tts.setLanguage(Locale.forLanguageTag(speechLanguage));if(r<TextToSpeech.LANG_AVAILABLE)tts.setLanguage(Locale.ENGLISH);}
    }
    private void submitInput(){
        String s=input.getText().toString().trim();if(s.isEmpty())return;
        input.setText("");((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
        accept(s);
    }
    private boolean deviceLocked(){
        KeyguardManager k=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        return k!=null&&k.isDeviceLocked();
    }
    private void accept(String text){
        if(destroyed)return;
        if(deviceLocked()){say("Unlock your phone before running commands.");return;}
        if(tts!=null)tts.stop();
        if(SensitiveData.hasCredential(text)){say("Credential or verification-code wording was blocked; it was not retained or sent.");return;}
        bubble("YOU",text,"",true);
        Command cmd=CommandParser.parse(text);
        if(pendingConfirm!=null){
            if(cmd.kind==CONFIRM){runConfirmation();return;}
            if(cmd.kind==CANCEL){clearReview();say("Cancelled. Nothing was sent or called.");return;}
            say("A confirmation is pending. Say confirm or cancel, or use the buttons.");return;
        }
        if(pendingChoice!=null){
            if(cmd.kind==CANCEL){clearReview();say("Cancelled.");return;}
            int option=choiceNumber(text);
            if(option>=1&&option<=choiceCount){selectChoice(option-1);return;}
            say("Choose an option number or say cancel.");return;
        }
        if(pendingMessage!=null){
            if(cmd.kind==CANCEL){clearReview();say("Draft cancelled.");return;}
            Command old=pendingMessage;clearReview();
            engine.dispatch(Command.message(old.kind,old.target,text));return;
        }
        if(cmd.kind==CONFIRM||cmd.kind==CANCEL){say("There is no pending action.");return;}
        if(LocalPlan.requested(text)){reviewPlan(text);return;}
        if(cmd.kind==UNKNOWN && !aiToken.isEmpty() && SensitiveData.safeForCloud(text)){
            confirm("Send this question to your configured cloud AI?\n\n"+text,()->askAi(text));
            return;
        }
        engine.dispatch(cmd);
    }
    private void reviewPlan(String text){
        if(!planQueue.isEmpty()){say("A plan is already queued. Say next step or cancel plan first.");return;}
        List<Command> plan=LocalPlan.parse(text);
        if(plan.isEmpty()){say("Plan rejected. Use 2–5 supported commands, prefixed with Plan: and separated by semicolons. Every step must be supported and non-sensitive.");return;}
        StringBuilder preview=new StringBuilder("Review "+plan.size()+" steps:\n");
        for(int i=0;i<plan.size();i++)preview.append(i+1).append(". ").append(ActionProposal.describe(plan.get(i))).append("\n");
        preview.append("Volume/time/date steps may run together once approved. Other steps run one at a time; contact calls and drafts still require their own confirmation.");
        confirm(preview.toString(),()->{planQueue.addAll(plan);runPlanNext();});
    }
    void runPlanNext(){
        if(planQueue.isEmpty()){say("No steps remain.");return;}
        if(!foreground||pendingConfirm!=null||pendingChoice!=null||pendingMessage!=null||permissionInFlight){say("Finish the current review and return to JARVIS first.");return;}
        Command first=planQueue.removeFirst();
        engine.dispatch(first);
        if(LocalPlan.autoLowRisk(first))while(!planQueue.isEmpty()&&LocalPlan.autoLowRisk(planQueue.peekFirst())&&foreground)engine.dispatch(planQueue.removeFirst());
        if(!planQueue.isEmpty())bubble("PLAN",planQueue.size()+" step(s) remain. Return and say next step, or cancel plan.","No hidden background steps.",false);
        else bubble("PLAN","Plan queue dispatched. Confirm any pending phone review in its own prompt.","",false);
    }
    void cancelPlan(){int n=planQueue.size();planQueue.clear();say(n>0?"Cancelled remaining "+n+" plan steps.":"No queued plan.");}

    void askMessage(Command c){
        clearReview();pendingMessage=c;
        review.setVisibility(View.VISIBLE);review.addView(label("What message should I draft for "+c.target+"?",TEXT,15,true));
        Button cancel=button("Cancel draft",PANEL,RED);review.addView(cancel,new LinearLayout.LayoutParams(-1,-2));cancel.setOnClickListener(v->{clearReview();say("Draft cancelled.");});
        bubble("JARVIS","Speak or type the message now. I’ll show a review before opening the messaging app.","",false);speak("What message should I draft?");status.setText("●  WAITING FOR MESSAGE");
    }
    void confirm(String detail,Runnable action){
        clearReview();pendingConfirm=action;
        review.setVisibility(View.VISIBLE);review.addView(label("CONFIRM ACTION",CYAN,11,true));
        TextView text=label(detail,TEXT,15,false);review.addView(text);margin(text,5,8);
        LinearLayout row=new LinearLayout(this);Button yes=button("Confirm",CYAN,BG),no=button("Cancel",PANEL,RED);
        row.addView(yes,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.leftMargin=dp(8);row.addView(no,np);
        review.addView(row);yes.setOnClickListener(v->runConfirmation());no.setOnClickListener(v->{clearReview();say("Cancelled. Nothing was sent or called.");});
        status.setText("●  CONFIRMATION REQUIRED");status.setTextColor(CYAN);speak("Review the action on screen. Say confirm or cancel.");
    }
    private void runConfirmation(){
        Runnable r=pendingConfirm;clearReview();
        if(r!=null){if(deviceLocked()){say("Unlock the device and repeat that command.");return;}try{r.run();}catch(Exception e){say("The requested action could not be completed.");}}
    }
    void choose(String prompt,List<String> options,IntConsumer selected){
        clearReview();pendingChoice=selected;choiceCount=options.size();review.setVisibility(View.VISIBLE);
        review.addView(label(prompt,CYAN,14,true));
        ScrollView optionScroll=new ScrollView(this);LinearLayout rows=vertical();
        for(int i=0;i<options.size();i++){
            final int index=i;Button b=button((i+1)+". "+options.get(i),PANEL2,TEXT);rows.addView(b,new LinearLayout.LayoutParams(-1,-2));margin(b,3,0);
            b.setOnClickListener(v->selectChoice(index));
        }
        optionScroll.addView(rows);review.addView(optionScroll,new LinearLayout.LayoutParams(-1,dp(Math.min(200,options.size()*49))));
        Button cancel=button("Cancel",PANEL,RED);review.addView(cancel,new LinearLayout.LayoutParams(-1,-2));cancel.setOnClickListener(v->{clearReview();say("Cancelled.");});
        status.setText("●  CHOOSE AN OPTION");status.setTextColor(CYAN);speak("Choose the option on screen or say the option number.");
    }
    private void selectChoice(int index){
        IntConsumer c=pendingChoice;clearReview();if(c!=null)c.accept(index);
    }
    private int choiceNumber(String s){
        String lower=s.toLowerCase(Locale.ROOT).trim();
        StringBuilder ascii=new StringBuilder();for(char c:lower.toCharArray()){int d=Character.digit(c,10);ascii.append(d<0?c:(char)('0'+d));}
        Matcher m=Pattern.compile("(?iu)^(?:option\\s+|number\\s+|ऑप्शन\\s+|नंबर\\s+)?(\\d{1,2})$").matcher(ascii);
        if(m.find())return Integer.parseInt(m.group(1));
        String cleaned=lower.replaceFirst("(?iu)^(?:option|number|ऑप्शन|नंबर)\\s+","");
        String[] names={"one","two","three","four","five","six","seven","eight","nine","ten"};
        String[] hi={"ek","do","teen","char","paanch","chhe","saat","aath","nau","das"};
        String[] dev={"एक","दो","तीन","चार","पांच","छह","सात","आठ","नौ","दस"};
        for(int i=0;i<names.length;i++)if(cleaned.equals(names[i])||cleaned.equals(hi[i])||cleaned.equals(dev[i]))return i+1;
        return -1;
    }
    private void clearReview(){
        pendingConfirm=null;pendingChoice=null;pendingMessage=null;choiceCount=0;
        review.removeAllViews();review.setVisibility(View.GONE);
        status.setText("●  READY  •  LOCAL ACTIONS");status.setTextColor(GREEN);
    }

    void ensurePermission(String permission,String explanation,Runnable granted,Runnable denied){
        if(checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED){granted.run();return;}
        if(permissionInFlight){say("Another permission request is pending.");return;}
        permissionInFlight=true;permissionYes=granted;permissionNo=denied;
        bubble("JARVIS",explanation,"Android will ask you directly.",false);
        requestPermissions(new String[]{permission},PERMISSION);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request!=PERMISSION)return;
        Runnable next=grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED?permissionYes:permissionNo;
        permissionYes=null;permissionNo=null;permissionInFlight=false;
        if(next!=null&&!destroyed)next.run();
    }
    private Intent speechIntent(){
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,speechLanguage).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,4).putExtra(RecognizerIntent.EXTRA_PROMPT,"Speak a JARVIS command");
    }
    private void startVoice(){
        if(destroyed||listening||permissionInFlight)return;
        if(deviceLocked()){say("Unlock your phone to start a voice command.");return;}
        ensurePermission(Manifest.permission.RECORD_AUDIO,"Allow the microphone for voice commands. Microphone is active only after you tap Speak or launch the selected assistant.",this::listen,()->say("Microphone access denied. Type commands instead."));
    }
    private void listen(){
        if(tts!=null)tts.stop();
        if(!SpeechRecognizer.isRecognitionAvailable(this)){fallbackRecognition();return;}
        try{
            if(recognizer!=null)recognizer.destroy();
            recognizer=SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){listening=true;mic.setText("■   LISTENING • TAP TO STOP");status.setText("●  LISTENING");status.setTextColor(CYAN);}
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float rms){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){status.setText("●  PROCESSING SPEECH");}
                public void onError(int error){endListening();if(error==SpeechRecognizer.ERROR_CLIENT||error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){say("I didn't catch that. Tap Speak and try again.");}else if(error==SpeechRecognizer.ERROR_RECOGNIZER_BUSY){say("The recognizer is busy. Try again.");}else{say("Speech recognition unavailable right now. Try typing or changing the recognition language.");}}
                public void onResults(Bundle b){endListening();ArrayList<String> values=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(values!=null&&!values.isEmpty())accept(values.get(0));else say("No speech result. Try again.");}
                public void onPartialResults(Bundle b){ArrayList<String> list=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(list!=null&&!list.isEmpty()){String t=list.get(0);status.setText(t.length()>55?t.substring(0,55)+"…":t);}}
                public void onEvent(int ev,Bundle b){}
            });
            listening=true;mic.setText("■   STARTING MICROPHONE");recognizer.startListening(speechIntent());
        }catch(Exception e){endListening();fallbackRecognition();}
    }
    private void fallbackRecognition(){
        try{startActivityForResult(speechIntent(),SPEECH_FALLBACK);}
        catch(ActivityNotFoundException e){say("No system speech recognizer is installed. Type a command.");}
    }
    private void stopVoice(){if(recognizer!=null)recognizer.stopListening();status.setText("●  PROCESSING SPEECH");}
    private void endListening(){listening=false;mic.setText("●   TAP TO SPEAK");status.setText("●  READY  •  LOCAL ACTIONS");status.setTextColor(GREEN);}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK_IMAGE&&result==RESULT_OK&&data!=null&&data.getData()!=null){selectedUri(data.getData());return;}
        if(request==TAKE_IMAGE&&result==RESULT_OK&&data!=null&&data.getExtras()!=null){Object image=data.getExtras().get("data");if(image instanceof Bitmap)reviewVisual((Bitmap)image);return;}
        if(request==SPEECH_FALLBACK&&result==RESULT_OK&&data!=null){ArrayList<String> list=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(list!=null&&!list.isEmpty())accept(list.get(0));}
        if(request==ROLE)say(result==RESULT_OK?"Assistant role accepted. Try your phone’s assistant shortcut.":"Assistant role unchanged. You can still use the app.");
    }
    private void requestAssistantRole(){
        if(Build.VERSION.SDK_INT>=29){
            try{
                RoleManager rm=(RoleManager)getSystemService(ROLE_SERVICE);
                if(rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)){
                    if(rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)){say("JARVIS is already the selected assistant. Use your phone’s assistant shortcut.");return;}
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),ROLE);return;
                }
            }catch(Exception ignored){}
        }
        try{startActivity(new Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS));say("Look for Digital assistant app or Assist app and select JARVIS if available.");}
        catch(ActivityNotFoundException ex){say("Open Android Settings → Apps → Default apps → Digital assistant app, if your phone supports it.");}
    }

    private void configureAI(){
        LinearLayout fields=vertical();fields.setPadding(dp(18),dp(5),dp(18),dp(5));
        TextView desc=label("Optional cloud Q&A. Enter the HTTPS URL of YOUR backend and the backend access token. Never paste an OpenAI API key here. Questions may be billed by that backend.",TEXT,14,false);
        fields.addView(desc);
        EditText endpoint=new EditText(this);endpoint.setHint("https://your-server/api/ask");endpoint.setSingleLine(true);endpoint.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);endpoint.setText(aiEndpoint);fields.addView(endpoint);
        EditText token=new EditText(this);token.setHint("Backend access token");token.setSingleLine(true);token.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);fields.addView(token);
        Spinner profiles=new Spinner(this);profiles.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Server default","Fast profile","Smart profile"}));profiles.setSelection(aiProfile.equals("fast")?1:aiProfile.equals("smart")?2:0);fields.addView(profiles);
        CheckBox contextBox=new CheckBox(this);contextBox.setText("Include up to 6 recent AI text messages (optional, this session only)");contextBox.setChecked(contextAllowed);fields.addView(contextBox);
        new AlertDialog.Builder(this).setTitle("AI connection").setView(fields)
            .setNegativeButton("Cancel",null).setNeutralButton("Disable",(d,w)->{
                aiToken=""; contextAllowed=false;aiHistory.clear();aiButton.setText("AI Q&A • OFF"); say("Cloud AI disabled. Session context cleared. Native actions still work.");
            }).setPositiveButton("Enable",(d,w)->{
                String ep=endpoint.getText().toString().trim(),key=token.getText().toString().trim();
                if(!AIClient.validEndpoint(ep)||key.length()<20||key.length()>256||key.startsWith("sk-")||key.matches(".*\\s.*")){
                    say("Use a valid HTTPS backend URL and its access token (not an OpenAI API key). AI remains unchanged.");return;
                }
                aiEndpoint=ep; aiToken=key; aiProfile=profiles.getSelectedItemPosition()==1?"fast":profiles.getSelectedItemPosition()==2?"smart":"default";contextAllowed=contextBox.isChecked();aiHistory.clear();prefs.edit().putString("ai_endpoint",ep).apply();
                aiButton.setText("AI Q&A • ENABLED");
                say("AI connection configured for this session. Say ask AI followed by your question. The remote service has not been tested yet.");
            }).show();
    }
    void askAi(String question){sendAi(question,null);}
    private void sendAi(String question,String image){
        if(aiToken.isEmpty()||!AIClient.validEndpoint(aiEndpoint)){say("Cloud AI is off. Tap AI Q&A to configure your own backend. Phone commands work without it.");return;}
        if(question==null||question.trim().isEmpty()||question.length()>1500||!SensitiveData.safeForCloud(question)){
            say("Question is empty, too long or contains credential/private-data wording. Nothing sent to AI.");return;
        }
        if(aiBusy){say("An AI answer is already pending. Try again when it finishes.");return;}
        aiBusy=true;String ep=aiEndpoint,token=aiToken,profile=aiProfile;JSONArray ctx=new JSONArray();
        if(contextAllowed&&image==null)for(JSONObject item:aiHistory)ctx.put(item);
        status.setText("●  AI ANSWER PENDING");status.setTextColor(CYAN);
        bubble("JARVIS","Asking your configured AI backend…",image!=null?"Reviewed image and question only.":contextAllowed?"Your question and optional recent AI chat only.":"Only this question is sent.",false);
        aiWorker.execute(()->{
            AIClient.Result reply=null;
            try{reply=AIClient.ask(ep,token,question,ctx,image,profile);}catch(Exception ignored){}
            final AIClient.Result result=reply;
            ui.post(()->{
                aiBusy=false;if(destroyed||!aiToken.equals(token))return;
                if(result==null){say("The AI backend didn't return an answer. Check URL, token, network and server limits. Native actions still work.");return;}
                if(!result.answer.isEmpty())say(result.answer);
                if(contextAllowed&&image==null&&result.proposal==null&&SensitiveData.safeForCloud(question)&&SensitiveData.safeForCloud(result.answer)){
                    addHistory("user",question);addHistory("assistant",result.answer);
                }
                if(result.proposal!=null){
                    if(!foreground||pendingConfirm!=null||pendingMessage!=null||pendingChoice!=null){say("AI suggested an action, but a different action is active or the app is not visible. No phone action was executed.");return;}
                    confirm("AI proposes the following local action:\n\n"+ActionProposal.describe(result.proposal)+"\n\nReview and confirm. No action has been run.",()->engine.dispatch(result.proposal));
                }
            });
        });
    }
    private void addHistory(String role,String text){
        try{aiHistory.add(new JSONObject().put("role",role).put("text",text.length()>1000?text.substring(0,1000):text));while(aiHistory.size()>6)aiHistory.remove(0);}catch(JSONException ignored){}
    }

    void showAdvanced(){
        String[] labels={"Wake phrase (foreground / on-device)","Enable or hide screen bubble","Notification count access","Daily briefing schedule","Local preference memory","Ask about selected image","Clear AI session context"};
        new AlertDialog.Builder(this).setTitle("Advanced • optional features").setItems(labels,(d,w)->{
            switch(w){case 0:armWake();break;case 1:configureBubble();break;case 2:configureNotifications();break;case 3:configureBriefing();break;case 4:showMemory();break;case 5:chooseVisual();break;case 6:aiHistory.clear();say("AI session context cleared.");break;}
        }).setNegativeButton("Close",null).show();
    }
    private void configureBubble(){
        if(prefs.getBoolean("bubble_enabled",false)&&SafeScreenService.ready()){
            new AlertDialog.Builder(this).setTitle("Screen bubble").setMessage("Hide the bubble now? To revoke screen capability entirely, turn off JARVIS in Android Accessibility settings.")
                .setNegativeButton("Cancel",null).setNeutralButton("Android settings",(d,w)->openSetting(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                .setPositiveButton("Hide",(d,w)->{prefs.edit().putBoolean("bubble_enabled",false).apply();SafeScreenService.refresh();say("Screen bubble hidden.");}).show();return;
        }
        new AlertDialog.Builder(this).setTitle("Enable local screen bubble?")
            .setMessage("Android Accessibility can expose screen information. JARVIS intentionally ignores all background events and uses visible read, tap and scroll only after a bubble button is tapped, in YouTube, Calculator or Wikipedia. Login, payments, credential fields, private/unknown screens and locked device are blocked. No screen content is sent to AI. You can disable this in Android Settings.")
            .setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->{prefs.edit().putBoolean("bubble_enabled",true).apply();if(SafeScreenService.ready())SafeScreenService.refresh();else openSetting(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);}).show();
    }
    private void openSetting(String action){try{startActivity(new Intent(action));}catch(ActivityNotFoundException ex){say("Open the corresponding Android Settings manually.");}}
    private void configureNotifications(){
        new AlertDialog.Builder(this).setTitle("Notification counts only")
            .setMessage("Optional system notification access. JARVIS never reads notification titles, bodies, OTPs or extras and never sends notifications to AI. It counts currently active notifications by app only when you open a briefing. Android may grant broader capabilities than used here. Revocable anytime.")
            .setNegativeButton("Cancel",null).setPositiveButton("Open settings",(d,w)->openSetting(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)).show();
    }
    void showBriefing(){
        int noteCount=0;try{String notes=readNotes();if(!notes.trim().isEmpty())noteCount=notes.trim().split("\\n").length;}catch(Exception ignored){}
        int count=0;try{count=memory.count();}catch(Exception ignored){}
        String brief=java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL).format(new Date())+"\nLocal notes: "+noteCount+"\nSaved preferences: "+count+"\n\n"+BriefingListener.summary();
        bubble("LOCAL BRIEFING",brief,"No notification contents or cloud AI.",false);speak("Your local briefing is ready on screen.");
    }
    private void configureBriefing(){
        if(prefs.getBoolean("briefing_enabled",false)){
            new AlertDialog.Builder(this).setTitle("Daily briefing")
                .setMessage(String.format(Locale.US,"Scheduled around %02d:%02d daily. Android can delay inexact reminders.",prefs.getInt("briefing_hour",8),prefs.getInt("briefing_min",0)))
                .setNegativeButton("Close",null).setNeutralButton("Disable",(d,w)->{BriefingReceiver.cancel(this);say("Daily briefing schedule cancelled.");})
                .setPositiveButton("Change time",(d,w)->pickBriefingTime()).show();
        }else pickBriefingTime();
    }
    private void pickBriefingTime(){
        new TimePickerDialog(this,(view,h,m)->{
            Runnable enabled=()->{BriefingReceiver.schedule(this,h,m);say(String.format(Locale.US,"Daily local briefing reminder scheduled around %02d:%02d. No notification content is inspected in the background.",h,m));};
            if(Build.VERSION.SDK_INT>=33)ensurePermission(Manifest.permission.POST_NOTIFICATIONS,"Allow notifications only to receive your daily briefing reminder.",enabled,()->say("Notification permission denied. No new daily briefing was scheduled."));
            else enabled.run();
        },prefs.getInt("briefing_hour",8),prefs.getInt("briefing_min",0),true).show();
    }
    void savePreference(String details){
        if(SensitiveData.hasCredential(details)){say("Credential-like wording cannot be saved to memory.");return;}
        String[] parts=details.split("\\s*(?:=|:)\\s*",2);
        String key=parts.length==2?parts[0]:"Preference "+new java.text.SimpleDateFormat("dd MMM HH:mm:ss",Locale.getDefault()).format(new Date());
        String value=parts.length==2?parts[1]:details;
        if(memory.put(key,value))say("Preference saved locally. Open memory to view or delete it. It is not sent to AI.");
        else say("Preference rejected: check length and avoid credentials.");
    }
    void findMemory(String query){
        if(query.isEmpty()||SensitiveData.hasCredential(query)){say("Enter a non-sensitive preference search.");return;}
        List<MemoryStore.Entry> rows;try{rows=memory.find(query);}catch(Exception ex){say("Memory storage unavailable.");return;}if(rows.isEmpty()){say("No matching preference in local memory.");return;}
        StringBuilder b=new StringBuilder();for(MemoryStore.Entry e:rows)b.append(e.key).append(": ").append(e.value).append("\n");
        bubble("LOCAL MEMORY",b.toString(),"Local retrieval only. Not sent to AI.",false);
    }
    void showMemory(){
        List<MemoryStore.Entry> rows;try{rows=memory.all();}catch(Exception ex){say("Memory storage unavailable.");return;}
        String[] items=new String[rows.size()+1];items[0]="+ Add preference";
        for(int i=0;i<rows.size();i++)items[i+1]=rows.get(i).key+": "+rows.get(i).value;
        new AlertDialog.Builder(this).setTitle("Local memory • "+rows.size()+" items").setItems(items,(d,w)->{
            if(w==0){
                LinearLayout box=vertical();box.setPadding(dp(18),dp(5),dp(18),dp(5));
                EditText key=new EditText(this);key.setHint("Preference name");box.addView(key);
                EditText value=new EditText(this);value.setHint("Preference value");box.addView(value);
                new AlertDialog.Builder(this).setTitle("Save one preference").setView(box).setNegativeButton("Cancel",null)
                    .setPositiveButton("Save",(a,b)->{if(memory.put(key.getText().toString(),value.getText().toString()))say("Preference saved locally.");else say("Preference rejected.");}).show();
            }else{
                MemoryStore.Entry e=rows.get(w-1);
                new AlertDialog.Builder(this).setTitle(e.key).setMessage(e.value)
                    .setNegativeButton("Close",null).setPositiveButton("Delete this item",(a,b)->new AlertDialog.Builder(this).setTitle("Delete "+e.key+"?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(c,f)->{memory.delete(e.id);say("Preference deleted.");}).show()).show();
            }
        }).setNegativeButton("Close",null).show();
    }

    private void armWake(){
        if(wakeArmed){stopWakeMode();return;}
        if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){say("This phone does not expose an on-device speech service for wake mode. Use Tap to speak or the default assistant shortcut.");return;}
        new AlertDialog.Builder(this).setTitle("Arm on-device wake phrase?")
            .setMessage("While this screen stays open, listen for “Hey JARVIS” or “हे जार्विस” for up to 90 seconds using Android on-device recognition only. Other speech is discarded; no fallback to cloud listening. Leaving the screen or tapping Stop ends it. Not an always-on system wake word.")
            .setNegativeButton("Cancel",null).setPositiveButton("Arm",(d,w)->ensurePermission(Manifest.permission.RECORD_AUDIO,"Microphone is active in the armed foreground window only.",()->{
                wakeArmed=true;wakeDeadline=SystemClock.elapsedRealtime()+90000;startWakeCycle();},()->say("Microphone denied."))).show();
    }
    private void startWakeCycle(){
        if(!wakeArmed||!foreground||SystemClock.elapsedRealtime()>=wakeDeadline){stopWakeMode();return;}
        if(tts!=null)tts.stop();
        try{
            if(wakeRecognizer!=null)wakeRecognizer.destroy();
            wakeRecognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
            wakeRecognizer.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle b){mic.setText("■   WAKE MODE • STOP");status.setText("●  SAY HEY JARVIS");status.setTextColor(CYAN);}
                public void onBeginningOfSpeech(){} public void onRmsChanged(float r){} public void onBufferReceived(byte[] b){} public void onEndOfSpeech(){}
                public void onError(int e){if(!wakeArmed)return;if(e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT)ui.postDelayed(()->startWakeCycle(),750);else{stopWakeMode();say("On-device wake recognition is unavailable for this language or device.");}}
                public void onResults(Bundle b){
                    if(!wakeArmed||!foreground)return;ArrayList<String> list=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String text=list==null||list.isEmpty()?"":list.get(0);
                    Matcher m=Pattern.compile("(?iu)^(?:hey|hi|हे)?\\s*(?:jarvis|जार्विस|जारविस)\\b[,:;!।\\s]*(.*)$").matcher(text.trim());
                    if(m.matches()){String command=m.group(1).trim();stopWakeMode();if(command.isEmpty())startVoice();else accept(command);}
                    else ui.postDelayed(()->startWakeCycle(),750);
                }
                public void onPartialResults(Bundle b){} public void onEvent(int e,Bundle b){}
            });
            Intent i=speechIntent().putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);
            wakeRecognizer.startListening(i);
            ui.postDelayed(()->{if(wakeArmed&&SystemClock.elapsedRealtime()>=wakeDeadline)stopWakeMode();},Math.max(100, wakeDeadline-SystemClock.elapsedRealtime()));
        }catch(Exception e){stopWakeMode();say("On-device wake recognition failed. Use Tap to speak.");}
    }
    private void stopWakeMode(){
        wakeArmed=false;
        if(wakeRecognizer!=null){try{wakeRecognizer.cancel();wakeRecognizer.destroy();}catch(Exception ignored){}wakeRecognizer=null;}
        mic.setText("●   TAP TO SPEAK");status.setText("●  READY  •  LOCAL ACTIONS");status.setTextColor(GREEN);
    }

    void chooseVisual(){
        if(aiToken.isEmpty()){say("Configure the optional AI backend first. No image was selected or sent.");return;}
        new AlertDialog.Builder(this).setTitle("Visual Q&A — choose source").setMessage("Only a picture or screenshot you explicitly select, or a photo you take yourself, can be sent after review. Do not choose private messages, contacts, IDs, passwords, banking or verification screens. JARVIS cannot reliably OCR-check every image for secrets.")
            .setNegativeButton("Cancel",null).setNeutralButton("Take photo",(d,w)->ensurePermission(Manifest.permission.CAMERA,"Allow the camera only to take the selected image.",()->{
                try{startActivityForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE),TAKE_IMAGE);}catch(ActivityNotFoundException e){say("No camera app available.");}
            },()->say("Camera denied.")))
            .setPositiveButton("Choose image",(d,w)->{
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
                try{startActivityForResult(pick,PICK_IMAGE);}catch(ActivityNotFoundException e){say("No image picker available.");}
            }).show();
    }
    private void selectedUri(Uri uri){
        if(aiBusy){say("Wait for the pending AI answer before selecting another image.");return;}
        aiWorker.execute(()->{
            Bitmap photo=null;try{photo=VisualQuestion.decode(getContentResolver(),uri);}catch(Exception ignored){}
            final Bitmap b=photo;ui.post(()->{if(!destroyed){if(b!=null)reviewVisual(b);else say("Selected image couldn't be opened. Nothing sent.");}});
        });
    }
    private void reviewVisual(Bitmap original){
        final Bitmap photo=VisualQuestion.reduce(original);LinearLayout box=vertical();box.setPadding(dp(14),dp(4),dp(14),dp(4));
        ImageView preview=new ImageView(this);preview.setImageBitmap(photo);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);box.addView(preview,new LinearLayout.LayoutParams(-1,dp(180)));
        EditText question=new EditText(this);question.setHint("What do you want to know?");box.addView(question);
        CheckBox attest=new CheckBox(this);attest.setText("I reviewed this image. It contains no passwords, OTPs, IDs, payment/account details, private chats or sensitive notification/screen data.");box.addView(attest);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Review selected image").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Send image to AI",null).create();
        dialog.setOnShowListener(d->{
            Button send=dialog.getButton(AlertDialog.BUTTON_POSITIVE);send.setEnabled(false);
            attest.setOnCheckedChangeListener((v,on)->send.setEnabled(on));
            send.setOnClickListener(v->{
                String q=question.getText().toString().trim();if(q.isEmpty()||!SensitiveData.safeForCloud(q)){question.setError("Enter a non-sensitive question.");return;}
                if(!attest.isChecked())return;
                try{String encoded=VisualQuestion.encode(photo);dialog.dismiss();sendAi(q,encoded);}catch(Exception ex){say("Image could not be prepared; nothing sent.");}
            });
        });dialog.show();
    }

    private String readNotes()throws Exception{
        String encrypted=prefs.getString("notes_cipher","");
        if(!encrypted.isEmpty())return LocalCrypto.decrypt(encrypted);
        String old=prefs.getString("notes","");
        if(!old.isEmpty())prefs.edit().putString("notes_cipher",LocalCrypto.encrypt(old)).remove("notes").apply();
        return old;
    }
    void saveNote(String text){
        if(SensitiveData.hasCredential(text)){say("Credential-like text cannot be saved.");return;}
        try{
            String existing=readNotes();String combined=new java.text.SimpleDateFormat("dd MMM, HH:mm",Locale.getDefault()).format(new Date())+" — "+text+"\n"+existing;
            prefs.edit().putString("notes_cipher",LocalCrypto.encrypt(combined)).remove("notes").apply();
            say("Saved encrypted note locally. Say show notes to review it.");
        }catch(Exception ex){say("Encrypted storage unavailable; note was not saved.");}
    }
    void showNotes(){
        try{
            String existing=readNotes();if(existing.isEmpty()){say("No saved notes.");return;}
            new AlertDialog.Builder(this).setTitle("Encrypted local notes").setMessage(existing)
                .setPositiveButton("Close",null).setNeutralButton("Clear notes",(d,w)->new AlertDialog.Builder(this).setTitle("Delete saved notes?")
                .setMessage("This only deletes JARVIS local notes.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(a,b)->{prefs.edit().remove("notes").remove("notes_cipher").apply();say("Local notes deleted.");}).show()).show();
        }catch(Exception ex){say("Encrypted notes could not be opened. Your existing data was not deleted.");}
    }
    void showHelp(){
        String examples="Call: Rahul bhaiya ko call lagao\nWhatsApp: WhatsApp pe Rahul ko message karo, kab tak aaoge?\nSMS: SMS Rahul ko message karo, call me\nYouTube: YouTube pe Discrete Structure ka video chalao\nApps: Instagram kholo\nMaps: Maps pe railway station\nWeb: Google pe RGPV syllabus search karo\nAlarm: Alarm 7:30 am\nTimer: 10 minute timer\nTorch: Flashlight on / off\nVolume: Volume 50 percent\nSettings: WiFi settings / Bluetooth settings\nCamera: Camera kholo\nCalendar: Calendar meeting with client\nNotes: Note revise graph theory / Show notes\nTime: What time is it?\n\nOptional cloud: Ask AI explain graph theory (requires setup).\nLocal memory: Remember language = Hindi / Recall language / Show memory.\nPlan: volume 25 percent; what time is it; YouTube pe graph theory. Say next step or cancel plan.\nAdvanced menu: optional wake phrase, screen bubble, count briefing, image Q&A.\n\nYou can say confirm, cancel, or option 1 when asked. WhatsApp and SMS open reviewed drafts; you tap Send. YouTube opens search results. System Settings opens switches for you. No always-on listening or other-app screen reading in this version.";
        new AlertDialog.Builder(this).setTitle("Try these commands").setMessage(examples).setPositiveButton("Got it",null).show();
    }
    @Override protected void onResume(){super.onResume();foreground=true;SafeScreenService.refresh();}
    @Override protected void onPause(){foreground=false;stopWakeMode();super.onPause();if(recognizer!=null&&listening){recognizer.cancel();endListening();}if(tts!=null)tts.stop();}
    @Override protected void onDestroy(){destroyed=true;stopWakeMode();aiToken="";aiHistory.clear();planQueue.clear();aiWorker.shutdownNow();if(memory!=null)memory.close();if(recognizer!=null){recognizer.destroy();recognizer=null;}if(tts!=null){tts.stop();tts.shutdown();tts=null;}super.onDestroy();}
}
