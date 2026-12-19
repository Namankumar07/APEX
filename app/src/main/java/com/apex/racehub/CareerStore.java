package com.apex.racehub;
import android.content.Context;
import org.json.*;
import java.util.*;

final class CareerStore {
    static CareerStore singleton;
    final JSONObject root,drivers;
    final int first,last;final int generation;final android.util.LruCache<String,JSONObject> entries=new android.util.LruCache<>(8);
    static synchronized CareerStore of(Context c){
        if(singleton==null||singleton.generation!=ArchiveDb.generation)singleton=new CareerStore(c.getApplicationContext());return singleton;
    }
    CareerStore(Context c){
        JSONObject j;try{j=new JSONObject(DataStore.read(c.getAssets().open("data/career_archive.json")));}catch(Exception e){j=new JSONObject();}
        root=j;generation=ArchiveDb.generation;drivers=ArchiveDb.ready()?ArchiveDb.index():DataStore.obj(j,"drivers");first=ArchiveDb.ready()?ArchiveDb.first:j.optInt("from",2001);last=ArchiveDb.ready()?ArchiveDb.last:j.optInt("through",2026);
    }
    static final String[] KEYS={"entries","starts","wins","podiums","poles","fastestLaps","sprintStarts","sprintWins","dotd","grandSlams","laps","titles"};
    static final class Stats{
        final Map<String,Integer> counts=new LinkedHashMap<>();double points,earnedPoints;int seasons;
        Stats(){for(String k:KEYS)counts.put(k,0);}
        int get(String k){Integer n=counts.get(k);return n==null?0:n;}
        double winRate(){return get("starts")==0?0:100.0*get("wins")/get("starts");}
        double podiumRate(){return get("starts")==0?0:100.0*get("podiums")/get("starts");}
        double pointsPerStart(){return get("starts")==0?0:points/get("starts");}
    }
    static Stats between(JSONObject entry,int start,int end){
        Stats s=new Stats();JSONArray years=DataStore.arr(entry,"seasons");
        if(start>end)throw new IllegalArgumentException("start year after end year");
        for(int i=0;i<years.length();i++){
            JSONObject season=DataStore.at(years,i);int y=season.optInt("year");
            if(y<start||y>end)continue;
            s.seasons++;s.points+=season.optDouble("points",0);s.earnedPoints+=season.optDouble("earnedPoints",0);
            for(String k:KEYS)s.counts.put(k,s.get(k)+season.optInt(k,0));
        }
        return s;
    }
    JSONObject header(String id){JSONObject h=DataStore.obj(drivers,id);if(h.length()==0&&ArchiveDb.ready())h=DataStore.obj(drivers,ArchiveDb.driverId(ArchiveDb.resolve(id)));return h;}
    JSONObject entry(String id){JSONObject h=header(id);if(h.length()==0||!ArchiveDb.ready())return h;JSONObject cached=entries.get(id);if(cached==null){cached=ArchiveDb.career(id,h);entries.put(id,cached);}return cached;}
    boolean active(String id){return header(id).optBoolean("activeRoster");}
    JSONObject driver(String id){return DataStore.obj(header(id),"driver");}
    String name(String id){return DataStore.driverName(driver(id));}
    String team(String id){return DataStore.str(header(id),"currentTeam");}
    String teamId(String id){return DataStore.str(header(id),"currentTeamId");}
    static JSONObject season(JSONObject entry,int year){
        JSONArray seasons=DataStore.arr(entry,"seasons");
        for(int i=0;i<seasons.length();i++){JSONObject s=DataStore.at(seasons,i);if(s.optInt("year")==year)return s;}return null;
    }
    int firstSeason(String id){JSONArray s=DataStore.arr(entry(id),"seasons");return DataStore.at(s,0).optInt("year",first);}
    static String teams(JSONObject s){JSONArray a=DataStore.arr(s,"teams");ArrayList<String> x=new ArrayList<>();for(int j=0;j<a.length();j++)x.add(a.optString(j));return android.text.TextUtils.join(" / ",x);}
    ArrayList<String> ids(){ArrayList<String> ids=new ArrayList<>();Iterator<String> it=drivers.keys();while(it.hasNext())ids.add(it.next());ids.sort((a,b)->{
        boolean aa=active(a),bb=active(b);if(aa!=bb)return aa?-1:1;return name(a).compareToIgnoreCase(name(b));});return ids;}
}
