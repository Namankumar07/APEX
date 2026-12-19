package com.apex.racehub;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.LinearLayout;

/** Original charcoal / scarlet dashboard design and responsive press depth. */
final class RaceStyle {
    static final int BG=0xff111111, CARD=0xff202020, CARD2=0xff292929, TEXT=0xfff7f6f2, MUTED=0xffb0adab, RED=0xffff351e, LINE=0xff3b3836;
    static int dp(Context c,float n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    static GradientDrawable surface(Context c,int color,int radius,int border){
        int hi=mix(color,0xffffffff,.055f),low=mix(color,0xff000000,.21f);
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{hi,color,low});
        d.setCornerRadius(dp(c,radius));if(border!=0)d.setStroke(dp(c,1),border);return d;
    }
    static int mix(int a,int b,float f){return Color.rgb(Math.round(Color.red(a)*(1-f)+Color.red(b)*f),Math.round(Color.green(a)*(1-f)+Color.green(b)*f),Math.round(Color.blue(a)*(1-f)+Color.blue(b)*f));}
    static void elevate(View v,float amount){v.setElevation(dp(v.getContext(),amount));if(android.os.Build.VERSION.SDK_INT>=28){v.setOutlineAmbientShadowColor(0xff101010);v.setOutlineSpotShadowColor(0xff000000);}}
    static void press(View v){v.setOnTouchListener((view,event)->{
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:tilt(view,event.getX(),event.getY());break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:release(view);break;
            default:break;
        }
        return false;
    });}
    private static void tilt(View v,float x,float y){
        if(v.getWidth()==0||v.getHeight()==0)return;
        v.animate().cancel();v.setCameraDistance(dp(v.getContext(),900));
        float rx=(.5f-y/v.getHeight())*4f,ry=(x/v.getWidth()-.5f)*4f;
        v.animate().scaleX(.986f).scaleY(.986f).rotationX(rx).rotationY(ry).translationZ(dp(v.getContext(),2)).setDuration(115).start();
    }
    private static void release(View v){v.animate().cancel();v.animate().scaleX(1).scaleY(1).rotationX(0).rotationY(0).translationZ(0).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
    static class TiltCard extends LinearLayout {
        float x,y;
        TiltCard(Context c){super(c);setOrientation(VERTICAL);setCameraDistance(dp(c,1100));}
        @Override public boolean dispatchTouchEvent(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();if(isClickable())tilt(this,x,y);break;
                case MotionEvent.ACTION_MOVE:if(Math.abs(e.getY()-y)>dp(getContext(),12)||Math.abs(e.getX()-x)>dp(getContext(),12))release(this);break;
                case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:release(this);break;
                default:break;
            }
            return super.dispatchTouchEvent(e);
        }
    }
    static Drawable hero(Context c){return new Panel(c);}
    static final class Panel extends Drawable {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final float density;
        Panel(Context c){density=c.getResources().getDisplayMetrics().density;}
        @Override public void draw(Canvas c){
            RectF r=new RectF(getBounds());r.inset(.5f*density,.5f*density);float rr=18*density;Path clip=new Path();clip.addRoundRect(r,rr,rr,Path.Direction.CW);c.save();c.clipPath(clip);
            p.setStyle(Paint.Style.FILL);p.setShader(new LinearGradient(r.left,r.top,r.right,r.bottom,new int[]{0xff2c2624,0xff1d1b1a,0xff121111},new float[]{0,.52f,1},Shader.TileMode.CLAMP));c.drawRect(r,p);
            p.setShader(new RadialGradient(r.right,r.top,Math.max(1,r.width()*.83f),new int[]{0x80e52812,0x29a92918,0x00e52812},null,Shader.TileMode.CLAMP));c.drawRect(r,p);p.setShader(null);
            // Etched diagonal track-lines in the upper-right, not behind the text.
            p.setColor(0x13ffffff);p.setStrokeWidth(density);for(int i=0;i<6;i++){float x=r.right-r.width()*.25f+i*8*density;c.drawLine(x,r.top,x-42*density,r.top+42*density,p);}
            p.setColor(RED);c.drawRoundRect(new RectF(r.left+13*density,r.top,r.left+70*density,r.top+2.5f*density),2*density,2*density,p);
            c.restore();p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(density);p.setColor(0xff65352e);c.drawRoundRect(r,rr,rr,p);p.setStyle(Paint.Style.FILL);
        }
        @Override public void getOutline(Outline o){o.setRoundRect(getBounds(),18*density);}
        @Override public void setAlpha(int a){} @Override public void setColorFilter(ColorFilter f){} @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
