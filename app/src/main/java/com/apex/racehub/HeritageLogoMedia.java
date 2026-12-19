package com.apex.racehub;

import org.json.*;
import java.util.*;

/** Reference artwork for historic constructor identities; never claim upload date is race-season evidence. */
final class HeritageLogoMedia {
    static boolean publicDomain(String license){
        String l=license.toLowerCase(Locale.ROOT);
        return l.contains("public domain")||l.startsWith("cc0")||l.startsWith("pd-");
    }
    static JSONObject lookup(JSONObject catalog,SeasonMedia.Key scope){
        if(scope==null||scope.driver()||scope.year>=2000)return new JSONObject();
        JSONObject team=DataStore.obj(catalog,scope.team);
        if(scope.year<team.optInt("first",Integer.MAX_VALUE)||scope.year>team.optInt("last",0))return new JSONObject();
        // A single selected identity reference, not a season/era-specific artwork lookup.
        return DataStore.obj(team,"canonicalReference");
    }
    // Historic logos are selected and reviewed offline before bundling.
    // A missing reference is intentionally blank; no unreviewed network lookup.
}
