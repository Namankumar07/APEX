package com.apex.racehub;
import android.graphics.*;
import android.util.LruCache;

/** Original beveled motorsport instrumentation, team-specific illumination. */
final class ClockArt {
    private static final LruCache<String,Bitmap> cache=new LruCache<>(16);
    static synchronized Bitmap background(MediaAssets.Theme t){return panel(t.id,t.accent,t.secondary);}
    static synchronized Bitmap racePanel(){return panel("race",0xffff351e,0xfff9ac63);}
    static synchronized Bitmap panel(String key,int accent,int secondary){
        Bitmap prior=cache.get(key);if(prior!=null)return prior;
        int w=720,h=350;Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF r=new RectF(2,2,w-2,h-2);Path clip=new Path();clip.addRoundRect(r,35,35,Path.Direction.CW);c.clipPath(clip);
        p.setShader(new LinearGradient(0,0,w,h,new int[]{0xff272727,0xff090909,0xff171717,0xff060606},new float[]{0,.40f,.68f,1},Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);
        p.setShader(new RadialGradient(w*.89f,h*.05f,w*.67f,new int[]{alpha(accent,85),alpha(accent,25),alpha(accent,0)},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,p);p.setShader(null);
        // Carbon weave on the outside edges only; keep the dial clean.
        for(int y=4;y<h;y+=9){for(int x=4;x<w;x+=12){if(x>w*.24f&&x<w*.80f&&y>40&&y<h-38)continue;p.setColor(((x/12+y/9)&1)==0?0x15ffffff:0x12000000);c.drawRect(x,y,x+10,y+3,p);}}
        // A distinct angled metal rail, with inset reflective trim.
        Path rail=new Path();rail.moveTo(w*.82f,0);rail.lineTo(w*.94f,0);rail.lineTo(w*.62f,h);rail.lineTo(w*.52f,h);rail.close();p.setColor(0x16ffffff);c.drawPath(rail,p);
        p.setStrokeWidth(2.5f);p.setColor(alpha(accent,170));c.drawLine(w*.92f,0,w*.61f,h,p);
        p.setStrokeWidth(7);p.setColor(alpha(accent,38));c.drawLine(w*.92f,0,w*.61f,h,p);
        p.setStrokeWidth(2);p.setColor(alpha(secondary,120));c.drawLine(18,h-15,w*.34f,h-15,p);
        // Lower lit floor and shadow for the car and instrumentation.
        p.setShader(new LinearGradient(0,h*.76f,0,h,new int[]{0x00000000,0x66000000,alpha(accent,75)},null,Shader.TileMode.CLAMP));c.drawRect(0,h*.76f,w,h,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(7);p.setColor(0xff050505);c.drawRoundRect(r,35,35,p);
        r.inset(4,4);p.setStrokeWidth(2);p.setShader(new LinearGradient(0,0,w,h,new int[]{0xff757575,alpha(accent,180),0xff1b1b1b,0xff444444},null,Shader.TileMode.CLAMP));c.drawRoundRect(r,32,32,p);p.setShader(null);
        p.setStyle(Paint.Style.FILL);p.setColor(accent);c.drawRoundRect(new RectF(21,4,116,8),2,2,p);
        cache.put(key,b);return b;
    }
    static int alpha(int color,int a){return (color&0xffffff)|(a<<24);}
}
