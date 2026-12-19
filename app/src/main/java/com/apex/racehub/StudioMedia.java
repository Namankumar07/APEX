package com.apex.racehub;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;
import org.tensorflow.lite.Interpreter;

/** Offline, non-generative foreground extraction and dark-mode logo treatment.
 * Originals and exact/alternate season identity are never overwritten. */
final class StudioMedia {
    static final int N=256;
    final Context context;final File dir;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final Handler main=new Handler(Looper.getMainLooper());
    final Set<String> pending=new HashSet<>();
    final Map<String,ArrayList<MediaAssets.Ready>> waiters=new HashMap<>();
    final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(16*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    Interpreter model;boolean unavailable=false;
    StudioMedia(Context c){context=c;dir=new File(c.getFilesDir(),"apex_studio_v1");dir.mkdirs();}
    static boolean transparent(Bitmap b){
        if(!b.hasAlpha())return false;int n=0;
        for(int y=0;y<8;y++)for(int x=0;x<8;x++)if(Color.alpha(b.getPixel(x*(b.getWidth()-1)/7,y*(b.getHeight()-1)/7))<220)n++;
        return n>=2;
    }
    String fingerprint(String key,Bitmap b){
        long h=0xcbf29ce484222325L;
        for(int y=0;y<12;y++)for(int x=0;x<12;x++){h^=b.getPixel(x*(b.getWidth()-1)/11,y*(b.getHeight()-1)/11);h*=0x100000001b3L;}
        return Integer.toHexString(key.hashCode())+"_"+Long.toHexString(h)+"_"+b.getWidth()+"x"+b.getHeight();
    }
    Bitmap peek(String key,Bitmap raw){
        if(raw==null||!isMedia(key)||key.startsWith("driver:")&&transparent(raw))return raw;
        String id=fingerprint(key,raw);Bitmap b=cache.get(id);if(b!=null)return b;
        File f=new File(dir,id+".webp");
        if(f.isFile()){b=BitmapFactory.decodeFile(f.getPath());if(b!=null){cache.put(id,b);return b;}}
        return raw;
    }
    static boolean isMedia(String k){return k.startsWith("driver:")||k.startsWith("logo:");}
    void prepare(String key,Bitmap raw,boolean racePhoto,MediaAssets.Ready cb){
        if(raw==null||racePhoto||!isMedia(key)||key.startsWith("driver:")&&transparent(raw))return;
        final String id=fingerprint(key,raw);Bitmap prior=cache.get(id);
        if(prior==null){File f=new File(dir,id+".webp");if(f.isFile()){prior=BitmapFactory.decodeFile(f.getPath());if(prior!=null)cache.put(id,prior);}}
        if(prior!=null){final Bitmap done=prior;if(done!=raw)main.post(()->cb.onReady(done));return;}
        synchronized(pending){
            ArrayList<MediaAssets.Ready> callbacks=waiters.get(id);if(callbacks!=null){callbacks.add(cb);return;}
            callbacks=new ArrayList<>();callbacks.add(cb);waiters.put(id,callbacks);pending.add(id);
        }
        worker.execute(()->{
            Bitmap result=raw;
            try{
                result=key.startsWith("driver:")?portrait(raw):key.endsWith(":ferrari")?raw:logo(raw);
                if(result==null)result=raw;
                if(result!=raw){File f=new File(dir,id+".webp"),tmp=new File(dir,id+".tmp");
                    try(FileOutputStream out=new FileOutputStream(tmp)){result.compress(Bitmap.CompressFormat.WEBP,94,out);}
                    if(!tmp.renameTo(f))tmp.delete();
                }
            }catch(Exception|LinkageError error){result=raw;}
            cache.put(id,result);final Bitmap shown=result;
            ArrayList<MediaAssets.Ready> callbacks;
            synchronized(pending){pending.remove(id);callbacks=waiters.remove(id);}
            if(shown!=raw&&callbacks!=null)main.post(()->{for(MediaAssets.Ready action:callbacks)action.onReady(shown);});
        });
    }
    private Interpreter model()throws IOException{
        if(unavailable)return null;if(model!=null)return model;
        try(InputStream in=context.getAssets().open("models/selfie_segmenter.tflite");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            ByteBuffer bytes=ByteBuffer.allocateDirect(out.size()).order(ByteOrder.nativeOrder());bytes.put(out.toByteArray()).rewind();
            model=new Interpreter(bytes,new Interpreter.Options().setNumThreads(2));model.allocateTensors();return model;
        }catch(RuntimeException|LinkageError e){unavailable=true;return null;}
    }
    synchronized Bitmap portrait(Bitmap source)throws IOException{
        Interpreter network=model();if(network==null)return source;
        Bitmap scaled=Bitmap.createScaledBitmap(source,N,N,true);int[] pixels=new int[N*N];scaled.getPixels(pixels,0,N,0,0,N,N);
        ByteBuffer in=ByteBuffer.allocateDirect(N*N*3*4).order(ByteOrder.nativeOrder()),out=ByteBuffer.allocateDirect(N*N*4).order(ByteOrder.nativeOrder());
        for(int p:pixels){in.putFloat(Color.red(p)/255f);in.putFloat(Color.green(p)/255f);in.putFloat(Color.blue(p)/255f);}in.rewind();network.run(in,out);out.rewind();
        float[] prob=new float[N*N];out.asFloatBuffer().get(prob);
        // Keep the most centrally prominent connected subject.
        int[] component=new int[N*N],queue=new int[N*N];int winner=0,nWinner=0,id=0;float best=0;
        for(int i=0;i<prob.length;i++)if(prob[i]>=.5f&&component[i]==0){
            id++;int head=0,tail=0;queue[tail++]=i;component[i]=id;float score=0;
            while(head<tail){int q=queue[head++],x=q%N,y=q/N;int dx=x-N/2,dy=y-106;score+=(float)Math.exp(-(dx*dx+dy*dy)/12800.0);
                if(x>0)tail=visit(q-1,id,tail,component,queue,prob);
                if(x<N-1)tail=visit(q+1,id,tail,component,queue,prob);
                if(y>0)tail=visit(q-N,id,tail,component,queue,prob);
                if(y<N-1)tail=visit(q+N,id,tail,component,queue,prob);
            }
            if(score>best){best=score;winner=id;nWinner=tail;}
        }
        if(nWinner<N*N*.09||nWinner>N*N*.97)return source;
        int[] mask=new int[N*N];int left=N,top=N,right=0,bottom=0;
        for(int i=0;i<prob.length;i++){int x=i%N,y=i/N;boolean nearby=false;
            for(int yy=Math.max(0,y-2);yy<=Math.min(N-1,y+2)&&!nearby;yy++)for(int xx=Math.max(0,x-2);xx<=Math.min(N-1,x+2);xx++)if(component[yy*N+xx]==winner){nearby=true;break;}
            int alpha=nearby?Math.round(255*Math.max(0,Math.min(1,(prob[i]-.26f)/.56f))):0;
            mask[i]=Color.argb(alpha,255,255,255);if(alpha>10){left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x+1);bottom=Math.max(bottom,y+1);}
        }
        if(right<=left||bottom<=top)return source;
        Bitmap matte=Bitmap.createBitmap(mask,N,N,Bitmap.Config.ARGB_8888);
        Bitmap base=source.copy(Bitmap.Config.ARGB_8888,true);Canvas cb=new Canvas(base);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));cb.drawBitmap(matte,null,new Rect(0,0,base.getWidth(),base.getHeight()),p);p.setXfermode(null);
        Rect crop=new Rect(Math.max(0,left*base.getWidth()/N),Math.max(0,top*base.getHeight()/N),Math.min(base.getWidth(),(right*base.getWidth()+N-1)/N),Math.min(base.getHeight(),(bottom*base.getHeight()+N-1)/N));
        Bitmap canvas=Bitmap.createBitmap(512,576,Bitmap.Config.ARGB_8888);float scale=Math.min(488f/crop.width(),562f/crop.height());
        float w=crop.width()*scale,h=crop.height()*scale;new Canvas(canvas).drawBitmap(base,crop,new RectF((512-w)/2,576-h,(512+w)/2,576),p);return canvas;
    }
    /** Detect a genuine face, then retain hair and the face above the chin. Never show a
     * guessed crop of a suit; uncertain detection returns null. Uses Android's local detector. */
    Bitmap neutral(Bitmap source)throws IOException{
        Bitmap matte=transparent(source)?source:portrait(source);
        if(matte==null||!transparent(matte))return null;
        int w=matte.getWidth(),h=matte.getHeight();int sw=Math.min(480,w)&~1;if(sw<64)return null;
        int sh=Math.max(1,Math.round(h*(sw/(float)w)));
        Bitmap scan=Bitmap.createBitmap(sw,sh,Bitmap.Config.RGB_565);
        Canvas canvas=new Canvas(scan);canvas.drawColor(0xff707070);canvas.drawBitmap(matte,null,new Rect(0,0,sw,sh),new Paint(Paint.FILTER_BITMAP_FLAG));
        android.media.FaceDetector.Face[] faces=new android.media.FaceDetector.Face[4];
        int count=new android.media.FaceDetector(sw,sh,faces.length).findFaces(scan,faces);
        if(count!=1)return null;
        PointF eyes=new PointF();float best=0;Rect area=null;
        for(int i=0;i<count;i++){
            android.media.FaceDetector.Face face=faces[i];if(face==null||face.confidence()<.55f)continue;
            face.getMidPoint(eyes);float d=face.eyesDistance();if(d<12||eyes.y>sh*.66f)continue;
            float score=d*face.confidence()*(1-Math.abs(eyes.x-sw/2f)/sw);if(score<=best)continue;
            float sx=w/(float)sw,sy=h/(float)sh;
            int l=Math.max(0,(int)((eyes.x-1.30f*d)*sx)),r=Math.min(w,(int)((eyes.x+1.30f*d)*sx));
            int t=Math.max(0,(int)((eyes.y-.85f*d)*sy)),b=Math.min(h,(int)((eyes.y+1.15f*d)*sy));
            if(r-l<36||b-t<36)continue;best=score;area=new Rect(l,t,r,b);
        }
        if(area==null)return null;
        Bitmap head=Bitmap.createBitmap(matte,area.left,area.top,area.width(),area.height());
        return MediaAssets.limit(head,320);
    }
    static int visit(int i,int id,int tail,int[] comp,int[] queue,float[] prob){if(comp[i]==0&&prob[i]>=.5f){comp[i]=id;queue[tail++]=i;}return tail;}
    static boolean near(int a,int b){return Math.abs(Color.red(a)-Color.red(b))<24&&Math.abs(Color.green(a)-Color.green(b))<24&&Math.abs(Color.blue(a)-Color.blue(b))<24;}
    static int logoVisit(int i,int bg,int tail,int[] p,boolean[] seen,int[] q){if(!seen[i]&&near(p[i],bg)){seen[i]=true;q[tail++]=i;}return tail;}
    static Bitmap logo(Bitmap source){
        // Keep brand colours. Only adapt very dark neutral lettering for a dark background.
        Bitmap b=MediaAssets.limit(source,640);int w=b.getWidth(),h=b.getHeight();int[] p=new int[w*h];b.getPixels(p,0,w,0,0,w,h);
        boolean hasAlpha=false;for(int pixel:p)if(Color.alpha(pixel)<220){hasAlpha=true;break;}
        if(!hasAlpha){
            // Remove only a verified uniform neutral background connected to the border.
            int bg=p[0],hi=Math.max(Color.red(bg),Math.max(Color.green(bg),Color.blue(bg))),lo=Math.min(Color.red(bg),Math.min(Color.green(bg),Color.blue(bg)));
            if(hi-lo>12||!(lo>230||hi<25)||!near(p[w-1],bg)||!near(p[(h-1)*w],bg)||!near(p[p.length-1],bg))return source;
            boolean[] seen=new boolean[p.length];int[] queue=new int[p.length];int head=0,tail=0;
            for(int x=0;x<w;x++){tail=logoVisit(x,bg,tail,p,seen,queue);tail=logoVisit((h-1)*w+x,bg,tail,p,seen,queue);}
            for(int y=0;y<h;y++){tail=logoVisit(y*w,bg,tail,p,seen,queue);tail=logoVisit(y*w+w-1,bg,tail,p,seen,queue);}
            while(head<tail){int i=queue[head++],x=i%w,y=i/w;if(x>0)tail=logoVisit(i-1,bg,tail,p,seen,queue);if(x<w-1)tail=logoVisit(i+1,bg,tail,p,seen,queue);if(y>0)tail=logoVisit(i-w,bg,tail,p,seen,queue);if(y<h-1)tail=logoVisit(i+w,bg,tail,p,seen,queue);}
            if(tail<p.length*.12||tail>p.length*.95)return source;for(int i=0;i<p.length;i++)if(seen[i])p[i]=0;
        }
        int l=w,t=h,r=0,bot=0;boolean changed=!hasAlpha;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int i=y*w+x,c=p[i],a=Color.alpha(c);if(a<=5)continue;l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x+1);bot=Math.max(bot,y+1);
            int red=Color.red(c),green=Color.green(c),blue=Color.blue(c),hi=Math.max(red,Math.max(green,blue)),lo=Math.min(red,Math.min(green,blue));
            if(hi<115&&hi-lo<28){int v=240-(red+green+blue)/12;p[i]=Color.argb(a,v,v,v);changed=true;}
        }
        if(r<=l||bot<=t)return source;
        if(!changed&&l==0&&t==0&&r==w&&bot==h)return source;
        Bitmap tinted=Bitmap.createBitmap(p,w,h,Bitmap.Config.ARGB_8888);return Bitmap.createBitmap(tinted,l,t,r-l,bot-t);
    }
}
