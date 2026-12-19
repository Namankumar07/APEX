package com.apex.racehub;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.widget.ImageView;
import org.json.JSONObject;
import java.util.*;
import java.io.*;
/** Flags are keyed by the physical circuit country, rather than the race's marketing name. */
final class CountryFlags {
    static JSONObject codes,raceCountries;static final android.util.LruCache<String,Bitmap> cache=new android.util.LruCache<>(44);
    static String country(JSONObject race){return DataStore.str(DataStore.obj(DataStore.obj(race,"Circuit"),"Location"),"country");}
    static String iso(Context c,String name){
        if(codes==null){try{codes=new JSONObject(DataStore.read(c.getAssets().open("data/country_codes.json")));}catch(Exception e){codes=new JSONObject();}}
        return codes.optString(name.trim().toLowerCase(Locale.ROOT),"");
    }
    static String historicCountry(Context c,int year,int round){if(raceCountries==null)try{raceCountries=new JSONObject(DataStore.read(c.getAssets().open("data/race_countries.json")));}catch(Exception e){raceCountries=new JSONObject();}return raceCountries.optString(year+"/"+round,"");}
    static Bitmap image(Context c,String country){String code=iso(c,country);if(code.isEmpty())return null;Bitmap b=cache.get(code);if(b!=null)return b;try(InputStream in=c.getAssets().open("flags/"+code+".png")){b=BitmapFactory.decodeStream(in);if(b!=null)cache.put(code,b);return b;}catch(IOException e){return null;}}
    static ImageView view(Context c,String country){ImageView v=new ImageView(c);v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setContentDescription(country+" flag");Bitmap b=image(c,country);if(b!=null){v.setImageBitmap(b);GradientDrawable g=new GradientDrawable();g.setColor(0xff242322);g.setCornerRadius(RaceStyle.dp(c,4));v.setBackground(g);v.setClipToOutline(true);}else v.setImageResource(R.drawable.ic_team_placeholder);return v;}
}
