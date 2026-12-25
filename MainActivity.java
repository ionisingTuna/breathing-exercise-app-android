package dev.mannion.breathing;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final class Theme {
        static final int PAPER=0xfff5f4ed, WHITE=0xfffdfcf7, INK=0xff172c26, MUTED=0xff4e665d;
        static final int LINE=0xffbccdc0, FOG=0xffe2ebe1, FOREST=0xff1b4438, DEEP=0xff16372e;
        static final int MINT=0xffc2e7d0, RING=0xff739888, ON_DARK=0xffe5f4e9, PRESS=0x241b4438;
    }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int pattern, duration = 1;
    private boolean inSession, running, completed;
    private long elapsed, started;
    private LinearLayout root;
    private TextView phase, count, remaining, hint, sessionState, pause;
    private Orb orb;
    private boolean animate = true;
    private final Runnable tick = this::refresh;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Theme.PAPER);
        getWindow().setNavigationBarColor(Theme.PAPER);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | (Build.VERSION.SDK_INT >= 26 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        pattern = getPreferences(0).getInt("pattern", 0);
        duration = getPreferences(0).getInt("duration", 1);
        if (state != null) {
            inSession = state.getBoolean("session");
            completed = state.getBoolean("completed");
            elapsed = state.getLong("elapsed");
        }
        animate = Settings.Global.getFloat(getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0;
        if (completed) showComplete(); else if (inSession) showSession(); else showHome();
    }

    @Override protected void onPause() {
        freeze();
        super.onPause();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("session", inSession);
        out.putBoolean("completed", completed);
        out.putLong("elapsed", time());
        super.onSaveInstanceState(out);
    }
    @Override public void onBackPressed() {
        if (inSession || completed) showHome(); else super.onBackPressed();
    }

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int colour, float radius, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colour);
        d.setCornerRadius(dp(radius));
        if (border != 0) d.setStroke(dp(1), border);
        return d;
    }
    private void surface(View v, int colour, float radius, int border, boolean touch) {
        GradientDrawable d = shape(colour, radius, border);
        v.setBackground(touch ? new RippleDrawable(ColorStateList.valueOf(Theme.PRESS), d, shape(Theme.INK, radius, 0)) : d);
    }
    private TextView text(String value, float size, int colour, String font) {
        TextView v = new TextView(this);
        v.setText(value); v.setTextSize(size); v.setTextColor(colour);
        v.setTypeface(Typeface.create(font, Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        return v;
    }
    private TextView label(String value, int colour) {
        TextView v = text(value, 11, colour, "sans-serif-medium");
        v.setLetterSpacing(.14f);
        return v;
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void add(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top); parent.addView(child, p);
    }
    private void left(LinearLayout parent, View child, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(top); parent.addView(child, p);
    }
    private void headings(LinearLayout parent, TextView v) {
        if (Build.VERSION.SDK_INT >= 28) v.setAccessibilityHeading(true);
    }
    private TextView button(String value, boolean primary, Runnable action) {
        TextView v = new Button(this);
        v.setText(value); v.setTextSize(15); v.setTextColor(primary ? Theme.WHITE : Theme.INK);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setGravity(Gravity.CENTER); ((Button)v).setAllCaps(false);
        v.setMinimumHeight(dp(48)); v.setMinHeight(dp(48)); v.setMinWidth(0); v.setMinimumWidth(0);
        v.setPadding(dp(12),dp(8),dp(12),dp(8));
        surface(v, primary ? Theme.FOREST : Theme.WHITE, 15, primary ? 0 : Theme.LINE, true);
        v.setOnClickListener(w -> action.run());
        return v;
    }
    private void init(String section) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true); scroll.setBackgroundColor(Theme.PAPER);
        scroll.setClipToPadding(false);
        FrameLayout frame = new FrameLayout(this);
        scroll.addView(frame, new ScrollView.LayoutParams(-1,-2));
        root = column(); root.setPadding(dp(22),dp(18),dp(22),dp(18));
        int widthDp = getResources().getConfiguration().screenWidthDp;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(widthDp > 560 ? dp(560) : -1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        frame.addView(root,p); setContentView(scroll);
        LinearLayout top = row();
        top.addView(label(section, Theme.MUTED), new LinearLayout.LayoutParams(0,-2,1));
        TextView version = label("v0.1.0",Theme.FOREST);
        version.setLetterSpacing(.04f); version.setPadding(dp(10),dp(5),dp(10),dp(5)); surface(version,Theme.FOG,20,0,false);
        top.addView(version); add(root,top,0);
    }

    private void showHome() {
        freeze(); inSession=false; completed=false; elapsed=0;
        init("OFFLINE BREATH TIMER");
        LinearLayout banner = column(); banner.setPadding(dp(19),dp(16),dp(19),dp(17));
        surface(banner,Theme.DEEP,22,0,false);
        TextView eyebrow = label("A MOMENT TO RESET",Theme.MINT); add(banner,eyebrow,0);
        TextView title = text("Breathing Room",34,Theme.WHITE,"serif"); headings(banner,title); add(banner,title,5);
        add(banner,text("Follow a slow, steady rhythm at your own pace.",14,Theme.ON_DARK,"sans-serif"),7);
        add(root,banner,16);
        TextView patterns = label("CHOOSE A RHYTHM",Theme.MUTED); headings(root,patterns); add(root,patterns,18);
        TextView[] choices=new TextView[BreathTimer.NAMES.length];
        for (int i=0;i<choices.length;i++) {
            final int ix=i;
            TextView b=button(BreathTimer.NAMES[i]+"\n"+BreathTimer.GUIDES[i],false,() -> {
                pattern=ix; savePrefs(); styleChoices(choices); 
            });
            b.setTextSize(13); b.setLineSpacing(dp(2),1f); b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            b.setPadding(dp(13),dp(7),dp(13),dp(7));
            choices[i]=b; add(root,b,6);
        }
        styleChoices(choices);
        TextView lengths=label("SESSION LENGTH  /  APPROX.",Theme.MUTED); headings(root,lengths); add(root,lengths,16);
        LinearLayout chips=row(); TextView[] times=new TextView[BreathTimer.MINUTES.length];
        for(int i=0;i<times.length;i++) {
            final int ix = i;
            TextView b=button(BreathTimer.MINUTES[i]+" min",false,() -> { duration=ix; savePrefs(); styleTimes(times); });
            LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,-2,1); if(i>0)q.leftMargin=dp(6);
            chips.addView(b,q); times[i]=b;
        }
        styleTimes(times); add(root,chips,7);
        add(root,button("Start breathing",true,() -> {
            elapsed=0; inSession=true; completed=false;
            started=SystemClock.elapsedRealtime(); running=true; showSession();
        }),17);
        add(root,text("Breathe comfortably. Stop if you feel uncomfortable.",12,Theme.MUTED,"sans-serif"),10);
    }

    private void styleChoices(TextView[] choices) {
        for (int i=0;i<choices.length;i++) {
            boolean selected=i==pattern;
            choices[i].setSelected(selected);
            choices[i].setText((selected ? "\u2713  " : "")+BreathTimer.NAMES[i]+"\n"+BreathTimer.GUIDES[i]);
            surface(choices[i],selected?Theme.FOG:Theme.WHITE,13,selected?Theme.FOREST:Theme.LINE,true);
        }
    }
    private void styleTimes(TextView[] times) {
        for (int i=0;i<times.length;i++) {
            boolean selected=i==duration;
            times[i].setSelected(selected);
            times[i].setText((selected ? "\u2713 " : "")+BreathTimer.MINUTES[i]+" min");
            surface(times[i],selected?Theme.FOG:Theme.WHITE,13,selected?Theme.FOREST:Theme.LINE,true);
        }
    }
    private void savePrefs(){ getPreferences(0).edit().putInt("pattern",pattern).putInt("duration",duration).apply(); }
    private long time(){ return elapsed+(running?SystemClock.elapsedRealtime()-started:0); }
    private long total(){ return BreathTimer.duration(pattern,BreathTimer.MINUTES[duration]); }
    private void freeze(){
        handler.removeCallbacks(tick);
        if (!running) return;
        elapsed=time(); running=false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(inSession && pause!=null) refresh();
    }
    private static void update(TextView v, String value){ if (!value.contentEquals(v.getText())) v.setText(value); }
    private static String clock(long ms){
        long s=(Math.max(0,ms)+999)/1000;
        return String.format(Locale.ROOT,"%d:%02d",s/60,s%60);
    }
    private void showSession(){
        init("GUIDED SESSION");
        TextView title=text(BreathTimer.NAMES[pattern],33,Theme.INK,"serif"); headings(root,title); add(root,title,16);
        add(root,text(BreathTimer.GUIDES[pattern],14,Theme.MUTED,"sans-serif"),7);
        LinearLayout stage=column(); surface(stage,Theme.DEEP,24,0,false);
        stage.setGravity(Gravity.CENTER_HORIZONTAL); stage.setPadding(dp(13),dp(16),dp(13),dp(19));
        sessionState=label("",Theme.MINT); left(stage,sessionState,0);
        orb=new Orb(this); int diameter=Math.min(226,Math.max(155,getResources().getConfiguration().screenWidthDp-98));
        LinearLayout.LayoutParams cir=new LinearLayout.LayoutParams(dp(diameter),dp(diameter)); cir.topMargin=dp(8);
        FrameLayout circle=new FrameLayout(this); stage.addView(circle,cir);
        circle.addView(orb, new FrameLayout.LayoutParams(-1,-1));
        count=text("",49,Theme.DEEP,"serif"); count.setGravity(Gravity.CENTER);
        count.setContentDescription(""); count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        circle.addView(count,new FrameLayout.LayoutParams(-1,-1));
        phase=text("",29,Theme.WHITE,"sans-serif-medium"); phase.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); left(stage,phase,4);
        hint=text("",14,Theme.ON_DARK,"sans-serif"); hint.setGravity(Gravity.CENTER); add(stage,hint,7);
        add(root,stage,19);
        remaining=text("",15,Theme.MUTED,"sans-serif-medium"); remaining.setGravity(Gravity.CENTER); add(root,remaining,15);
        pause=button("Pause",true,() -> {
            if(running) freeze(); else {
                started=SystemClock.elapsedRealtime(); running=true;
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); refresh();
            }
        });
        add(root,pause,13); add(root,button("End session",false,this::showHome),8);
        if(running) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        refresh();
    }
    private void refresh(){
        handler.removeCallbacks(tick);
        if(!inSession || pause==null) return;
        long at=time();
        if(at>=total()) { running=false; showComplete(); return; }
        BreathTimer.Frame frame=BreathTimer.at(pattern,at);
        orb.move(animate ? (running?frame.breath:0.25f) : 0.25f);
        update(count,running?Integer.toString(frame.seconds):clock(total()-at));
        update(phase,running?frame.label:"Paused");
        update(sessionState,running?"FOLLOW THE CIRCLE":"ON HOLD");
        update(hint,running?"Breathe gently. No need to force it.":"Resume when you're ready.");
        update(remaining,clock(total()-at)+" left");
        update(pause,running?"Pause":"Resume");
        if(running) handler.postDelayed(tick,animate?33:100);
    }
    private void showComplete(){
        handler.removeCallbacks(tick); running=false; inSession=false; completed=true;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        init("SESSION FINISHED");
        LinearLayout panel=column(); panel.setPadding(dp(20),dp(24),dp(20),dp(24)); surface(panel,Theme.DEEP,23,0,false);
        add(panel,label(BreathTimer.NAMES[pattern].toUpperCase(Locale.ROOT)+"  /  "+clock(total()),Theme.MINT),0);
        TextView title=text("Session complete",34,Theme.WHITE,"serif"); headings(panel,title); add(panel,title,10);
        add(panel,text("Let your breathing return to its own rhythm.",15,Theme.ON_DARK,"sans-serif"),10);
        add(root,panel,20); add(root,button("Back to rhythms",true,this::showHome),16);
    }
    private final class Orb extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float position;
        Orb(Context context){ super(context); setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void move(float p){ if(Math.abs(position-p)>.001f){position=p; invalidate();} }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(1)); paint.setColor(Theme.RING);
            c.drawCircle(x,y,r*.93f,paint); c.drawCircle(x,y,r*.79f,paint);
            paint.setStyle(Paint.Style.FILL); paint.setColor(Theme.FOREST); c.drawCircle(x,y,r*(.58f+.32f*position),paint);
            paint.setColor(Theme.MINT); c.drawCircle(x,y,r*(.51f+.22f*position),paint);
        }
    }
}
