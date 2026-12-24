package com.jayflyhigh.marquee.home;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.view.animation.LinearInterpolator;
import android.widget.*;

/** A transient layer. It never owns or mutates a screening. */
final class TicketPrinter extends FrameLayout {
    private final Dialog dialog;
    private final PrinterAudio audio;
    private final boolean haptic, automatic, fast;
    private final PrintStrip strip;
    private final PaperView paper;
    private final TextView instruction;
    private final FrameLayout safe;
    private final Runnable finished;
    private final AccessibilityManager accessibility;
    private ValueAnimator animation;
    private boolean closed, waiting;
    private float entry, feed, pulse, pull, tear, exit;
    private final Runnable collect = this::separate;

    static boolean motionAllowed(Context context) {
        return ValueAnimator.areAnimatorsEnabled() &&
                android.provider.Settings.Global.getFloat(context.getContentResolver(),
                    android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1)>0;
    }

    TicketPrinter(Activity activity, Movie movie, SharedPreferences prefs, PosterImageLoader loader,
                  boolean preview, Runnable finished) {
        super(activity);
        this.finished=finished;
        accessibility=activity.getSystemService(AccessibilityManager.class);
        haptic=prefs.getBoolean("print.haptic",true);
        automatic=prefs.getBoolean("print.auto",false)||!prefs.getBoolean("print.swipe",true);
        fast=prefs.getBoolean("print.fast",false);
        strip=new PrintStrip(movie.id,movie.tickets);
        audio=new PrinterAudio(activity,prefs.getBoolean("print.sound",true));
        dialog=new Dialog(activity,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window=dialog.getWindow();
        window.setBackgroundDrawableResource(android.R.color.transparent);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND|WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.setWindowAnimations(0);
        SafeArea.configure(window);
        window.setStatusBarColor(0xff101216);
        window.setNavigationBarColor(0xff101216);
        safe=new FrameLayout(activity);
        addView(safe,new LayoutParams(-1,-1));
        SafeArea.attach(this,safe);
        LinearLayout column=new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        safe.addView(column,new LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18),0,dp(8),0);
        TextView status=caption(preview?"Preview":ReceiptFormat.ticketCount(movie.tickets),15);
        header.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        TextView skip=caption("Skip",16);
        skip.setMinHeight(dp(48));
        skip.setMinWidth(dp(76));
        skip.setOnClickListener(v->finish());
        skip.setBackgroundResource(android.R.drawable.list_selector_background);
        header.addView(skip);
        column.addView(header,new LinearLayout.LayoutParams(-1,-2));
        paper=new PaperView(activity,movie,loader);
        column.addView(paper,new LinearLayout.LayoutParams(-1,0,1));
        instruction=caption("Printing tickets…",16);
        instruction.setTextColor(Color.WHITE);
        instruction.setPadding(dp(10),0,dp(10),dp(16));
        instruction.setMinHeight(dp(76));
        instruction.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
        column.addView(instruction,new LinearLayout.LayoutParams(-1,-2));
        dialog.setContentView(this);
        dialog.setOnCancelListener(d->finish());
        dialog.setOnDismissListener(d->finish());
        dialog.setCanceledOnTouchOutside(false);
    }

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private TextView caption(String message,int size) {
        TextView t=new TextView(getContext());
        t.setText(message);
        t.setTextColor(TicketArt.MINT);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    void show() {
        safe.setAlpha(0);
        dialog.show();
        dialog.getWindow().setLayout(-1,-1);
        post(()->{
            if(closed)return;
            animatePhase(350,t->{
                entry=1-(1-t)*(1-t)*(1-t);
                setBackgroundColor(Color.argb((int)(243*entry),9,12,15));
                safe.setAlpha(entry);
            },this::activate);
        });
    }

    private interface Frame { void draw(float t); }
    private void stopAnimation() {
        if(animation==null)return;
        animation.removeAllListeners();
        animation.removeAllUpdateListeners();
        animation.cancel();
        animation=null;
    }

    private void animatePhase(int ms,Frame frame,Runnable next) {
        stopAnimation();
        if(closed)return;
        animation=ValueAnimator.ofFloat(0,1);
        animation.setInterpolator(new LinearInterpolator());
        animation.setDuration(ms);
        animation.addUpdateListener(a->{frame.draw(a.getAnimatedFraction());paper.invalidate();});
        if(next==null)animation.setRepeatCount(ValueAnimator.INFINITE);
        else animation.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){if(!closed)next.run();}
        });
        animation.start();
    }

    private void tick(int type) { if(haptic)performHapticFeedback(type); }
    private void activate() {
        audio.play(audio.engage,1);
        animatePhase(200,t->pulse=t,()->{
            audio.play(audio.feed,fast?1.75f:1);
            animatePhase(fast?1000:1750,t->{
                float progress=PrintStrip.advance(t);
                if((int)(progress*4)>(int)(feed*4))tick(HapticFeedbackConstants.CLOCK_TICK);
                feed=progress;
            },this::ready);
        });
    }

    private void ready() {
        audio.stopFeed();
        audio.play(audio.latch,1);
        waiting=true;
        instruction.setText(automatic?"Collecting tickets…":"↓\nSwipe down to collect your tickets.");
        instruction.setOnClickListener(v->separate());
        instruction.setContentDescription("Collect tickets");
        idle();
        timeout();
    }

    private void idle() {
        animatePhase(1600,t->{
            pulse=.68f+.32f*(float)Math.cos(t*2*Math.PI);
            instruction.setTranslationY(dp(7)*(1-pulse));
        },null);
    }

    private void timeout() {
        removeCallbacks(collect);
        int delay=automatic?700:12000;
        if(Build.VERSION.SDK_INT>=29 && accessibility!=null)
            delay=accessibility.getRecommendedTimeoutMillis(delay,
                    AccessibilityManager.FLAG_CONTENT_CONTROLS|AccessibilityManager.FLAG_CONTENT_TEXT);
        postDelayed(collect,delay);
    }

    private void separate() {
        if(!waiting||closed)return;
        waiting=false;
        removeCallbacks(collect);
        instruction.setEnabled(false);
        float initial=pull;
        audio.play(audio.tear,1);
        animatePhase(300,t->{
            tear=t*t*(3-2*t);
            pull=initial+(paper.threshold()-initial)*tear;
            instruction.setAlpha(1-tear);
        },()->{
            tick(HapticFeedbackConstants.VIRTUAL_KEY);
            audio.play(audio.confirm,1);
            animatePhase(400,t->{
                exit=t;
                setAlpha(1-t*t*(3-2*t));
            },this::finish);
        });
    }

    void finish() {
        if(closed)return;
        closed=true;
        waiting=false;
        removeCallbacks(collect);
        stopAnimation();
        audio.close();
        paper.image.setTag(null);
        paper.image.setImageDrawable(null);
        paper.poster=null;
        if(dialog.isShowing())dialog.dismiss();
        finished.run();
    }

    private final class PaperView extends View {
        private final TicketArt art;
        private final ImageView image;
        private Bitmap poster;
        private float scale,slot,scroll,down,startScroll;
        private boolean dragging, scrubbing;

        PaperView(Context context,Movie movie,PosterImageLoader loader) {
            super(context);
            art=new TicketArt(movie,strip);
            image=new ImageView(context){
                @Override public void setImageBitmap(Bitmap bitmap){
                    poster=bitmap;
                    invalidatePaper();
                }
            };
            loader.load(image,movie.poster.isEmpty()?movie.cover:movie.poster,360,540);
            setContentDescription(movie.title+", "+ReceiptFormat.date(movie.date)+", "+
                    ReceiptFormat.time(movie.minute)+", "+movie.location+", "+ReceiptFormat.ticketCount(movie.tickets));
            setOnClickListener(v->{if(accessibility!=null&&accessibility.isTouchExplorationEnabled())separate();});
        }

        private void invalidatePaper(){ invalidate(); }
        float threshold(){ return Math.min(dp(52),getHeight()*.13f); }
        private float maxScroll(){return Math.max(0,strip.count*art.height*scale+slot+4-getHeight());}

        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            scale=Math.min(Math.min(w/388f,dp(420)/352f),h/275f);
            float extra=h-scale*(110+Math.min(art.height*strip.count,art.height+80));
            slot=scale*106+Math.max(0,extra*.32f);
            scroll=Math.min(scroll,maxScroll());
        }

        @Override protected void onDraw(Canvas c) {
            if(scale<=0)return;
            c.save();
            c.translate(getWidth()/2f,slot);
            c.scale(scale,scale);
            c.save();
            c.translate(0,-(1-entry+exit*exit)*(slot/scale+15));
            art.machine(c,pulse,feed>=1);
            c.restore();
            if(feed>0) {
                float viewport=(getHeight()-slot)/scale;
                float y=pull/scale+exit*(36+exit*viewport*.45f);
                float offset=strip.offset(feed,art.height,scroll/scale);
                c.translate(-150,0);
                if(waiting && maxScroll()>0)art.rail(c,viewport,scroll/maxScroll());
                c.clipRect(-12,0,312,viewport);
                if(y>0 && tear<1)art.bridge(c,y,tear);
                c.save();
                c.translate(0,y);
                c.rotate(-2*exit-1.4f*(float)Math.sin(tear*Math.PI),300,0);
                int end=strip.end(offset,art.height,viewport);
                for(int i=PrintStrip.first(offset,art.height);i<end;i++) {
                    c.save();
                    c.translate(0,i*art.height-offset);
                    art.ticket(c,i,poster,(float)Math.sin(feed*32));
                    c.restore();
                }
                c.restore();
                c.clipRect(0,0,300,Math.max(0,y+strip.count*art.height-offset+4));
                art.shadow(c,(1-tear)*(.87f+.12f*(float)Math.cos(feed*40)));
            }
            c.restore();
        }

        private void scrub(float y) {
            scroll=maxScroll()*Math.max(0,Math.min(1,(y-slot)/(getHeight()-slot)));
            invalidate();
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if(!waiting||automatic)return false;
            switch(e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    scrubbing=maxScroll()>0 && e.getX()>getWidth()/2f+145*scale && e.getY()>slot;
                    if(scrubbing){
                        removeCallbacks(collect);
                        stopAnimation();
                        pull=0;
                        scrub(e.getY());
                        return true;
                    }
                    if(e.getY()<slot||Math.abs(e.getX()-getWidth()/2f)>150*scale||
                            e.getY()>slot+strip.count*art.height*scale-scroll+pull)return false;
                    removeCallbacks(collect);
                    stopAnimation();
                    dragging=true;
                    down=e.getY();
                    startScroll=scroll-pull/(1-.35f*pull/threshold());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(scrubbing){scrub(e.getY());return true;}
                    if(!dragging)return false;
                    float distance=e.getY()-down-startScroll;
                    scroll=Math.min(maxScroll(),Math.max(0,-distance));
                    pull=PrintStrip.resistance(Math.max(0,distance),threshold());
                    invalidate();
                    if(pull>=threshold()){dragging=false;separate();}
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging=false;
                    if(scrubbing){scrubbing=false;idle();timeout();return true;}
                    if(e.getActionMasked()==MotionEvent.ACTION_UP&&Math.abs(e.getY()-down)<dp(5))performClick();
                    if(!waiting)return true;
                    float from=pull;
                    if(from>0)animatePhase(300,t->pull=from*PrintStrip.rebound(t),TicketPrinter.this::idle);
                    else idle();
                    timeout();
                    return true;
                default:return true;
            }
        }
    }
}
