package com.apex.racehub;

import org.json.*;
import java.util.*;

/** Gross points actually earned by a driver for each constructor.
 *  Official championship totals and rankings remain separate (dropped scores, etc).
 */
final class TeamPoints {
    static final class Entry {
        final String driverId,teamId;
        final JSONObject driver,team;
        double points; int lastRound;
        Entry(String driverId,String teamId,JSONObject driver,JSONObject team){
            this.driverId=driverId;this.teamId=teamId;this.driver=driver;this.team=team;
        }
    }
    final int year,requestedRound;
    int throughRound;
    boolean complete;
    final Map<String,Entry> entries=new LinkedHashMap<>();
    TeamPoints(int year,int round){this.year=year;requestedRound=round;}
    void add(String driverId,String teamId,JSONObject driver,JSONObject team,double points,int lastRound){
        if(driverId.isEmpty()||teamId.isEmpty()||!Double.isFinite(points))return;
        String key=driverId+":"+teamId;
        Entry e=entries.get(key);
        if(e==null){e=new Entry(driverId,teamId,driver,team);entries.put(key,e);}
        e.points+=points;e.lastRound=Math.max(e.lastRound,lastRound);
    }
    void addResult(JSONObject result,int round){
        JSONObject d=DataStore.obj(result,"Driver"),t=DataStore.obj(result,"Constructor");
        String driver=ArchiveDb.resolve(DataStore.str(d,"driverId"));
        String team=SeasonMedia.team(year,DataStore.str(t,"constructorId"));
        add(driver,team,d,t,result.optDouble("points",0),round);
    }
    List<Entry> forDriver(String driverId){
        ArrayList<Entry> out=new ArrayList<>();
        String key=ArchiveDb.resolve(driverId);
        for(Entry e:entries.values())if(e.driverId.equals(key))out.add(e);
        out.sort(Comparator.comparingInt((Entry e)->e.lastRound).reversed().thenComparing(e->e.teamId));
        return out;
    }
    List<Entry> forTeam(String teamId){
        ArrayList<Entry> out=new ArrayList<>();
        String key=SeasonMedia.team(year,teamId);
        for(Entry e:entries.values())if(e.teamId.equals(key))out.add(e);
        out.sort(Comparator.comparingDouble((Entry e)->e.points).reversed().thenComparing(e->DataStore.str(e.driver,"familyName")));
        return out;
    }
    Set<String> teamIds(){LinkedHashSet<String> out=new LinkedHashSet<>();for(Entry e:entries.values())out.add(e.teamId);return out;}
    static String number(double p){return java.math.BigDecimal.valueOf(p).setScale(2,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}
    String driverSummary(String driverId){
        List<Entry> rows=forDriver(driverId);if(rows.size()<2)return "";
        ArrayList<String> labels=new ArrayList<>();for(Entry e:rows)labels.add(DataStore.str(e.team,"name")+" "+number(e.points)+" pts");
        return String.join(" · ",labels);
    }
    JSONObject primary(JSONObject standing){
        List<Entry> rows=forDriver(DataStore.str(DataStore.obj(standing,"Driver"),"driverId"));
        if(rows.isEmpty())return standing;
        try{JSONObject copy=new JSONObject(standing.toString());copy.put("Constructor",rows.get(0).team);return copy;}catch(Exception e){return standing;}
    }
}
