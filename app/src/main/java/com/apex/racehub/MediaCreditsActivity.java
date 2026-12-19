package com.apex.racehub;
import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class MediaCreditsActivity extends Activity {
    static void open(Context c){c.startActivity(new Intent(c,MediaCreditsActivity.class));}
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    void link(LinearLayout x,String title,String url){if(url==null||url.isEmpty()||!url.startsWith("https://")&&!url.startsWith("http://"))return;TextView t=text(title+"  ↗",12,0xffff705c,true);t.setPadding(0,dp(4),0,dp(5));t.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception ignored){}});x.addView(t);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().setStatusBarColor(RaceStyle.BG);getWindow().setNavigationBarColor(RaceStyle.BG);
        ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setBackgroundColor(RaceStyle.BG);body.setPadding(dp(18),dp(18),dp(18),dp(25));scroll.addView(body);setContentView(scroll);
        TextView back=text("‹  Back",16,0xfff4f6fa,true);back.setPadding(0,0,0,dp(18));back.setOnClickListener(v->finish());body.addView(back);body.addView(text("Data & media credits",26,0xfff4f6fa,true));
        body.addView(text("Historical archive: F1DB contributors, "+ArchiveDb.tag()+". Transformed from CC BY 4.0 data; recorded seasons from 1950.",13,RaceStyle.MUTED,false));link(body,"F1DB release","https://github.com/f1db/f1db/releases/tag/"+ArchiveDb.tag());link(body,"CC BY 4.0 license","https://creativecommons.org/licenses/by/4.0/");
        body.addView(text("Live published classifications: Jolpica F1. Schedule fallback: Formula1.com. Official team marks, portraits and car renders may be held in the app’s existing on-device cache. User-supplied personal media is identified separately below.",13,RaceStyle.MUTED,false));link(body,"Jolpica","https://api.jolpi.ca/docs/");link(body,"Official F1 media","https://www.formula1.com/en/drivers");
        body.addView(text("Portrait studio",19,0xfff4f6fa,true));body.addView(text("Transparent driver cutouts use the original reusable photos with Google MediaPipe Selfie Segmentation (Apache 2.0), processed locally. Existing transparent media is preserved. Logo display derivatives can crop wordmarks and adapt dark neutral lettering without inventing team branding. Masks are estimates and may retain some background.",12,RaceStyle.MUTED,false));link(body,"MediaPipe model card","https://storage.googleapis.com/mediapipe-assets/Model%20Card%20MediaPipe%20Selfie%20Segmentation.pdf");body.addView(text("Team emblems",19,0xfff4f6fa,true));body.addView(text("Eleven transparent emblems cropped without upscaling from the logo sheet supplied by the app user. Team marks remain the property of their respective owners. No redistribution license is asserted.",13,RaceStyle.MUTED,false));body.addView(text("Country flags",19,0xfff4f6fa,true));body.addView(text("Flag Icons by Panayiotis Lipiridis and contributors, MIT. Flags represent the circuit host country.",12,RaceStyle.MUTED,false));link(body,"Flag Icons source","https://github.com/lipis/flag-icons");body.addView(text("Bundled offline images",19,0xfff4f6fa,true));
        JSONObject cat;try{cat=new JSONObject(DataStore.read(getAssets().open("data/offline_media_credits.json")));}catch(Exception e){cat=new JSONObject();}
        ArrayList<String> keys=new ArrayList<>();Iterator<String> it=cat.keys();while(it.hasNext())keys.add(it.next());Collections.sort(keys);
        for(String key:keys){JSONObject v=DataStore.obj(cat,key);View rule=new View(this);rule.setBackgroundColor(RaceStyle.LINE);body.addView(rule,new LinearLayout.LayoutParams(-1,dp(1)));TextView title=text(key.replace(':',' ').replace('_',' '),14,0xffeaf0fb,true);title.setPadding(0,dp(11),0,dp(3));body.addView(title);
            body.addView(text(v.optString("file")+"\nCreator: "+v.optString("artist","Unknown")+"\n"+v.optString("license")+" · "+v.optString("modifications")+(v.has("clockModifications")?"\nClock: "+v.optString("clockModifications"):""),12,RaceStyle.MUTED,false));
            if(v.optString("license").equals("OGL 3"))body.addView(text("Contains public sector information licensed under the Open Government Licence v3.0.",11,RaceStyle.MUTED,false));
            link(body,"Original file",v.optString("url"));link(body,"License",v.optString("licenseUrl"));
        }
        body.addView(text("Season-specific bundled media",19,0xfff4f6fa,true));
        JSONObject seasonal;try{seasonal=new JSONObject(DataStore.read(getAssets().open("data/season_media_catalog.json")));}catch(Exception e){seasonal=new JSONObject();}
        // A separate user-media manifest preserves the original licensed catalogue and
        // accurately credits only the selected asset shown for a season/constructor.
        try{JSONObject personal=new JSONObject(DataStore.read(getAssets().open("data/user_season_media_catalog.json")));for(Iterator<String> k=personal.keys();k.hasNext();){String key=k.next();seasonal.put(key,personal.getJSONObject(key));}}catch(Exception ignored){}
        body.addView(text("Personal media: reviewed crops from user-supplied sheets, with original creator and redistribution rights unverified. Alternate-era wordmarks are identified in the evidence.",12,RaceStyle.MUTED,false));
        ArrayList<String> seasonKeys=new ArrayList<>();for(Iterator<String> k=seasonal.keys();k.hasNext();)seasonKeys.add(k.next());Collections.sort(seasonKeys);
        for(String key:seasonKeys){JSONObject v=DataStore.obj(seasonal,key);body.addView(text(key.replace(':',' ')+" · "+v.optString("kind"),14,0xffeaf0fb,true));body.addView(text(v.optString("title")+"\nCreator: "+v.optString("author")+" · "+v.optString("license")+"\n"+v.optString("evidence")+(v.optBoolean("userSupplied")?"\nSupplied sheet: "+v.optString("sourceSheet")+" · "+v.optInt("sourceYear")+(v.optInt("sourceCell")>0?" · cell "+v.optInt("sourceCell"):" · standalone mark"):"")+"\n"+v.optString("modifications"),12,RaceStyle.MUTED,false));link(body,"Original file",v.optString("source"));link(body,"License",v.optString("licenseUrl"));link(body,"Historical team article",v.optString("revisionUrl"));}
        body.addView(text("Historical reference archive",19,0xfff4f6fa,true));
        body.addView(text("Reviewed seasons use supplied portraits and verified exact artwork only. Alternate-year/team references are labelled; missing portraits stay placeholders. Automatic headshots are disabled for seasons with supplied sheets and remain available only for unreviewed historical seasons. Official portraits require authorization for reuse.",12,RaceStyle.MUTED,false));
        JSONObject historic;try{historic=new JSONObject(DataStore.read(getAssets().open("data/historical_media_catalog.json")));}catch(Exception e){historic=new JSONObject();}
        ArrayList<String> historicalKeys=new ArrayList<>();for(Iterator<String> k=historic.keys();k.hasNext();)historicalKeys.add(k.next());Collections.sort(historicalKeys);
        for(String k:historicalKeys){JSONObject v=DataStore.obj(historic,k);body.addView(text(v.optString("title")+" · "+v.optString("license"),14,0xffeaf0fb,true));body.addView(text(v.optString("author")+" · "+v.optString("evidence")+(v.optBoolean("userSupplied")?"\nSupplied sheet: "+v.optString("sourceSheet")+" · "+v.optInt("sourceYear")+(v.optInt("sourceCell")>0?" · cell "+v.optInt("sourceCell"):" · standalone mark"):"")+"\n"+v.optString("modifications"),12,RaceStyle.MUTED,false));link(body,"Original file",v.optString("source"));link(body,"License",v.optString("licenseUrl"));}
        body.addView(text("Historical headshots (unreviewed seasons only)",19,0xfff4f6fa,true));
        try{JSONObject heads=new JSONObject(DataStore.read(getAssets().open("data/pre2016_headshots.json")));ArrayList<String> ids=new ArrayList<>();for(Iterator<String> i=heads.keys();i.hasNext();)ids.add(i.next());Collections.sort(ids);
            for(String id:ids){JSONObject ref=DataStore.obj(heads,id);body.addView(text(id.replace("driver:","")+" · "+ref.optString("license"),14,0xffeaf0fb,true));body.addView(text(ref.optString("title")+" · "+ref.optString("author")+" · "+ref.optInt("sourceYear")+"\n"+ref.optString("evidence")+"\n"+ref.optString("modifications"),12,RaceStyle.MUTED,false));link(body,"Reference source",ref.optString("source"));link(body,"License",ref.optString("licenseUrl"));}}
        catch(Exception ignored){}
        body.addView(text("Pre-2000 constructor reference selection",19,0xfff4f6fa,true));
        body.addView(text("One selected reference logo per constructor for all its pre-2000 seasons. A reference may come from a different era; unavailable marks are left blank.",12,RaceStyle.MUTED,false));
        try{JSONObject heritage=new JSONObject(DataStore.read(getAssets().open("data/heritage_logo_catalog.json")));ArrayList<String> ids=new ArrayList<>();for(Iterator<String> i=heritage.keys();i.hasNext();)ids.add(i.next());Collections.sort(ids);
            for(String id:ids){JSONObject team=DataStore.obj(heritage,id);JSONObject ref=DataStore.obj(team,"canonicalReference");if(ref.has("asset")){body.addView(text(team.optString("name")+" · "+ref.optString("license"),14,0xffeaf0fb,true));body.addView(text(ref.optString("author")+" · "+ref.optString("evidence")+"\n"+ref.optString("modifications"),12,RaceStyle.MUTED,false));link(body,"Reference source",ref.optString("source"));}}
        }catch(Exception ignored){}
        body.addView(text("Automatically discovered media",19,0xfff4f6fa,true));
        body.addView(text("Wikimedia Commons · reusable licenses only. Full uniform portraits require a curated season/team match. Neutral headshots may appear only in unreviewed historical seasons; never in supplied-sheet seasons. Logo discovery prefers dated team artwork; historical identity references are labelled as such. Unavailable pre-2000 logos are left blank; newer missing logos fall back to initials. Existing verified 2026 portrait cache is kept for 2026 only.",12,RaceStyle.MUTED,false));
        for(java.util.Map.Entry<String,?> e:getSharedPreferences("apex_discovered_media",0).getAll().entrySet())if(e.getKey().startsWith("credit:"))try{
            JSONObject v=new JSONObject(String.valueOf(e.getValue()));body.addView(text(v.optString("title")+" · "+v.optString("license"),14,0xffeaf0fb,true));body.addView(text(v.optString("author")+" · "+v.optString("evidence","Legacy media"),12,RaceStyle.MUTED,false));link(body,"Original file",v.optString("source"));link(body,"License",v.optString("licenseUrl"));
        }catch(Exception ignored){}
    }
}
