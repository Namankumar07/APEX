package com.apex.racehub;

import android.content.Context;
import org.json.*;
import java.net.URLEncoder;
import java.util.*;

/** Discover images using verified identity and Commons' reusable-license metadata. */
final class WikiMedia {
    static String enc(String x)throws Exception{return URLEncoder.encode(x,"UTF-8");}
    static JSONObject page(JSONObject root){JSONObject pages=DataStore.obj(DataStore.obj(root,"query"),"pages");Iterator<String> ids=pages.keys();return ids.hasNext()?DataStore.obj(pages,ids.next()):new JSONObject();}
    static JSONObject claims(JSONObject entity,String prop){JSONArray a=DataStore.arr(DataStore.obj(entity,"claims"),prop);return DataStore.obj(DataStore.at(a,0),"mainsnak");}
    static Object value(JSONObject entity,String prop){return DataStore.obj(claims(entity,prop),"datavalue").opt("value");}
    static String norm(String x){return java.text.Normalizer.normalize(x,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");}
    static String name(JSONObject entity){return DataStore.str(DataStore.obj(DataStore.obj(entity,"labels"),"en"),"value");}
    static boolean teamMatches(JSONObject entity,String wanted){
        String n=norm(wanted),label=norm(name(entity));if(n.isEmpty()||label.isEmpty())return false;
        if(label.equals(n)||label.equals(n+"f1team")||label.equals(n+"racing")||label.equals(n+"formulaone")||label.equals(n+"formulaoneteam"))return true;
        JSONArray aliases=DataStore.arr(DataStore.obj(entity,"aliases"),"en");for(int i=0;i<aliases.length();i++)if(norm(DataStore.str(DataStore.at(aliases,i),"value")).equals(n))return true;return false;
    }
    static JSONObject discover(Context ctx,String key){
        boolean driver=key.startsWith("driver:");if(!driver&&!key.startsWith("logo:"))return null;
        String id=key.substring(key.indexOf(':')+1);JSONObject meta=driver?ArchiveDb.driverMeta(id):ArchiveDb.teamMeta(id);
        String name=driver?DataStore.driverName(meta):DataStore.str(meta,"name"),dob=DataStore.str(meta,"dateOfBirth");
        if(name.isEmpty()||name.equals("Unknown driver")||driver&&dob.isEmpty())return null;
        String[] titles=driver?new String[]{name,name+" (racing driver)",name+" (Formula One driver)"}:new String[]{name+" (Formula One)",name+" (Formula One team)",name+" F1 Team",name};
        try{for(String title:titles){
            JSONObject p=page(ArchiveDb.json("https://en.wikipedia.org/w/api.php?action=query&prop=pageprops%7Cpageimages&piprop=name&pilicense=free&redirects=1&format=json&titles="+enc(title)));
            JSONObject props=DataStore.obj(p,"pageprops");String item=DataStore.str(props,"wikibase_item");if(!item.matches("Q[0-9]+")||props.has("disambiguation"))continue;
            JSONObject entity=DataStore.obj(DataStore.obj(ArchiveDb.json("https://www.wikidata.org/w/api.php?action=wbgetentities&props=claims%7Clabels%7Caliases&languages=en&format=json&ids="+item),"entities"),item);
            if(driver){Object birth=value(entity,"P569");if(!(birth instanceof JSONObject)||!DataStore.str((JSONObject)birth,"time").startsWith("+"+dob))continue;}else if(!teamMatches(entity,name))continue;
            Object image=value(entity,driver?"P18":"P154");if(driver&&!(image instanceof String))image=p.optString("pageimage","");if(!(image instanceof String)||((String)image).isEmpty())continue;
            JSONObject file=page(ArchiveDb.json("https://commons.wikimedia.org/w/api.php?action=query&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=640&format=json&titles="+enc("File:"+image)));
            JSONObject i=DataStore.at(DataStore.arr(file,"imageinfo"),0),ext=DataStore.obj(i,"extmetadata");String license=DataStore.str(DataStore.obj(ext,"LicenseShortName"),"value"),licenseUrl=DataStore.str(DataStore.obj(ext,"LicenseUrl"),"value");
            String lower=license.toLowerCase(Locale.ROOT);if(!SeasonMedia.reusable(license))continue;
            String url=i.optString("thumburl",DataStore.str(i,"url"));if(!url.startsWith("https://upload.wikimedia.org/")&&!url.startsWith("https://thumb.wikimedia.org/"))continue;
            String author=android.text.Html.fromHtml(DataStore.str(DataStore.obj(ext,"Artist"),"value"),android.text.Html.FROM_HTML_MODE_LEGACY).toString();
            return ArchiveDb.o("url",url,"title",name,"author",author,"license",license,"licenseUrl",licenseUrl,"source",DataStore.str(i,"descriptionurl"));
        }}catch(Exception ignored){}return null;
    }
}
