package com.jayflyhigh.marquee.home;

import android.graphics.*;
import android.text.*;
import java.util.Random;

/** The origin is the centre of the slot. The stock is 300 units wide. */
final class TicketArt {
    static final int MINT = 0xff9fe4d6, STOCK = 0xfff8f0e2, INK = 0xff242329, WINE = 0xff99233e;
    private static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF posterBox = new RectF(16, 49, 104, 181);
    private final Rect crop = new Rect();
    private final Path paper = new Path(), join = new Path(), edge = new Path();
    private final Shader face = gradient(-94, 0, 0xff454b52, 0xff191c20);
    private final Shader lip = gradient(-27, 4, 0xff090b0c, 0xff53585d);
    private final Shader shade = gradient(0, 20, 0x83000000, 0x00000000);
    private final Shader glow = new RadialGradient(133,-55,18,0x909affe4,0x009affe4,Shader.TileMode.CLAMP);
    private final Shader curl;
    private final float[] grain = new float[3200];
    private final StaticLayout title, location;
    private final String date, time, info;
    private final PrintStrip strip;
    private final float base;
    float height;
    private Bitmap receipt;
    private final String[] serial, label;

    TicketArt(Movie movie, PrintStrip strip) {
        this.strip = strip;
        title = layout(movie.title, 18, 170);
        location = layout(ReceiptFormat.value(movie.location), 14, 268);
        time = ReceiptFormat.time(movie.minute);
        date = ReceiptFormat.date(movie.date);
        info = ReceiptFormat.compactMovieInfo(movie.rating, movie.duration);
        base = Math.max(198, 130 + title.getHeight());
        height = base + location.getHeight() + 89;
        curl = gradient(height-28, height, 0x006d5438, 0x256d5438);
        serial = new String[strip.count];
        label = new String[strip.count];
        for (int i=0;i<strip.count;i++) {
            serial[i] = strip.number(i);
            label[i] = strip.type(i).toUpperCase(java.util.Locale.US)+"   /   "+(i+1)+" OF "+strip.count;
        }
        Random r = new Random(1293);
        for (int i=0;i<grain.length;i+=2) {
            grain[i]=300*r.nextFloat();
            grain[i+1]=height*r.nextFloat();
        }
        paper.moveTo(0,0);
        for (int x=0;x<300;x+=4) {
            paper.lineTo(x+2,1.5f);
            paper.lineTo(x+4,0);
        }
        paper.lineTo(300,height);
        for (int x=300;x>0;x-=4) {
            paper.lineTo(x-2,height+1.5f);
            paper.lineTo(x-4,height);
        }
        paper.close();
    }

    TicketArt(Movie movie, PrintStrip strip, Bitmap receipt) {
        this(movie,strip);
        this.receipt=receipt;
        if(receipt!=null)height=300f*receipt.getHeight()/receipt.getWidth();
    }

    private static StaticLayout layout(String value, int size, int width) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(BOLD);
        paint.setTextSize(size);
        paint.setColor(INK);
        return StaticLayout.Builder.obtain(value,0,value.length(),paint,width).setIncludePad(false).build();
    }

    private static Shader gradient(float top,float bottom,int a,int b) {
        return new LinearGradient(0,top,0,bottom,a,b,Shader.TileMode.CLAMP);
    }

    private void ink(int color) { p.setShader(null); p.setColor(color); }
    private void box(Canvas c,float x,float y,float right,float bottom,float radius,int color) {
        ink(color);
        c.drawRoundRect(x,y,right,bottom,radius,radius,p);
    }

    private void text(Canvas c,String value,float x,float y,float size,float width,int color) {
        ink(color);
        p.setTypeface(BOLD);
        p.setTextSize(size);
        float length = p.measureText(value);
        if (length>width) p.setTextSize(size*width/length);
        c.drawText(value,x,y,p);
    }

    void machine(Canvas c, float led, boolean done) {
        for (int n=12;n>0;n-=2) box(c,-175-n,-94-n,175+n,7+n,21+n,0x19000000);
        box(c,-176,-96,176,8,20,0xff090a0c);
        box(c,-175,-95,175,6,19,0xff858990);
        ink(Color.WHITE);
        p.setShader(face);
        c.drawRoundRect(-174,-94,174,5,18,18,p);
        box(c,-158,-83,158,-81,1,0x1affffff);
        for (int i=0;i<5;i++) {
            float x=-151+i*6;
            box(c,x,-64,x+3,-45,1.5f,0xff51565a);
            box(c,x,-65,x+3,-46,1.5f,0xff101316);
        }
        text(c,"M A R Q U E E   C I N E M A",-86,-50,14,172,0xffe8eeee);
        box(c,125,-63,141,-47,8,0xff0b1012);
        ink(Color.WHITE);
        p.setShader(glow);
        p.setAlpha((int)(255*led));
        c.drawCircle(133,-55,18,p);
        ink(led==0?0xff665544:done?0xff59ff97:MINT);
        c.drawCircle(133,-55,5,p);
        ink(Color.WHITE);
        p.setShader(lip);
        c.drawRoundRect(-163,-27,163,4,9,9,p);
        box(c,-160,-24,160,2,8,0xff050608);
        box(c,-151,-18,151,-16,1,0xff303438);
        box(c,-148,-15,148,-14,1,led>0?0x609fe4d6:0xff16191c);
    }

    void perforate(Canvas c,float y) {
        ink(0xff968b7d);
        for (int x=3;x<300;x+=7) c.drawRect(x,y,x+4,y+1,p);
    }

    void bridge(Canvas c,float pull,float tear) {
        float edge=300*tear;
        join.rewind();
        join.moveTo(edge,0);
        join.lineTo(300,0);
        join.lineTo(300,pull+2);
        join.lineTo(edge,pull+2);
        join.close();
        ink(STOCK);
        c.drawPath(join,p);
        c.save();
        c.clipRect(edge,0,300,pull+2);
        perforate(c,pull-1);
        c.restore();
    }

    void rail(Canvas c,float viewport,float fraction) {
        float y=(viewport-32)*fraction;
        box(c,158,0,161,viewport,1.5f,0x33ffffff);
        box(c,158,y,161,y+32,1.5f,MINT);
    }

    void shadow(Canvas c,float strength) {
        ink(Color.WHITE);
        p.setShader(shade);
        p.setAlpha((int)(255*strength));
        c.drawRect(0,0,300,20,p);
    }

    void ticket(Canvas c,int index,Bitmap poster,float bend) {
        if(receipt!=null){ink(Color.WHITE);c.drawBitmap(receipt,null,new RectF(0,0,300,height),p);return;}
        ink(STOCK);
        c.drawPath(paper,p);
        ink(0x13826744);
        c.drawPoints(grain,p);
        text(c,"MARQUEE  CINEMA",16,27,13,154,WINE);
        text(c,"RECEIPT",189,27,11,95,INK);
        box(c,16,36,284,38,0,WINE);
        if (poster!=null) {
            int w=poster.getWidth(), h=poster.getHeight();
            int cw=Math.min(w,Math.max(1,h*2/3)), ch=Math.min(h,Math.max(1,w*3/2));
            crop.set((w-cw)/2,(h-ch)/2,(w+cw)/2,(h+ch)/2);
            ink(Color.WHITE);
            c.drawBitmap(poster,crop,posterBox,p);
        } else {
            box(c,16,49,104,181,3,INK);
            for(int i=54;i<180;i+=12) {
                box(c,19,i,24,i+6,1,STOCK);
                box(c,96,i,101,i+6,1,STOCK);
            }
            text(c,"M",39,130,48,42,MINT);
        }
        c.save();
        c.translate(114,48);
        title.draw(c);
        c.restore();
        text(c,info,114,66+title.getHeight(),12,170,0xff585357);
        text(c,date,114,base-52,12,170,INK);
        text(c,time,114,base-21,25,170,WINE);
        c.save();
        c.translate(16,base-3);
        location.draw(c);
        c.restore();
        perforate(c,height-78);
        text(c,"SCREENING RESERVED",16,height-54,13,200,INK);
        text(c,"FREE",247,height-54,14,37,WINE);
        barcode(c,serial[index],height-46);
        text(c,serial[index],16,height-10,10,255,INK);
        ink(Color.WHITE);
        p.setShader(curl);
        p.setAlpha((int)(130+110*bend));
        c.drawRect(0,height-28,300,height,p);
        // The very tip flexes in the rollers. The printed stock remains rigid.
        if(index==strip.count-1){
        float tip = height + 1.5f;
        edge.rewind();
        edge.moveTo(0, height-1);
        edge.lineTo(300, height-1);
        edge.lineTo(300, tip);
        edge.quadTo(165, tip+3+2*bend, 0, tip);
        edge.close();
        ink(0xffe3d7c4);
        c.drawPath(edge,p);
        }
        if(index>0) perforate(c,1);
    }

    // Code 39, narrow/wide modules, start and stop sentinels.
    private static final int[] CODES={0x034,0x121,0x061,0x160,0x031,0x130,0x070,0x025,0x124,0x064,
            0x109,0x049,0x148,0x019,0x118,0x058,0x085,0x094};
    private void barcode(Canvas c,String id,float y) {
        ink(INK);
        drawBars(c,p,id,20,y,260,22);
    }

    static void drawBars(Canvas c,Paint p,String id,float x,float y,float width,float height) {
        float unit=width/(13*(id.length()+2));
        p.setColor(INK);
        for(int i=-1;i<=id.length();i++) {
            int code=CODES[i<0||i==id.length()?17:"0123456789ABCDEF-".indexOf(id.charAt(i))];
            for(int bit=8;bit>=0;bit--) {
                float next=x+unit*(1+((code>>bit)&1));
                if((bit&1)==0)c.drawRect(x,y,next,y+height,p);
                x=next;
            }
            x+=unit;
        }
    }
}
