package com.apex.racehub;
import android.content.Context;
import android.graphics.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

final class CarMedia {
    static JSONObject catalog;
    static synchronized JSONObject get(Context c,int year,String chassis){
        if(catalog==null)try{catalog=new JSONObject(DataStore.read(c.getAssets().open("data/car_photo_catalog.json")));}catch(Exception e){catalog=new JSONObject();}
        JSONObject r=catalog.optJSONObject(year+":"+chassis);if(r==null)r=catalog.optJSONObject("reference:"+chassis);return r==null?new JSONObject():r;
    }
    static JSONObject photo(JSONObject media){return media.optJSONObject("photo");}
    static Bitmap cutout(Context c,JSONObject photo){
        String asset=photo.optString("cutoutAsset");
        if(!asset.matches("(?:clock_cars/[a-z_]+|car_cutouts/(?:[0-9]{4}|reference)_[a-z0-9-]+)\\.webp"))return null;
        try(InputStream in=c.getAssets().open(asset)){return BitmapFactory.decodeStream(in);}catch(Exception ignored){return null;}
    }
    static Bitmap bitmap(Context c,JSONObject photo,boolean online){
        String asset=photo.optString("asset");
        try{
            if(asset.startsWith("media_offline/car_"))try(InputStream in=c.getAssets().open(asset)){return BitmapFactory.decodeStream(in);}
            String local=photo.optString("photoAsset");
            if(local.matches("car_photos/reference_[a-z0-9-]+\\.webp"))try(InputStream in=c.getAssets().open(local)){return BitmapFactory.decodeStream(in);}catch(IOException ignored){}
            String url=photo.optString("image");if(url.isEmpty()||!url.startsWith("https://upload.wikimedia.org/"))return null;
            File cache=new File(c.getCacheDir(),"car-photo-"+Integer.toHexString(url.hashCode())+".jpg");
            if(cache.isFile()){Bitmap b=decode(cache);if(b!=null)return b;cache.delete();}
            if(!online)return null;
            HttpURLConnection h=ArchiveDb.connection(url,12000);h.setInstanceFollowRedirects(false);
            File temp=File.createTempFile("car-photo-", ".tmp",c.getCacheDir());
            try {
                if(h.getResponseCode()!=200)return null;
                try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(temp)){
                    byte[] bytes=new byte[16384];int n,total=0;while((n=in.read(bytes))!=-1){total+=n;if(total>8*1024*1024||Thread.currentThread().isInterrupted())return null;out.write(bytes,0,n);}
                }
                Bitmap b=decode(temp);if(b!=null)temp.renameTo(cache);return b;
            }finally{h.disconnect();temp.delete();}
        }catch(Exception e){return null;}
    }
    static Bitmap decode(File f){BitmapFactory.Options p=new BitmapFactory.Options();p.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.getAbsolutePath(),p);if(p.outWidth<=0||p.outHeight<=0)return null;p.inSampleSize=1;while(Math.max(p.outWidth,p.outHeight)/p.inSampleSize>1600)p.inSampleSize*=2;p.inJustDecodeBounds=false;return BitmapFactory.decodeFile(f.getAbsolutePath(),p);}
}
