package com.apex.racehub;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Static, aspect-preserving car photograph on a compact dark display stage. */
final class CarStillView extends View {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final int accent;
    Bitmap bitmap;
    boolean cutout;
    CarStillView(Context context,int color){
        super(context);accent=color;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void setCar(Bitmap b,boolean isCutout){bitmap=b;cutout=isCutout;invalidate();}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        float density=getResources().getDisplayMetrics().density;
        RectF stage=new RectF(0,0,w,h);
        Path path=new Path();path.addRoundRect(stage,11*density,11*density,Path.Direction.CW);
        canvas.save();canvas.clipPath(path);
        paint.setShader(new LinearGradient(0,0,w,h,new int[]{RaceStyle.mix(0xff202126,accent,.17f),0xff15161a,0xff101114},null,Shader.TileMode.CLAMP));
        canvas.drawRect(stage,paint);paint.setShader(null);
        if(bitmap!=null){
            float padding=7*density;
            float scale=Math.min((w-2*padding)/bitmap.getWidth(),(h-2*padding)/bitmap.getHeight());
            if(scale>0){
                float dw=bitmap.getWidth()*scale,dh=bitmap.getHeight()*scale;
                float x=(w-dw)/2,y=(h-dh)/2;
                if(cutout){
                    float ground=Math.min(h-padding,y+dh-2*density);
                    paint.setColor(0x66000000);
                    canvas.drawOval(new RectF(x+dw*.055f,ground-3*density,x+dw*.95f,ground+4*density),paint);
                    paint.setColor(RaceStyle.mix(0xff33343a,accent,.17f));
                    paint.setStrokeWidth(density);
                    canvas.drawLine(0,ground+5*density,w,ground+5*density,paint);
                }
                paint.setColor(Color.WHITE);
                canvas.drawBitmap(bitmap,null,new RectF(x,y,x+dw,y+dh),paint);
            }
        }
        canvas.restore();
    }
    static int color(String team){
        switch(team){
            case "red-bull":return 0xff4776ff;
            case "ferrari":return 0xffed414d;
            case "mercedes":return 0xff32d4ca;
            case "mclaren":return 0xffff9a35;
            case "aston-martin":return 0xff47ad83;
            case "williams":return 0xff5ea2ff;
            case "alpine":return 0xfff781bb;
            case "haas":return 0xffc9cdd6;
            case "racing-bulls":case "rb":return 0xff8ca4ff;
            case "audi":return 0xffdf5964;
            case "cadillac":return 0xffc5a9e0;
            default:return 0xff9faabc;
        }
    }
}
