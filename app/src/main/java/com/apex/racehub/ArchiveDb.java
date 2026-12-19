package com.apex.racehub;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** F1DB (CC BY 4.0), shipped as a complete release. Only validated releases replace the active archive. */
final class ArchiveDb {
    static final String BUNDLED="v2026.23.0";
    static final String DIGEST="07ab1ff7725546e0dccb656f374ba4503ec27d66ed4d257d377866a240d993bc";
    static volatile SQLiteDatabase db;
    static volatile String version="";
    static volatile int first=1950,last=2026,count=25;
    static volatile int generation=0;
    static volatile Context ctx;
    static final Map<String,String> driverIds=new HashMap<>(), reverse=new HashMap<>();
    static final Map<String,JSONObject> liveDrivers=new java.util.concurrent.ConcurrentHashMap<>(),liveTeams=new java.util.concurrent.ConcurrentHashMap<>();
    static void initIds(Context c){
        if(ctx!=null)return;synchronized(driverIds){if(ctx!=null)return;
        try{
            JSONObject ds=DataStore.obj(new JSONObject(DataStore.read(c.getAssets().open("data/career_archive.json"))),"drivers");
            for(Iterator<String> it=ds.keys();it.hasNext();){String id=it.next();String f=DataStore.str(DataStore.obj(ds,id),"f1dbId");if(!f.isEmpty()){driverIds.put(f,id);reverse.put(id,f);}}
        }catch(Exception ignored){}ctx=c.getApplicationContext();}
    }
    static boolean ready(){return db!=null;}
    static JSONObject o(Object... pairs){JSONObject j=new JSONObject();for(int i=0;i+1<pairs.length;i+=2)set(j,(String)pairs[i],pairs[i+1]);return j;}
    static void set(JSONObject j,String k,Object v){if(v!=null)try{j.put(k,v);}catch(Exception ignored){}}
    static List<JSONObject> query(SQLiteDatabase d,String sql,String... args){
        ArrayList<JSONObject> result=new ArrayList<>();if(d==null)return result;
        try(Cursor c=d.rawQuery(sql,args)){String[] names=c.getColumnNames();while(c.moveToNext()){JSONObject j=new JSONObject();for(int i=0;i<names.length;i++)if(!c.isNull(i))set(j,names[i],c.getString(i));result.add(j);}}catch(Exception ignored){}
        return result;
    }
    static List<JSONObject> q(String sql,String... args){return query(db,sql,args);}
    static JSONObject one(List<JSONObject> rows){return rows.isEmpty()?new JSONObject():rows.get(0);}
    static String s(JSONObject r,String k){return DataStore.str(r,k);}
    static File dir(Context c){File f=new File(c.getFilesDir(),"f1_archive");f.mkdirs();return f;}
    static String tag(){return version.isEmpty()?BUNDLED:version;}
    static boolean validTag(String s){return s.matches("v[0-9]{4}\\.[0-9]+\\.[0-9]+");}
    static int compare(String a,String b){if(!validTag(a))return -1;if(!validTag(b))return 1;String[] x=a.substring(1).split("\\."),y=b.substring(1).split("\\.");for(int i=0;i<3;i++){int k=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));if(k!=0)return k;}return 0;}
    static SQLiteDatabase validate(File f){
        SQLiteDatabase d=null;
        try{
            d=SQLiteDatabase.openDatabase(f.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            JSONObject r=one(query(d,"SELECT min(year) lo,max(year) hi,count(*) n FROM race"));
            if(r.optInt("lo")!=1950||r.optInt("hi")<2026||r.optInt("n")<1172||one(query(d,"SELECT count(*) n FROM driver")).optInt("n")<921||!"ok".equals(s(one(query(d,"PRAGMA quick_check")),"quick_check")))throw new IOException("Incomplete archive");
            return d;
        }catch(Exception e){if(d!=null)d.close();return null;}
    }
    static void publish(Context c,SQLiteDatabase d,String tag){
        JSONObject r=one(query(d,"SELECT min(year) lo,max(year) hi FROM race"));
        first=r.optInt("lo",1950);last=r.optInt("hi",2026);count=one(query(d,"SELECT count(*) n FROM driver")).optInt("n",25);
        // Leave the previous read-only handle valid for a concurrent UI query until process exit.
        db=d;version=tag;generation++;c.getSharedPreferences("apex_archive",0).edit().putString("active",tag).commit();
    }
    static void unpack(InputStream input,File f) throws IOException{
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))){ZipEntry entry;boolean found=false;
            while((entry=zip.getNextEntry())!=null){if(!entry.getName().equals("f1db.db")||entry.isDirectory())continue;if(found)throw new IOException("Duplicate database");found=true;
                try(FileOutputStream out=new FileOutputStream(f)){byte[] b=new byte[65536];int n;long size=0;while((n=zip.read(b))!=-1){size+=n;if(size>350L*1024*1024||Thread.currentThread().isInterrupted())throw new IOException("Archive limit");out.write(b,0,n);}out.getFD().sync();}
            }if(!found)throw new IOException("Missing database");
        }
    }
    static synchronized boolean prepare(Context c){
        initIds(c);if(ready())return true;File folder=dir(c);
        String active=c.getSharedPreferences("apex_archive",0).getString("active",BUNDLED);
        if(validTag(active)&&compare(active,BUNDLED)>=0){File f=new File(folder,active+".db");if(f.isFile()){SQLiteDatabase d=validate(f);if(d!=null){publish(c,d,active);return true;}}}
        File temp=new File(folder,"bundled.tmp"),target=new File(folder,BUNDLED+".db");
        try{unpack(c.getAssets().open("archive/f1db-sqlite.zip"),temp);SQLiteDatabase d=validate(temp);if(d==null)throw new IOException("Invalid archive");d.close();
            java.nio.file.Files.move(temp.toPath(),target.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            d=validate(target);if(d==null)return false;publish(c,d,BUNDLED);return true;
        }catch(Exception ignored){temp.delete();return false;}
    }
    static HttpURLConnection connection(String url,int timeout) throws IOException{
        URL u=new URL(url);if(!"https".equals(u.getProtocol()))throw new IOException("HTTPS required");
        HttpURLConnection h=(HttpURLConnection)u.openConnection();h.setConnectTimeout(timeout);h.setReadTimeout(timeout);h.setRequestProperty("User-Agent","APEX-RaceHub/1.5 (Android)");return h;
    }
    static JSONObject json(String url)throws Exception{HttpURLConnection h=connection(url,12000);try{if(h.getResponseCode()!=200)throw new IOException("HTTP "+h.getResponseCode());return new JSONObject(DataStore.read(h.getInputStream()));}finally{h.disconnect();}}
    static synchronized String update(Context c,boolean force){
        if(!prepare(c))return "Archive preparation failed; existing race snapshots retained.";
        SharedPreferences p=c.getSharedPreferences("apex_archive",0);long now=System.currentTimeMillis();
        if(!force&&now-p.getLong("checked",0)<20L*3600*1000)return "Archive already checked.";
        p.edit().putLong("checked",now).apply();File folder=dir(c),zip=new File(folder,"incoming.zip"),tmp=new File(folder,"incoming.db");
        try{
            JSONObject release=json("https://api.github.com/repos/f1db/f1db/releases/latest");String tag=s(release,"tag_name");
            if(!validTag(tag))throw new IOException("Unknown release");
            if(compare(tag,version)<=0)return "Historical archive is up to date ("+version+").";
            JSONObject asset=new JSONObject();JSONArray files=DataStore.arr(release,"assets");for(int i=0;i<files.length();i++){JSONObject a=DataStore.at(files,i);if("f1db-sqlite.zip".equals(s(a,"name")))asset=a;}
            String digest=s(asset,"digest"),url=s(asset,"browser_download_url");long size=asset.optLong("size",0);
            if(!digest.matches("sha256:[a-fA-F0-9]{64}")||size<=0||size>120L*1024*1024||!url.equals("https://github.com/f1db/f1db/releases/download/"+tag+"/f1db-sqlite.zip"))throw new IOException("Release verification unavailable");
            HttpURLConnection h=connection(url,30000);MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try{if(h.getResponseCode()!=200)throw new IOException("Archive download");try(InputStream in=h.getInputStream();FileOutputStream out=new FileOutputStream(zip)){long nTotal=0;byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){nTotal+=n;if(nTotal>size||Thread.currentThread().isInterrupted())throw new IOException("Size mismatch");hash.update(b,0,n);out.write(b,0,n);}if(nTotal!=size)throw new IOException("Incomplete download");}}
            finally{h.disconnect();}
            StringBuilder hex=new StringBuilder();for(byte b:hash.digest())hex.append(String.format(Locale.US,"%02x",b&255));if(!digest.equalsIgnoreCase("sha256:"+hex))throw new IOException("Checksum mismatch");
            unpack(new FileInputStream(zip),tmp);SQLiteDatabase check=validate(tmp);if(check==null)throw new IOException("Invalid database");check.close();
            File target=new File(folder,tag+".db");java.nio.file.Files.move(tmp.toPath(),target.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            SQLiteDatabase d=validate(target);if(d==null)throw new IOException("Invalid release");publish(c,d,tag);
            for(File f:folder.listFiles())if(f.getName().endsWith(".db")&&!f.equals(target))f.delete();
            return "Historical archive updated to "+tag+".";
        }catch(Exception e){return "Archive update unavailable; "+version+" is safely retained.";}finally{zip.delete();tmp.delete();}
    }
    static String driverId(String f){String id=driverIds.get(f);return id!=null?id:"f1db_"+f;}
    static String teamId(String f){if(f.equals("racing-bulls"))return "rb";return f.replace('-','_');}
    static String resolve(String id){if(id.startsWith("f1db_"))return id.substring(5);String f=reverse.get(id);if(f!=null)return f;JSONObject live=liveDrivers.get(id);if(live!=null){String dob=s(live,"dateOfBirth");JSONObject r=one(q("SELECT id FROM driver WHERE date_of_birth=? AND lower(last_name)=lower(?)",dob,s(live,"familyName")));if(r.has("id"))return s(r,"id");}return id.replace('_','-');}
    static void registerDriver(JSONObject j){String id=s(j,"driverId");if(!id.isEmpty())liveDrivers.put(id,j);}
    static void registerTeam(JSONObject j){String id=s(j,"constructorId");if(!id.isEmpty())liveTeams.put(MediaAssets.canonicalTeam(id),j);}
    static JSONObject driver(String f){JSONObject r=one(q("SELECT d.*,c.demonym nationality FROM driver d LEFT JOIN country c ON c.id=d.nationality_country_id WHERE d.id=?",f));return driverRow(r);}
    static JSONObject driverRow(JSONObject r){String f=s(r,"id");if(f.isEmpty())return new JSONObject();return o("driverId",driverId(f),"f1dbId",f,"givenName",s(r,"first_name"),"familyName",s(r,"last_name"),"dateOfBirth",s(r,"date_of_birth"),"nationality",s(r,"nationality"),"code",s(r,"abbreviation"),"permanentNumber",s(r,"permanent_number"));}
    static JSONObject driverMeta(String id){JSONObject l=liveDrivers.get(id);return l!=null?l:driver(resolve(id));}
    static JSONObject team(String f){JSONObject r=one(q("SELECT t.*,c.demonym nationality FROM constructor t LEFT JOIN country c ON c.id=t.country_id WHERE t.id=?",f));return o("constructorId",teamId(f),"name",r.optString("name",f),"nationality",s(r,"nationality"));}
    static JSONObject teamMeta(String id){JSONObject l=liveTeams.get(id);if(l!=null)return l;String f=id.equals("rb")?"racing-bulls":id.replace('_','-');return team(f);}
    static JSONArray array(List<JSONObject> items){JSONArray a=new JSONArray();for(JSONObject j:items)a.put(j);return a;}
    static JSONObject response(String table,JSONObject content,int total){return o("APEXSource","F1DB "+tag()+" · CC BY 4.0","MRData",o("total",String.valueOf(total),table,content));}
    static String raceSelect="SELECT r.*,g.full_name race_name,c.name circuit_name,c.place_name,c.latitude,c.longitude,country.name country_name FROM race r JOIN grand_prix g ON g.id=r.grand_prix_id JOIN circuit c ON c.id=r.circuit_id LEFT JOIN country ON country.id=c.country_id ";
    static String time(String t){return t.isEmpty()?"":(t.length()==5?t+":00":t)+"Z";}
    static JSONObject race(JSONObject r){JSONObject j=o("season",s(r,"year"),"round",s(r,"round"),"raceName",s(r,"race_name"),"date",s(r,"date"),"time",time(s(r,"time")),"Circuit",o("circuitId",s(r,"circuit_id"),"circuitName",s(r,"circuit_name"),"Location",o("country",s(r,"country_name"),"locality",s(r,"place_name"),"lat",s(r,"latitude"),"long",s(r,"longitude"))));
        String[][] keys={{"free_practice_1","FirstPractice"},{"free_practice_2","SecondPractice"},{"free_practice_3","ThirdPractice"},{"free_practice_4","FourthPractice"},{"qualifying","Qualifying"},{"qualifying_1","Qualifying1"},{"qualifying_2","Qualifying2"},{"sprint_qualifying","SprintQualifying"},{"sprint_race","Sprint"},{"pre_qualifying","PreQualifying"},{"warming_up","WarmUp"}};
        for(String[] k:keys)if(!s(r,k[0]+"_date").isEmpty())set(j,k[1],o("date",s(r,k[0]+"_date"),"time",time(s(r,k[0]+"_time"))));return j;}
    static String resultTable(String mode){switch(mode){case "results":return "race_result";case "qualifying":return "qualifying_result";case "sprint":return "sprint_race_result";case "practice1":return "free_practice_1_result";case "practice2":return "free_practice_2_result";case "practice3":return "free_practice_3_result";case "practice4":return "free_practice_4_result";case "sprintqualifying":return "sprint_qualifying_result";case "qualifying1":return "qualifying_1_result";case "qualifying2":return "qualifying_2_result";case "prequalifying":return "pre_qualifying_result";case "warmup":return "warming_up_result";default:return "";}}
    static boolean archiveOnly(String ep){String[] x=ep.split("/");return x.length==3&&!resultTable(x[2]).isEmpty()&&!Arrays.asList("results","qualifying","sprint").contains(x[2]);}
    static String resultKey(String mode){return mode.equals("qualifying")?"QualifyingResults":mode.equals("sprint")?"SprintResults":"Results";}
    static final Map<String,JSONObject> endpointCache=Collections.synchronizedMap(new LinkedHashMap<String,JSONObject>(80,0.75f,true){@Override protected boolean removeEldestEntry(Map.Entry<String,JSONObject> e){return size()>80;}});
    static JSONObject get(String ep){if(!ready())return new JSONObject();String key=tag()+":"+ep;JSONObject cached=endpointCache.get(key);if(cached!=null)return cached;JSONObject value=readEndpoint(ep);endpointCache.put(key,value);return value;}
    static JSONObject readEndpoint(String ep){
        if(!ready())return new JSONObject();String[] p=ep.split("/");if(p.length<2||!p[0].matches("[0-9]{4}"))return new JSONObject();String y=p[0];
        if(p.length==2&&p[1].equals("races")){JSONArray a=new JSONArray();for(JSONObject r:q(raceSelect+"WHERE r.year=? ORDER BY r.round",y))a.put(race(r));return response("RaceTable",o("season",y,"Races",a),a.length());}
        if((p.length==2||p.length==3)&&(p[p.length-1].equals("driverstandings")||p[p.length-1].equals("constructorstandings"))){
            boolean drivers=p[p.length-1].equals("driverstandings");String what=drivers?"driver":"constructor",fid=what+"_id";String round=p.length==3?p[1]:"last";
            String lastRound=s(one(q("SELECT max(r.round) n FROM race r WHERE r.year=? AND EXISTS(SELECT 1 FROM race_result z WHERE z.race_id=r.id)",y)),"n");
            if(round.equals("last"))round=lastRound;if(round.isEmpty())return new JSONObject();
            boolean finalRound=round.equals(lastRound);List<JSONObject> rows=finalRound?q("SELECT * FROM season_"+what+"_standing WHERE year=? ORDER BY position_display_order",y):q("SELECT s.* FROM race_"+what+"_standing s JOIN race r ON r.id=s.race_id WHERE r.year=? AND r.round=? ORDER BY s.position_display_order",y,round);
            // Constructors' championship did not exist before 1958.
            JSONArray a=new JSONArray();for(JSONObject r:rows){String f=s(r,fid);JSONObject e=o("position",r.optString("position_number",s(r,"position_text")),"positionText",s(r,"position_text"),"points",s(r,"points"));
                String wins=finalRound?s(one(q("SELECT total_race_wins n FROM season_"+what+" WHERE year=? AND "+fid+"=?",y,f)),"n"):s(one(q("SELECT count(*) n FROM race_result t JOIN race r ON r.id=t.race_id WHERE r.year=? AND r.round<=? AND t."+fid+"=? AND t.position_number=1",y,round,f)),"n");
                set(e,"wins",wins);if(drivers){set(e,"Driver",driver(f));JSONArray teams=new JSONArray();for(JSONObject k:q("SELECT t.constructor_id FROM race_result t JOIN race r ON r.id=t.race_id WHERE r.year=? AND r.round<=? AND t.driver_id=? GROUP BY t.constructor_id ORDER BY max(r.round)",y,round,f))teams.put(team(s(k,"constructor_id")));set(e,"Constructors",teams);}else set(e,"Constructor",team(f));a.put(e);}
            return response("StandingsTable",o("season",y,"StandingsLists",new JSONArray().put(o("season",y,"round",round,drivers?"DriverStandings":"ConstructorStandings",a))),a.length());
        }
        if(p.length==3&&!resultTable(p[2]).isEmpty()){
            String table=resultTable(p[2]),round=p[1];JSONObject r=one(q(raceSelect+"WHERE r.year=? "+(round.equals("last")?"AND EXISTS(SELECT 1 FROM "+table+" z WHERE z.race_id=r.id) ORDER BY r.round DESC LIMIT 1":"AND r.round=?"),round.equals("last")?new String[]{y}:new String[]{y,round}));
            if(r.length()==0)return new JSONObject();JSONArray a=new JSONArray();for(JSONObject t:q("SELECT * FROM "+table+" WHERE race_id=? ORDER BY position_display_order",s(r,"id"))){
                String status=t.optString("reason_retired","");if(status.isEmpty())status=t.has("time")?"Finished":s(t,"position_text");
                JSONObject e=o("position",t.optString("position_number",s(t,"position_text")),"positionText",s(t,"position_text"),"Driver",driver(s(t,"driver_id")),"Constructor",team(s(t,"constructor_id")),"points",t.optString("points","0"),"laps",s(t,"laps"),"grid",s(t,"grid_position_text"),"status",status,"Time",o("time",s(t,"time")),"Q1",s(t,"q1"),"Q2",s(t,"q2"),"Q3",s(t,"q3"),"DisplayValue",s(t,"time"));
                a.put(e);
            }
            JSONObject rj=race(r);set(rj,resultKey(p[2]),a);return response("RaceTable",o("season",y,"Races",new JSONArray().put(rj)),a.length());
        }
        return new JSONObject();
    }
    static int resultsRound(int year){
        return one(q("SELECT max(r.round) n FROM race r WHERE r.year=? AND EXISTS(SELECT 1 FROM race_result t WHERE t.race_id=r.id)",String.valueOf(year))).optInt("n",0);
    }
    static void teamContributions(TeamPoints points,int end){
        String y=String.valueOf(points.year),r=String.valueOf(end);
        String race="SELECT t.driver_id,t.constructor_id,COALESCE(t.points,0) p,r.round rr FROM race_result t JOIN race r ON r.id=t.race_id WHERE r.year=? AND r.round<=?";
        String sprint=race.replace("race_result t","sprint_race_result t");
        String sql="SELECT driver_id,constructor_id,SUM(p) points,MAX(rr) latest FROM ("+race+" UNION ALL "+sprint+") GROUP BY driver_id,constructor_id";
        Map<String,JSONObject> ds=new HashMap<>(),ts=new HashMap<>();
        for(JSONObject row:q(sql,y,r,y,r)){
            String d=s(row,"driver_id"),t=s(row,"constructor_id");
            JSONObject driver=ds.get(d),team=ts.get(t);
            if(driver==null){driver=driver(d);ds.put(d,driver);}
            if(team==null){team=team(t);ts.put(t,team);}
            points.add(d,SeasonMedia.team(points.year,teamId(t)),driver,team,row.optDouble("points",0),row.optInt("latest"));
        }
    }
    /** Last team actually raced for in the selected period, not the current roster. */
    static Map<String,JSONObject> mediaTeams(int start,int end){
        Map<String,JSONObject> out=new HashMap<>();
        for(JSONObject t:q("SELECT t.driver_id,t.constructor_id,c.name team_name,r.year,max(r.year*100+r.round) latest FROM race_result t JOIN race r ON r.id=t.race_id JOIN constructor c ON c.id=t.constructor_id WHERE r.year BETWEEN ? AND ? GROUP BY t.driver_id",String.valueOf(start),String.valueOf(end)))out.put(s(t,"driver_id"),o("year",t.optInt("year"),"teamId",teamId(s(t,"constructor_id")),"team",s(t,"team_name")));
        return out;
    }
    static String mediaTeam(String id,int year){
        JSONObject t=one(q("SELECT t.constructor_id FROM race_result t JOIN race r ON r.id=t.race_id WHERE t.driver_id=? AND r.year=? ORDER BY r.round DESC LIMIT 1",resolve(id),String.valueOf(year)));
        return teamId(s(t,"constructor_id"));
    }
    static boolean racedFor(String driverId,String teamId,int year){
        String f=teamId.equals("rb")?(year==2024?"rb":"racing-bulls"):teamId.replace('_','-');
        return !q("SELECT 1 n FROM season_entrant_driver WHERE driver_id=? AND constructor_id=? AND year=? AND test_driver=0 LIMIT 1",resolve(driverId),f,String.valueOf(year)).isEmpty();
    }
    static String seasonTeamName(String teamId,int year){String f=teamId.equals("rb")?(year==2024?"rb":"racing-bulls"):teamId.replace('_','-');JSONObject j=one(q("SELECT name FROM constructor WHERE id=?",f));return j.optString("name",DataStore.str(teamMeta(teamId),"name"));}
    static int teamsInSeason(String driverId,int year){
        return one(q("SELECT count(DISTINCT constructor_id) n FROM season_entrant_driver WHERE driver_id=? AND year=? AND test_driver=0",resolve(driverId),String.valueOf(year))).optInt("n");
    }
    static JSONArray rosterTeams(int y){
        JSONArray a=new JSONArray();for(JSONObject r:q("SELECT DISTINCT constructor_id FROM season_entrant_driver WHERE year=? AND test_driver=0 ORDER BY constructor_id",String.valueOf(y)))a.put(team(s(r,"constructor_id")));return a;
    }
    static JSONObject index(){
        JSONObject out=new JSONObject();if(!ready())return out;
        String sql="SELECT d.*,c.demonym nationality,sd.recent_year FROM driver d LEFT JOIN country c ON c.id=d.nationality_country_id LEFT JOIN (SELECT driver_id,max(year) recent_year FROM season_driver GROUP BY driver_id) sd ON sd.driver_id=d.id";
        Map<String,String> recent=new HashMap<>();for(JSONObject t:q("SELECT t.driver_id,t.constructor_id,max(r.year*100+r.round) recent FROM race_result t JOIN race r ON r.id=t.race_id GROUP BY t.driver_id"))recent.put(s(t,"driver_id"),s(t,"constructor_id"));
        Map<String,String> names=new HashMap<>();for(JSONObject t:q("SELECT id,name FROM constructor"))names.put(s(t,"id"),s(t,"name"));
        for(JSONObject r:q(sql)){String f=s(r,"id"),t=recent.getOrDefault(f,"");set(out,driverId(f),o("driver",driverRow(r),"f1dbId",f,"currentTeam",names.get(t),"currentTeamId",teamId(t),"activeRoster",r.optInt("recent_year")==last));}
        return out;
    }
    static JSONObject career(String id,JSONObject header){
        String f=resolve(id);JSONObject result=o("driver",DataStore.obj(header,"driver"),"currentTeam",s(header,"currentTeam"),"currentTeamId",s(header,"currentTeamId"),"activeRoster",header.optBoolean("activeRoster"));JSONArray seasons=new JSONArray();set(result,"seasons",seasons);
        Map<Integer,JSONObject> byYear=new HashMap<>();
        String sql="SELECT sd.*,ss.points championship_points,ss.championship_won FROM season_driver sd LEFT JOIN season_driver_standing ss ON ss.year=sd.year AND ss.driver_id=sd.driver_id WHERE sd.driver_id=? ORDER BY sd.year";
        for(JSONObject r:q(sql,f)){int y=r.optInt("year");JSONObject s=o("year",y,"position",r.optString("position_text","—"),"points",r.optDouble("championship_points",0),"earnedPoints",r.optDouble("total_points",0),"titles","1".equals(s(r,"championship_won"))?1:0,"teams",new JSONArray(),"races",new JSONArray(),"sprints",new JSONArray());
            String[] keys={"entries","starts","wins","podiums","poles","fastestLaps","sprintStarts","sprintWins","dotd","grandSlams","laps"};String[] fields={"race_entries","race_starts","race_wins","podiums","pole_positions","fastest_laps","sprint_race_starts","sprint_race_wins","driver_of_the_day","grand_slams","race_laps"};
            for(int i=0;i<keys.length;i++)set(s,keys[i],r.optInt("total_"+fields[i]));byYear.put(y,s);seasons.put(s);}
        for(String table:new String[]{"race_result","sprint_race_result"})for(JSONObject r:q("SELECT t.*,r.year,r.round,r.date,g.full_name race_name,c.name team_name FROM "+table+" t JOIN race r ON r.id=t.race_id JOIN grand_prix g ON g.id=r.grand_prix_id JOIN constructor c ON c.id=t.constructor_id WHERE t.driver_id=? ORDER BY r.year,r.round",f)){
            JSONObject s=byYear.get(r.optInt("year"));if(s==null)continue;JSONArray teams=DataStore.arr(s,"teams");String team=s(r,"team_name");boolean found=false;for(int i=0;i<teams.length();i++)if(team.equals(teams.optString(i)))found=true;if(!found)teams.put(team);
            DataStore.arr(s,table.equals("race_result")?"races":"sprints").put(o("round",r.optInt("round"),"name",s(r,"race_name"),"date",s(r,"date"),"team",team,"teamId",teamId(s(r,"constructor_id")),"grid",s(r,"grid_position_text"),"position",s(r,"position_text"),"points",r.optDouble("points",0),"status",s(r,"reason_retired")));
        }return result;
    }
}
