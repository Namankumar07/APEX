package com.apex.racehub;

import java.util.Locale;
import java.time.LocalDate;

/** Stable cache identity: no current-season file may satisfy a historical key. */
final class SeasonMedia {
    static boolean portraitOnly(int year,java.util.Set<Integer> suppliedYears){return year>=2016||suppliedYears.contains(year);}
    static String clean(String s){return s==null?"":s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]","");}
    static String team(int year,String raw){String t=clean(raw).replace('-','_');
        if(t.equals("racing_bulls")||t.equals("racingbulls")||t.equals("rb_f1_team"))return "rb";
        if(t.equals("redbull")||t.equals("redbullracing"))return "red_bull";
        if((year==2024||year==2025)&&t.equals("sauber"))return "kick_sauber";
        if(t.equals("alfa"))return "alfa_romeo";
        return t;}
    static String driver(int year,String driver,String team){return "driver:"+year+":"+clean(driver)+":"+team(year,team);}
    static String logo(int year,String team){return "logo:"+year+":"+team(year,team);}
    static final class Key {
        final String type,id,team;final int year;
        Key(String type,int year,String id,String team){this.type=type;this.year=year;this.id=id;this.team=team;}
        boolean driver(){return type.equals("driver");}
        boolean valid(){return year>=1950&&year<=2200&&!id.isEmpty()&&(!driver()||!team.isEmpty());}
    }
    static Key parse(String s){
        String[] a=s.split(":",-1);try{
            if(a.length==4&&a[0].equals("driver"))return new Key(a[0],Integer.parseInt(a[1]),a[2],a[3]);
            if(a.length==3&&a[0].equals("logo"))return new Key(a[0],Integer.parseInt(a[1]),a[2],a[2]);
        }catch(NumberFormatException ignored){}return null;
    }
    static boolean sameIdentity(Key a,Key b){return a!=null&&b!=null&&a.type.equals(b.type)&&a.id.equals(b.id)&&(!a.team.equals("rb")||!b.team.equals("rb")||(a.year<=2024)==(b.year<=2024));}
    static int distance(Key a,Key b){return (a.team.equals(b.team)?0:10000)+Math.abs(a.year-b.year);}
    static String date(String raw){
        if(raw==null)return "";java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?<![0-9])([12][0-9]{3})[-:]([01][0-9])[-:]([0-3][0-9])(?![0-9])").matcher(raw);
        if(!m.find())return "";try{return LocalDate.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3))).toString();}catch(Exception e){return "";}
    }
    static boolean yearMatches(String date,int year){return date!=null&&date.startsWith(year+"-");}
    static boolean reusable(String license){
        String s=license==null?"":license.toLowerCase(Locale.ROOT);
        return (s.startsWith("cc by ")||s.startsWith("cc by-sa ")||s.startsWith("cc0")||s.equals("public domain")||s.startsWith("pd-")||s.equals("ogl 3"))&&!s.contains("-nc")&&!s.contains("-nd");
    }
}
