package com.apex.racehub;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.util.*;

/** Selection and correctly scoped archive data; live database releases automatically extend selections. */
final class CarArchive {
    static final String TEAMS="SELECT DISTINCT c.id,c.name,c.country_id country FROM season_entrant_chassis s JOIN constructor c ON c.id=s.constructor_id WHERE s.year=? ORDER BY c.name";
    static final String CHASSIS="SELECT DISTINCT c.id,c.name,c.full_name FROM season_entrant_chassis s JOIN chassis c ON c.id=s.chassis_id WHERE s.year=? AND s.constructor_id=? ORDER BY c.name";
    static final String MATCH="s.year=? AND s.constructor_id=? AND s.chassis_id=?";
    static final String SAME="x.year=s.year AND x.entrant_id=s.entrant_id AND x.constructor_id=s.constructor_id AND x.engine_manufacturer_id=s.engine_manufacturer_id";
    static final String ENGINES="SELECT DISTINCT e.full_name name,e.capacity,e.configuration,e.aspiration FROM season_entrant_chassis s JOIN season_entrant_engine x ON "+SAME+" JOIN engine e ON e.id=x.engine_id WHERE "+MATCH+" ORDER BY e.full_name";
    static final String TYRES="SELECT DISTINCT t.name FROM season_entrant_chassis s JOIN season_entrant_tyre_manufacturer x ON "+SAME+" JOIN tyre_manufacturer t ON t.id=x.tyre_manufacturer_id WHERE "+MATCH+" ORDER BY t.name";
    static final String ENTRANTS="SELECT DISTINCT e.name FROM season_entrant_chassis s JOIN entrant e ON e.id=s.entrant_id WHERE "+MATCH+" ORDER BY e.name";
    static final String STATS="SELECT * FROM season_constructor WHERE year=? AND constructor_id=?";
    static final String STANDINGS="SELECT s.position_text position,s.points,e.name engine FROM season_constructor_standing s LEFT JOIN engine_manufacturer e ON e.id=s.engine_manufacturer_id WHERE s.year=? AND s.constructor_id=? ORDER BY s.position_display_order";
    static final String DRIVERS="SELECT DISTINCT d.name FROM race_result r JOIN race a ON a.id=r.race_id JOIN driver d ON d.id=r.driver_id WHERE a.year=? AND r.constructor_id=? ORDER BY d.name";
    static final String RETIREMENTS="SELECT count(*) n FROM race_result r JOIN race a ON a.id=r.race_id WHERE a.year=? AND r.constructor_id=? AND r.position_text='DNF'";
    static String s(JSONObject j,String k){return j.optString(k,"");}
    static String val(JSONObject j,String k){String v=s(j,k);return v.isEmpty()?"—":v;}
    static List<JSONObject> rows(SQLiteDatabase db,String sql,String...args){return ArchiveDb.query(db,sql,args);}
    static List<JSONObject> teams(SQLiteDatabase d,int year){return rows(d,TEAMS,""+year);}
    static List<JSONObject> chassis(SQLiteDatabase d,int year,String team){return rows(d,CHASSIS,""+year,team);}
    static JSONObject pick(List<JSONObject> rows,String id){for(JSONObject r:rows)if(s(r,"id").equals(id))return r;return rows.isEmpty()?new JSONObject():rows.get(0);}
    static final class Choice {
        final int year; final String team,chassis,teamName,chassisName;final List<JSONObject> teams,cars,engines,tyres,entrants,drivers,standings;
        final JSONObject stats;final String retirements; final int generation;
        Choice(SQLiteDatabase db,int y,String t,String c,int g){
            year=y;generation=g;teams=teams(db,y);JSONObject chosen=pick(teams,t);team=s(chosen,"id");teamName=s(chosen,"name");
            cars=chassis(db,y,team);JSONObject car=pick(cars,c);chassis=s(car,"id");chassisName=s(car,"full_name");
            String[] a={""+y,team,chassis},b={""+y,team};
            engines=rows(db,ENGINES,a);tyres=rows(db,TYRES,a);entrants=rows(db,ENTRANTS,a);
            stats=ArchiveDb.one(rows(db,STATS,b));standings=rows(db,STANDINGS,b);drivers=rows(db,DRIVERS,b);
            retirements=val(ArchiveDb.one(rows(db,RETIREMENTS,b)),"n");
        }
        String title(){return chassisName.isEmpty()?"No chassis recorded":chassisName;}
        String points(){if(standings.isEmpty())return "—";if(standings.size()==1)return val(standings.get(0),"points");return "See standings";}
        String position(){if(standings.isEmpty())return "—";if(standings.size()==1)return val(standings.get(0),"position");return "Multiple";}
        String rate(){int starts=stats.optInt("total_race_starts",0);return starts==0?"—":String.format(Locale.US,"%.1f%%",100.0*stats.optInt("total_race_wins",0)/starts);}
        static String names(List<JSONObject> r){ArrayList<String> n=new ArrayList<>();for(JSONObject j:r)n.add(val(j,"name"));return n.isEmpty()?"—":String.join(", ",n);}
    }
}
