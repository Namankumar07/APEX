package com.apex.racehub;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class DataStore {
    static final String BASE="https://api.jolpi.ca/ergast/f1/";
    static final int SNAPSHOT_YEAR=2026;
    static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    final Context c; final SharedPreferences p; private long sourceUnavailableUntil;
    DataStore(Context c){this.c=c.getApplicationContext();p=this.c.getSharedPreferences("apex_data_v1",Context.MODE_PRIVATE);ArchiveDb.initIds(this.c);}
    static JSONObject obj(JSONObject j,String k){JSONObject a=j==null?null:j.optJSONObject(k);return a==null?new JSONObject():a;}
    static JSONArray arr(JSONObject j,String k){JSONArray a=j==null?null:j.optJSONArray(k);return a==null?new JSONArray():a;}
    static JSONObject at(JSONArray a,int i){JSONObject j=a.optJSONObject(i);return j==null?new JSONObject():j;}
    static String str(JSONObject j,String key){return j==null?"":j.optString(key,"");}
    static String read(InputStream in) throws IOException{
        try(InputStream x=in; ByteArrayOutputStream o=new ByteArrayOutputStream()){
            byte[] b=new byte[16384];int n;while((n=x.read(b))!=-1)o.write(b,0,n);return new String(o.toByteArray(),StandardCharsets.UTF_8);
        }
    }
    JSONObject asset(String endpoint){
        for(String prefix:new String[]{"","f1db_"})try{return new JSONObject(read(c.getAssets().open("data/"+prefix+endpoint.replace('/','_')+".json")));}catch(Exception ignored){}
        return new JSONObject();
    }
    JSONObject get(String endpoint){
        JSONObject built=asset(endpoint);
        JSONObject archive=ArchiveDb.get(endpoint);
        if(total(archive)>0&&(total(built)==0||ArchiveDb.compare(ArchiveDb.tag(),ArchiveDb.BUNDLED)>0&&!endpoint.endsWith("/testing")&&!(endpoint.equals("2027/races")&&sessionCount(built)>sessionCount(archive))))built=archive;
        String cached=p.getString("json:"+endpoint,null);
        if(cached!=null)try{JSONObject j=new JSONObject(cached);if(endpoint.equals("2027/races")&&(races(j).length()<races(built).length()||sessionCount(j)<sessionCount(built)))return built;if(total(j)>0||total(built)==0){
            if(endpoint.endsWith("standings")&&total(built)>0&&parseRound(standingsRound(built))>parseRound(standingsRound(j)))return built;
            if(endpoint.endsWith("/races")&&races(built).length()>races(j).length())return built;
            if(endpoint.contains("/last/")&&parseRound(str(at(races(built),0),"round"))>parseRound(str(at(races(j),0),"round")))return built;
            return j;}}catch(Exception ignored){}
        if(total(built)>0||built.has("APEXSource"))return built;
        String[] parts=endpoint.split("/");
        if(parts.length==3&&!parts[1].equals("last")){
            JSONObject last=asset(parts[0]+"/last/"+parts[2]);JSONArray rs=races(last);
            if(rs.length()>0&&parts[1].equals(str(at(rs,0),"round")))return last;
        }
        return built;
    }
    static int parseRound(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
    static int total(JSONObject j){return obj(j,"MRData").optInt("total",0);}
    static JSONArray races(JSONObject j){return arr(obj(obj(j,"MRData"),"RaceTable"),"Races");}
    static JSONArray standings(JSONObject j,boolean drivers){
        JSONArray l=arr(obj(obj(j,"MRData"),"StandingsTable"),"StandingsLists");
        JSONArray a=arr(at(l,0),drivers?"DriverStandings":"ConstructorStandings");for(int i=0;i<a.length();i++)registerEntry(at(a,i));return a;
    }
    static String standingsRound(JSONObject j){
        return str(at(arr(obj(obj(j,"MRData"),"StandingsTable"),"StandingsLists"),0),"round");
    }
    long fetched(String ep){return p.getLong("at:"+ep,0);}
    String source(String ep){
        JSONObject data=get(ep);if(data.has("APEXSource")){String label=data.optString("APEXSource");return label;}
        if(fetched(ep)>0)return "Jolpica F1 · "+DateTimeFormatter.ofPattern("d MMM, HH:mm",Locale.UK).withZone(IST).format(Instant.ofEpochMilli(fetched(ep)))+" IST";
        if(ep.equals("2027/races")||ep.equals("2027/testing"))return "Official F1 schedule · 18 Dec 2026";
        if(total(data)>0)return "Jolpica F1 snapshot · 18 Dec 2026";
        return "No data cached";
    }
    enum Refresh {LIVE, OFFICIAL, SAVED, EMPTY, UNAVAILABLE}
    boolean fetch(String ep,boolean force){Refresh r=fetchDetailed(ep,force);return r==Refresh.LIVE||r==Refresh.OFFICIAL||r==Refresh.EMPTY;}
    void beginRefresh(boolean forced){if(forced)sourceUnavailableUntil=0;}
    private Refresh fallback(String ep,boolean has){return has?(ep.equals("2027/races")?Refresh.OFFICIAL:Refresh.SAVED):Refresh.UNAVAILABLE;}
    Refresh fetchDetailed(String ep,boolean force){
        JSONObject old=get(ep);boolean has=total(old)>0||old.has("APEXSource");
        long now=System.currentTimeMillis(),age=now-fetched(ep);
        if(!force&&fetched(ep)>0&&age<5*60*1000)return Refresh.LIVE;
        if(ep.endsWith("/testing"))return has?Refresh.OFFICIAL:Refresh.UNAVAILABLE;
        if(ArchiveDb.archiveOnly(ep))return has?Refresh.SAVED:Refresh.EMPTY;
        try{int season=Integer.parseInt(ep.split("/")[0]);if(season<year()&&total(old)>0&&old.optString("APEXSource").startsWith("F1DB"))return Refresh.SAVED;}catch(Exception ignored){}
        if(now<sourceUnavailableUntil||now<p.getLong("providerBackoff",0))return fallback(ep,has);
        try{android.net.ConnectivityManager cm=(android.net.ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);if(cm!=null&&cm.getActiveNetwork()==null)return fallback(ep,has);}catch(Exception ignored){}
        long last=p.getLong("attempt:"+ep,0);if(!force&&now-last<90000)return has?(ep.equals("2027/races")?Refresh.OFFICIAL:Refresh.SAVED):Refresh.UNAVAILABLE;
        p.edit().putLong("attempt:"+ep,now).apply();
        // Valid empty future schedules are not a failed internet connection; retain the official published schedule.
        for(int attempt=0;attempt<2;attempt++){
            HttpURLConnection h=null;
            try{
                h=(HttpURLConnection)new URL(BASE+ep+(attempt==0?".json":"/")+"?limit=100").openConnection();
                h.setRequestProperty("User-Agent","APEX-RaceHub/1.4 (Android)");h.setRequestProperty("Accept","application/json");h.setConnectTimeout(6500);h.setReadTimeout(8000);
                int response=h.getResponseCode();if(response==429){p.edit().putLong("providerBackoff",now+5*60*1000).apply();break;}
                if(response>=500&&attempt==0)continue;if(response!=200){if(response>=500)sourceUnavailableUntil=now+45000;break;}
                String raw=read(h.getInputStream());JSONObject j=new JSONObject(raw);if(!j.has("MRData")){if(attempt==0)continue;break;}
                if(total(j)==0&&has)return ep.equals("2027/races")?Refresh.OFFICIAL:Refresh.SAVED;
                // Do not replace a complete published calendar with a partial feed.
                if(ep.endsWith("/races")&&(races(old).length()>races(j).length()||ep.equals("2027/races")&&sessionCount(old)>sessionCount(j)))return ep.equals("2027/races")?Refresh.OFFICIAL:Refresh.SAVED;
                p.edit().putString("json:"+ep,raw).putLong("at:"+ep,System.currentTimeMillis()).apply();return total(j)==0?Refresh.EMPTY:Refresh.LIVE;
            }catch(Exception e){if(attempt==1){sourceUnavailableUntil=System.currentTimeMillis()+45000;break;}}finally{if(h!=null)h.disconnect();}
        }
        return has?(ep.equals("2027/races")?Refresh.OFFICIAL:Refresh.SAVED):Refresh.UNAVAILABLE;
    }
    static int sessionCount(JSONObject data){JSONArray rs=races(data);int n=0;for(int i=0;i<rs.length();i++)n+=sessions(at(rs,i)).size();return n;}
    static int year(){return LocalDate.now(IST).getYear();}
    int latestStandingsYear(){
        int y=year();for(int i=y;i>=Math.max(y-3,1950);i--)if(standings(get(i+"/driverstandings"),true).length()>0)return i;
        for(int i=ArchiveDb.last;i>=Math.max(1950,ArchiveDb.last-2);i--)if(standings(get(i+"/driverstandings"),true).length()>0)return i;return SNAPSHOT_YEAR;
    }
    private TeamPoints cachedContributions; private String contributionSignature="";
    /** Aggregate archive results once; merge only newer cached rounds, never WDC totals. */
    TeamPoints teamContributions(int year,int target){
        int base=Math.min(target,ArchiveDb.resultsRound(year));
        StringBuilder signature=new StringBuilder(year+":"+target+":"+ArchiveDb.generation+":"+base+":"+fetched(year+"/races"));
        for(int r=base+1;r<=target;r++)for(String kind:new String[]{"results","sprint"})signature.append(':').append(fetched(year+"/"+r+"/"+kind));
        String sig=signature.toString();if(sig.equals(contributionSignature)&&cachedContributions!=null)return cachedContributions;
        TeamPoints out=new TeamPoints(year,target);if(base>0)ArchiveDb.teamContributions(out,base);
        out.throughRound=base;
        JSONArray calendar=races(get(year+"/races"));
        for(int r=base+1;r<=target;r++){
            JSONObject race=at(races(get(year+"/"+r+"/results")),0);
            JSONArray result=arr(race,"Results");if(parseRound(str(race,"round"))!=r||result.length()==0)break;
            JSONObject scheduled=new JSONObject();for(int i=0;i<calendar.length();i++)if(parseRound(str(at(calendar,i),"round"))==r){scheduled=at(calendar,i);break;}
            JSONObject sprint=at(races(get(year+"/"+r+"/sprint")),0);JSONArray sp=arr(sprint,"SprintResults");
            // Missing scheduled sprint classifications would undercount, so stop at the last fully known round.
            if(scheduled.has("Sprint")&&(sp.length()==0||parseRound(str(sprint,"round"))!=r))break;
            if(year>=2021&&scheduled.length()==0)break;
            for(int i=0;i<result.length();i++)out.addResult(at(result,i),r);
            if(parseRound(str(sprint,"round"))==r)for(int i=0;i<sp.length();i++)out.addResult(at(sp,i),r);
            out.throughRound=r;
        }
        out.complete=target>0&&out.throughRound==target;
        cachedContributions=out;contributionSignature=sig;
        return out;
    }
    /** Called only on background refresh; fill new rounds missing from the archive. */
    void refreshTeamContributions(int year,boolean force){
        int target=parseRound(standingsRound(get(year+"/driverstandings")));
        int start=ArchiveDb.resultsRound(year)+1;if(target<start)return;
        if(year>=2021)fetchDetailed(year+"/races",false);
        JSONArray calendar=races(get(year+"/races"));
        for(int r=start;r<=target&&!Thread.currentThread().isInterrupted();r++){
            String ep=year+"/"+r+"/results";if(races(get(ep)).length()==0||force)fetchDetailed(ep,force);
            for(int i=0;i<calendar.length();i++){JSONObject scheduled=at(calendar,i);if(parseRound(str(scheduled,"round"))==r&&scheduled.has("Sprint")){String sprint=year+"/"+r+"/sprint";if(races(get(sprint)).length()==0||force)fetchDetailed(sprint,force);break;}}
        }
    }
    static Instant time(JSONObject j){
        try{String t=str(j,"time");if(t.isEmpty())return null;
            return Instant.parse(str(j,"date")+"T"+(t.endsWith("Z")?t:t+"Z"));
        }catch(Exception e){return null;}
    }
    static final String[] KEYS={"FirstPractice","SecondPractice","ThirdPractice","SprintQualifying","SprintShootout","Sprint","Qualifying","Race","TestingDay1","TestingDay2","TestingDay3","TestingDay4","FourthPractice","PreQualifying","Qualifying1","Qualifying2","WarmUp"};
    static final String[] NAMES={"Practice 1","Practice 2","Practice 3","Sprint qualifying","Sprint qualifying","Sprint","Qualifying","Race","Testing day 1","Testing day 2","Testing day 3","Testing day 4","Practice 4","Pre-qualifying","Qualifying 1","Qualifying 2","Warm-up"};
    static final class Session{
        final JSONObject race; final String kind; final Instant start;
        Session(JSONObject r,String k,Instant t){race=r;kind=k;start=t;}
        String name(){return str(race,"raceName");}
        String circuit(){return str(obj(race,"Circuit"),"circuitName");}
        String yearRound(){return str(race,"season")+"/"+str(race,"round");}
    }
    static List<Session> sessions(JSONObject race){
        ArrayList<Session> x=new ArrayList<>();
        for(int i=0;i<KEYS.length;i++){
            JSONObject j=KEYS[i].equals("Race")?race:obj(race,KEYS[i]);Instant t=time(j);
            if(t!=null){boolean duplicate=false;for(Session s:x)if(s.kind.equals(NAMES[i])&&s.start.equals(t))duplicate=true;
                if(!duplicate)x.add(new Session(race,NAMES[i],t));}
        }
        x.sort(Comparator.comparing(a->a.start));return x;
    }
    Session next(boolean raceOnly){
        return nextAfter(Instant.now(),raceOnly);
    }
    Session nextAfter(Instant now,boolean raceOnly){
        Session best=null;int y=year();
        for(int a=y;a<=y+1;a++){
            JSONArray rs=races(get(a+"/races"));
            for(int i=0;i<rs.length();i++)for(Session s:sessions(at(rs,i)))
                if((!raceOnly||s.kind.equals("Race"))&&s.start.isAfter(now)&&(best==null||s.start.isBefore(best.start)))best=s;
        }
        if(!raceOnly){
            for(int a=y;a<=y+1;a++){JSONArray tests=races(get(a+"/testing"));
            for(int i=0;i<tests.length();i++)for(Session s:sessions(at(tests,i)))
                if(s.start.isAfter(now)&&(best==null||s.start.isBefore(best.start)))best=s;
        }}
        return best;
    }
    static long[] countdown(Instant t,Instant now){
        long s=Math.max(0,Duration.between(now,t).getSeconds());
        return new long[]{s/86400,(s/3600)%24,(s/60)%60,s%60};
    }
    static void registerEntry(JSONObject e){ArchiveDb.registerDriver(obj(e,"Driver"));ArchiveDb.registerTeam(obj(e,"Constructor"));JSONArray a=arr(e,"Constructors");for(int i=0;i<a.length();i++)ArchiveDb.registerTeam(at(a,i));}
    static String driverName(JSONObject d){ArchiveDb.registerDriver(d);
        String name=(str(d,"givenName")+" "+str(d,"familyName")).trim();return name.isEmpty()?"Unknown driver":name;
    }
    static String team(JSONObject entry){
        JSONObject x=obj(entry,"Constructor");if(x.length()==0)x=at(arr(entry,"Constructors"),Math.max(0,arr(entry,"Constructors").length()-1));return str(x,"name");
    }
    static String teamId(JSONObject entry){
        JSONObject x=obj(entry,"Constructor");if(x.length()==0)x=at(arr(entry,"Constructors"),Math.max(0,arr(entry,"Constructors").length()-1));return str(x,"constructorId");
    }
    static String date(Instant i,ZoneId zone){return DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm",Locale.UK).withZone(zone).format(i);}
}
