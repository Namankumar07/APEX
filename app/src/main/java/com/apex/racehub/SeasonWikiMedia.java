package com.apex.racehub;

import org.json.*;
import java.util.*;
import java.util.regex.*;

/** Only season-evidenced Commons media is eligible for a season-scoped cache. */
final class SeasonWikiMedia {
    static final String COMMONS="https://commons.wikimedia.org/w/api.php?";
    static final String WIKI="https://en.wikipedia.org/w/api.php?";
    static String meta(JSONObject i,String k){return DataStore.str(DataStore.obj(DataStore.obj(i,"extmetadata"),k),"value");}
    static String plain(String s){return android.text.Html.fromHtml(s,android.text.Html.FROM_HTML_MODE_LEGACY).toString();}
    static JSONObject credit(JSONObject page,JSONObject i,SeasonMedia.Key k,String evidence,String kind){
        String license=meta(i,"LicenseShortName");if(!SeasonMedia.reusable(license))return null;
        String url=i.optString("thumburl",DataStore.str(i,"url"));
        if(!url.startsWith("https://upload.wikimedia.org/")&&!url.startsWith("https://thumb.wikimedia.org/"))return null;
        if(i.optInt("thumbwidth",i.optInt("width",0))<100||i.optInt("thumbheight",i.optInt("height",0))<50)return null;
        return ArchiveDb.o("title",DataStore.str(page,"title"),"url",url,"author",plain(meta(i,"Artist")),"license",license,"licenseUrl",meta(i,"LicenseUrl"),"source",DataStore.str(i,"descriptionurl"),"year",k.year,"teamId",k.team,"driverId",k.driver()?k.id:"","evidence",evidence,"kind",kind);
    }
    static List<JSONObject> pages(JSONObject j){ArrayList<JSONObject> a=new ArrayList<>();JSONObject p=DataStore.obj(DataStore.obj(j,"query"),"pages");Iterator<String> it=p.keys();while(it.hasNext())a.add(DataStore.obj(p,it.next()));return a;}
    static JSONObject discover(SeasonMedia.Key k){
        if(k==null||!k.valid())return null;
        try{return k.driver()?driver(k):logo(k);}catch(Exception e){return null;}
    }
    static boolean hasName(String text,String name){String n=WikiMedia.norm(name);return n.length()>=5&&WikiMedia.norm(text).contains(n);}
    static String driverDate(JSONObject i){String date=SeasonMedia.date(meta(i,"DateTimeOriginal"));return date;}
    static boolean f1Context(String t){return t.matches("(?s).*(grand prix|formula (one|1)|formel 1|f[ -]?1\\b|gp\\b|paddock|fanzone|driver parade).*");}
    static boolean portraitContext(String t){return t.matches("(?s).*(portrait|headshot|cropped|interview|press conference|paddock|fanzone|fan zone|driver parade|autograph|on stage|melbourne walk|pit lane|pitlane|podium).*");}
    static boolean carContext(String t){return t.matches("(?s).*(driving|drives|race car|racing car|in (his|the) car|at the wheel|onboard|qualifying session|during practice|chassis|side view|bolid|voiture|al volante|au volant).*");}
    static JSONObject driver(SeasonMedia.Key k)throws Exception{
        JSONObject d=ArchiveDb.driverMeta(k.id);String name=DataStore.driverName(d);if(name.equals("Unknown driver")||DataStore.str(d,"dateOfBirth").isEmpty())return null;
        String team=ArchiveDb.seasonTeamName(k.team,k.year);
        if(team.isEmpty())return null;
        int teams=ArchiveDb.teamsInSeason(k.id,k.year);
        if(teams>0&&!ArchiveDb.racedFor(k.id,k.team,k.year))return null;
        ArrayList<JSONObject> candidates=new ArrayList<>();
        // Commons' year category avoids choosing a current portrait from the main article.
        try{
            String category="Category:"+name+" in "+k.year;
            JSONObject root=ArchiveDb.json(COMMONS+"action=query&generator=categorymembers&gcmtype=file&gcmlimit=25&gcmtitle="+WikiMedia.enc(category)+"&prop=imageinfo&iiprop=url%7Cextmetadata%7Csize&iiurlwidth=640&format=json");
            candidates.addAll(pages(root));
        }catch(Exception ignored){}
        if(candidates.isEmpty())try{
            String search="\""+name+"\" "+k.year+" portrait";
            JSONObject root=ArchiveDb.json(COMMONS+"action=query&generator=search&gsrnamespace=6&gsrlimit=12&gsrsearch="+WikiMedia.enc(search)+"&prop=imageinfo&iiprop=url%7Cextmetadata%7Csize&iiurlwidth=640&format=json");
            candidates.addAll(pages(root));
        }catch(Exception ignored){}
        // A verified historical article image is an additional candidate, still subject to
        // capture-date, team/identity and portrait checks below.
        if(candidates.isEmpty()&&k.year>=2002)try{
            String cutoff=k.year+"-12-31T23:59:59Z";
            JSONObject p=WikiMedia.page(ArchiveDb.json(WIKI+"action=query&prop=revisions&redirects=1&rvprop=timestamp%7Ccontent&rvslots=main&rvlimit=1&rvstart="+WikiMedia.enc(cutoff)+"&titles="+WikiMedia.enc(name)+"&format=json"));
            JSONObject rev=DataStore.at(DataStore.arr(p,"revisions"),0);
            if(DataStore.str(rev,"timestamp").startsWith(k.year+"-")){
                String txt=DataStore.str(DataStore.obj(DataStore.obj(rev,"slots"),"main"),"*");
                Matcher m=Pattern.compile("(?im)^\\s*\\|\\s*image\\s*=\\s*(?:\\[\\[)?(?:File:|Image:)?([^|\\]\\n{}<>]+?\\.(?:png|webp|jpg|jpeg))\\s*(?:\\||\\]\\]|$)").matcher(txt);
                if(m.find())candidates.addAll(pages(ArchiveDb.json(COMMONS+"action=query&titles="+WikiMedia.enc("File:"+m.group(1).trim())+"&prop=imageinfo&iiprop=url%7Cextmetadata%7Csize&iiurlwidth=640&format=json")));
            }
        }catch(Exception ignored){}
        JSONObject best=null;int score=-1;
        for(JSONObject p:candidates){
            JSONObject i=DataStore.at(DataStore.arr(p,"imageinfo"),0);if(i.length()==0||!SeasonMedia.yearMatches(driverDate(i),k.year))continue;
            String title=DataStore.str(p,"title"),description=plain(meta(i,"ImageDescription")),all=(title+" "+description).toLowerCase(Locale.ROOT);
            // Full person name and explicit portrait context; a photo of a car is not a portrait.
            if(!hasName(title+" "+description,name)||!f1Context(all)||!portraitContext(all)||carContext(all))continue;
            boolean explicit=hasName(all,team) || all.contains(team.toLowerCase(Locale.ROOT));
            // A season with team substitutions requires an explicit team match.
            if(!explicit&&teams!=1)continue;
            JSONObject c=credit(p,i,k,"Photo capture date "+driverDate(i)+"; "+(explicit?"source names team":"driver competed for one constructor that season"),"identity_portrait");
            if(c==null)continue;int s=(explicit?10:0)+(all.contains("portrait")?6:0)+(all.contains("cropped")?4:0)+(i.optInt("height")>=i.optInt("width")?2:0);
            if(s>score){best=c;score=s;}
        }
        return best;
    }
    static JSONObject logo(SeasonMedia.Key k)throws Exception{
        String name=ArchiveDb.seasonTeamName(k.team,k.year);if(name.isEmpty())return null;
        // The article revision at season end supplies evidence of the logo in use at that time.
        // The image file itself must also have a Commons revision no later than season end.
        String cutoff=k.year+"-12-31T23:59:59Z";
        String[] titles={name+" (Formula One)",name+" (Formula One team)",name+" in Formula One",name+" F1 Team",name+" Racing","Scuderia "+name,name+" Motorsport",name};
        for(String title:titles)try{
            JSONObject p=WikiMedia.page(ArchiveDb.json(WIKI+"action=query&prop=revisions%7Cpageprops&redirects=1&rvprop=timestamp%7Ccontent%7Cids&rvslots=main&rvlimit=1&rvstart="+WikiMedia.enc(cutoff)+"&titles="+WikiMedia.enc(title)+"&format=json"));
            JSONObject rev=DataStore.at(DataStore.arr(p,"revisions"),0);String ts=DataStore.str(rev,"timestamp");
            if(!ts.startsWith(k.year+"-"))continue;
            String text=DataStore.str(DataStore.obj(DataStore.obj(rev,"slots"),"main"),"*");
            if(text.isEmpty())continue;
            String lower=text.toLowerCase(Locale.ROOT);
            if(!lower.contains("infobox formula one team")&&!lower.contains("infobox formula 1 team")&&!lower.contains("infobox f1 team"))continue;
            if(!hasName(DataStore.str(p,"title"),name))continue;
            Matcher m=Pattern.compile("(?im)^\\s*\\|\\s*(?:logo|image)\\s*=\\s*(?:\\[\\[)?(?:File:|Image:)?([^|\\]\\n{}<>]+?\\.(?:svg|png|webp|jpg|jpeg))\\s*(?:\\||\\]\\]|$)").matcher(text);
            if(!m.find())continue;
            String f=m.group(1).trim();if(!f.toLowerCase(Locale.ROOT).matches("(?s).*(logo|emblem|wordmark|symbol|badge|speedmark|brand).*"))continue;JSONObject file=WikiMedia.page(ArchiveDb.json(COMMONS+"action=query&titles="+WikiMedia.enc("File:"+f)+"&prop=imageinfo&iiprop=url%7Cextmetadata%7Csize%7Ctimestamp&iiurlwidth=640&iistart="+WikiMedia.enc(cutoff)+"&iilimit=1&format=json"));
            JSONObject i=DataStore.at(DataStore.arr(file,"imageinfo"),0);String uploaded=DataStore.str(i,"timestamp");
            if(uploaded.isEmpty()||uploaded.compareTo(cutoff)>0)continue;
            String evidence="Team article revision "+ts+" · https://en.wikipedia.org/w/index.php?oldid="+DataStore.str(rev,"revid");
            JSONObject c=credit(file,i,k,evidence,"logo");if(c!=null){c.put("eraVerified",true);return c;}
        }catch(Exception ignored){}
        return null;
    }
}
