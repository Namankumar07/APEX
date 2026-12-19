package com.apex.racehub;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Bundled licensed media, plus persistent cache for compatible official media. */
final class MediaAssets {
    interface Ready {void onReady(Bitmap bitmap);}
    static MediaAssets singleton;
    static synchronized MediaAssets of(Context context){
        if(singleton==null)singleton=new MediaAssets(context.getApplicationContext());return singleton;
    }
    final Context c; final StudioMedia studio; final JSONObject drivers,teams,offline,seasonal,historical,supplied,heritage,pre2016Headshots,modernPortraitReferences; final File dir;final android.content.SharedPreferences discovered;
    final Set<Integer> portraitOnlySeasons=new HashSet<>();
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService exec=Executors.newFixedThreadPool(4);
    final Map<String,List<Ready>> pending=new HashMap<>();
    final Map<String,Long> failed=new HashMap<>();
    // A fallback is never stored under the selected season's exact key.
    final Map<String,MediaChoice> fallbackChoices=Collections.synchronizedMap(new LinkedHashMap<String,MediaChoice>(32,.75f,true){@Override protected boolean removeEldestEntry(Map.Entry<String,MediaChoice> e){return size()>32;}});
    final Set<String> resolving=Collections.synchronizedSet(new HashSet<>());
    static final class MediaChoice {
        final Bitmap bitmap;final String label;final int rank;
        MediaChoice(Bitmap bitmap,String label,int rank){this.bitmap=bitmap;this.label=label;this.rank=rank;}
    }
    private final LruCache<String,Bitmap> memory=new LruCache<String,Bitmap>(32*1024*1024){
        @Override protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    MediaAssets(Context context){
        c=context;studio=new StudioMedia(c);ArchiveDb.initIds(c);discovered=c.getSharedPreferences("apex_discovered_media",0);JSONObject cat;
        try{cat=new JSONObject(DataStore.read(c.getAssets().open("data/media_catalog.json")));}catch(Exception e){cat=new JSONObject();}
        drivers=DataStore.obj(cat,"drivers");teams=DataStore.obj(cat,"teams");
        JSONObject bundled;try{bundled=new JSONObject(DataStore.read(c.getAssets().open("data/offline_media_credits.json")));}catch(Exception e){bundled=new JSONObject();}
        offline=bundled;JSONObject scoped;try{scoped=new JSONObject(DataStore.read(c.getAssets().open("data/season_media_catalog.json")));}catch(Exception e){scoped=new JSONObject();}JSONObject personal;
        try{personal=new JSONObject(DataStore.read(c.getAssets().open("data/user_season_media_catalog.json")));}catch(Exception e){personal=new JSONObject();}
        supplied=personal;for(Iterator<String> i=supplied.keys();i.hasNext();){String key=i.next();try{JSONObject selected=supplied.getJSONObject(key);String neutral=DataStore.obj(scoped,key).optString("neutralAsset");if(!neutral.isEmpty())selected.put("neutralAsset",neutral);scoped.put(key,selected);}catch(Exception ignored){}}
        seasonal=scoped;JSONObject historic;try{historic=new JSONObject(DataStore.read(c.getAssets().open("data/historical_media_catalog.json")));}catch(Exception e){historic=new JSONObject();}historical=historic;JSONObject oldTeams;try{oldTeams=new JSONObject(DataStore.read(c.getAssets().open("data/heritage_logo_catalog.json")));}catch(Exception e){oldTeams=new JSONObject();}heritage=oldTeams;JSONObject heads;try{heads=new JSONObject(DataStore.read(c.getAssets().open("data/pre2016_headshots.json")));}catch(Exception e){heads=new JSONObject();}pre2016Headshots=heads;JSONObject modern;try{modern=new JSONObject(DataStore.read(c.getAssets().open("data/modern_portrait_references.json")));}catch(Exception e){modern=new JSONObject();}modernPortraitReferences=modern;try{JSONArray years=new JSONArray(DataStore.read(c.getAssets().open("data/portrait_only_seasons.json")));for(int i=0;i<years.length();i++)portraitOnlySeasons.add(years.getInt(i));}catch(Exception ignored){}dir=new File(c.getFilesDir(),"apex_media_2026");dir.mkdirs();
    }
    static final String[] TEAM_IDS={"red_bull","ferrari","mclaren","mercedes","aston_martin","williams","alpine","haas","rb","audi","cadillac"};
    String[] teamIds(){
        LinkedHashSet<String> ids=new LinkedHashSet<>();DataStore data=new DataStore(c);
        int year=DataStore.year();JSONArray standings=DataStore.standings(data.get(year+"/constructorstandings"),false);
        JSONArray roster=DataStore.arr(DataStore.obj(DataStore.obj(data.get(year+"/constructors"),"MRData"),"ConstructorTable"),"Constructors");
        if(roster.length()==0)roster=ArchiveDb.rosterTeams(year);
        for(int i=0;i<roster.length();i++){JSONObject t=DataStore.at(roster,i);ArchiveDb.registerTeam(t);String id=canonicalTeam(DataStore.str(t,"constructorId"));if(!id.isEmpty())ids.add(id);}
        if(standings.length()==0&&ids.isEmpty())standings=DataStore.standings(data.get(data.latestStandingsYear()+"/constructorstandings"),false);
        for(int i=0;i<standings.length();i++){JSONObject team=DataStore.obj(DataStore.at(standings,i),"Constructor");ArchiveDb.registerTeam(team);String id=canonicalTeam(DataStore.str(team,"constructorId"));if(!id.isEmpty())ids.add(id);}
        if(ids.isEmpty())ids.addAll(Arrays.asList(TEAM_IDS));return ids.toArray(new String[0]);
    }
    static String canonicalTeam(String id){
        if(id==null)return "";if(id.equals("racing_bulls")||id.equals("racingbulls")||id.equals("rb_f1_team"))return "rb";
        if(id.equals("redbull")||id.equals("redbullracing"))return "red_bull";
        if(id.equals("haas_f1_team")||id.equals("haasf1team"))return "haas";
        if(id.equals("astonmartin"))return "aston_martin";
        return id;
    }
    static String driverKey(String id){return "driver:"+id;} // legacy identity key, distinct from season keys
    static String driverKey(int year,String id,String team){return SeasonMedia.driver(year,ArchiveDb.resolve(id),canonicalTeam(team));}
    static String logoKey(int year,String id){return SeasonMedia.logo(year,canonicalTeam(id));}
    static String logoKey(String id){return logoKey(DataStore.year(),id);}
    static String carKey(String id){return "car:"+canonicalTeam(id);}
    static final class Theme {
        final String id,name;final int accent,secondary,bg;
        Theme(String id,String name,int accent,int secondary,int bg){this.id=id;this.name=name;this.accent=accent;this.secondary=secondary;this.bg=bg;}
    }
    Theme theme(String id){
        id=canonicalTeam(id);JSONObject t=teams.optJSONObject(id);
        if(t==null){if(id.isEmpty()){id="red_bull";t=DataStore.obj(teams,id);}else{String name=DataStore.str(ArchiveDb.teamMeta(id),"name");int accent=Color.HSVToColor(new float[]{Math.floorMod(id.hashCode(),360),.70f,.95f});return new Theme(id,name.isEmpty()?id.replace('_',' '):name,accent,0xffe5e5e5,0xff171717);}}
        return new Theme(id,t.optString("name","Red Bull Racing"),color(t,"accent",0xff3157ed),color(t,"secondary",0xfffa3443),color(t,"background",0xff0c1534));
    }
    static int color(JSONObject j,String key,int fallback){try{return Color.parseColor(j.optString(key));}catch(Exception e){return fallback;}}
    String url(String key){
        SeasonMedia.Key selected=SeasonMedia.parse(key);if(selected!=null)return DataStore.str(DataStore.obj(seasonal,key),"remoteUrl");
        String[] p=key.split(":",2);if(p.length!=2)return "";
        if(p[0].equals("driver"))return DataStore.str(DataStore.obj(drivers,p[1]),"url");
        JSONObject j=DataStore.obj(teams,canonicalTeam(p[1]));
        return p[0].equals("logo")?DataStore.str(j,"colorLogo"):p[0].equals("car")?DataStore.str(j,"car"):"";
    }
    boolean known(String key){SeasonMedia.Key k=SeasonMedia.parse(key);if(k!=null)return k.valid();if(key.endsWith(":"))return false;return !url(key).isEmpty()||offline.has(key)||file(key).isFile()||key.startsWith("driver:")||key.startsWith("logo:");}
    private File oldFile(String key){return new File(dir,key.replace(':','_').replaceAll("[^A-Za-z0-9_-]","")+".webp");}
    private File file(String key){if(SeasonMedia.parse(key)!=null)return new File(dir,"season_"+key.replace(':','_').replaceAll("[^A-Za-z0-9_-]","")+".webp");return key.startsWith("logo:")?new File(dir,"original_"+key.substring(5).replaceAll("[^A-Za-z0-9_-]","")+".webp"):oldFile(key);}
    Bitmap decodeEmbedded(String key){JSONObject credit=DataStore.obj(SeasonMedia.parse(key)!=null?seasonal:offline,key);String asset=credit.optString("studioAsset",DataStore.str(credit,"asset"));if(asset.isEmpty())return null;try(InputStream in=c.getAssets().open(asset)){return BitmapFactory.decodeStream(in);}catch(IOException e){return null;}}
    Bitmap historicalReference(String key){
        Bitmap b=memory.get("historic:"+key);if(b!=null)return b;
        JSONObject j=DataStore.obj(historical,key);String path=j.optString("studioAsset",DataStore.str(j,"asset"));if(path.isEmpty())return null;
        try(InputStream in=c.getAssets().open(path)){b=BitmapFactory.decodeStream(in);if(b!=null)memory.put("historic:"+key,b);return b;}catch(IOException e){return null;}
    }
    String historicalLabel(String key,boolean driver){
        String d=DataStore.str(DataStore.obj(historical,key),"photoDate");java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?:19|20)[0-9]{2}").matcher(d);
        return (driver?"Reference portrait":"Reference logo")+(m.find()?" · "+m.group():"");
    }
    private Bitmap emblem(String key){if(!key.startsWith("logo:"))return null;String id=key.substring(5);if(!teams.has(id))return null;try(InputStream in=c.getAssets().open("team_emblems/"+id+".png")){return BitmapFactory.decodeStream(in);}catch(IOException e){return null;}}
    private Bitmap exactCached(String key){
        Bitmap b=memory.get(key);if(b!=null)return b;
        SeasonMedia.Key season=SeasonMedia.parse(key);
        if(season!=null){
            File chosen=userFile(key);if(chosen.isFile()){b=BitmapFactory.decodeFile(chosen.getAbsolutePath());if(b!=null){memory.put(key,b);return b;}}
            // Pre-2000 defaults use a single reference per constructor. Explicit user assignments still win.
            if(!season.driver()&&season.year<2000)return null;
            // User-supplied curated season media takes precedence over any stale discovered
            // image, while a new manual on-device assignment still wins above.
            if(supplied.has(key)){b=decodeEmbedded(key);if(b!=null){memory.put(key,b);return b;}}
            // Restore previously cached official 2026 portraits only when the catalog URL
            // explicitly identifies this driver, team and year. Never fetch new official art.
            if(season.driver()&&season.year==2026){b=legacyOfficial(season);if(b!=null){memory.put(key,b);return b;}}
            if(!season.driver()&&season.year==2026){b=emblem("logo:"+season.id);if(b!=null){memory.put(key,b);return b;}}
            File scoped=file(key);
            if(scoped.isFile()&&!season.driver()&&season.year>=2000&&verifiedLogoCredit(key)){b=BitmapFactory.decodeFile(scoped.getAbsolutePath());if(b!=null){memory.put(key,b);return b;}scoped.delete();}
            if(season.driver()&&!"portrait".equals(DataStore.str(DataStore.obj(seasonal,key),"kind")))return null;
            b=decodeEmbedded(key);if(b!=null){memory.put(key,b);return b;}
            return null;
        }
        if(key.startsWith("logo:")){b=emblem(key);if(b!=null){memory.put(key,b);return b;}}
        File f=file(key);if(f.isFile()){b=BitmapFactory.decodeFile(f.getAbsolutePath());if(b!=null){memory.put(key,b);return b;}f.delete();}
        b=decodeEmbedded(key);if(b!=null)memory.put(key,b);
        return b;
    }
    String legacyId(String driver){return ArchiveDb.driverIds.getOrDefault(driver,driver.replace('-','_'));}
    private Bitmap legacyOfficial(SeasonMedia.Key k){
        String legacy="driver:"+legacyId(k.id);
        if(discovered.contains("credit:"+legacy))return null;
        JSONObject cfg=DataStore.obj(drivers,legacy.substring(7));String u=DataStore.str(cfg,"url");
        String slug=DataStore.str(DataStore.obj(teams,k.team),"slug");
        if(!u.startsWith("https://media.formula1.com/")||slug.isEmpty()||!u.contains("/common/f1/2026/"+slug+"/"))return null;
        File f=oldFile(legacy);return f.isFile()?BitmapFactory.decodeFile(f.getAbsolutePath()):null;
    }
    private List<String> alternatives(SeasonMedia.Key k){
        TreeSet<String> all=new TreeSet<>();
        if(k.driver())all.add(SeasonMedia.driver(2026,k.id,k.team));
        for(Iterator<String> i=seasonal.keys();i.hasNext();)all.add(i.next());
        for(String stored:discovered.getAll().keySet())if(stored.startsWith("credit:"))all.add(stored.substring(7));
        ArrayList<String> matches=new ArrayList<>();
        for(String candidate:all){SeasonMedia.Key x=SeasonMedia.parse(candidate);if(x!=null&&SeasonMedia.sameIdentity(k,x)&&!candidate.equals(k.driver()?SeasonMedia.driver(k.year,k.id,k.team):SeasonMedia.logo(k.year,k.team)))matches.add(candidate);}
        // Compare seasons, giving priority to matching teams. No cross-team uniform is a team match.
        matches.sort(Comparator.comparingInt(a->SeasonMedia.distance(k,SeasonMedia.parse(a))));
        return matches;
    }
    private boolean verifiedLogoCredit(String key){
        try{
            JSONObject j=new JSONObject(discovered.getString("credit:"+key,"{}"));
            return j.optBoolean("eraVerified",false)&&SeasonMedia.reusable(j.optString("license"))&&"logo".equals(j.optString("kind"));
        }catch(Exception e){return false;}
    }
    private Bitmap readNeutral(JSONObject credit){
        String path=DataStore.str(credit,"neutralAsset");if(path.isEmpty())return null;
        Bitmap b=memory.get("neutralasset:"+path);if(b!=null)return b;
        try(InputStream in=c.getAssets().open(path)){b=BitmapFactory.decodeStream(in);if(b!=null)memory.put("neutralasset:"+path,b);return b;}catch(IOException e){return null;}
    }
    private File neutralFile(String id){return new File(dir,"neutral_v20_"+SeasonMedia.clean(id)+".webp");}
    private boolean portraitOnly(int year){return SeasonMedia.portraitOnly(year,portraitOnlySeasons);}
    private MediaChoice fallback(String key){
        SeasonMedia.Key k=SeasonMedia.parse(key);if(k==null||!k.valid())return null;
        MediaChoice prior=fallbackChoices.get(key);if(prior!=null)return prior;
        if(!k.driver()){
            if(k.year>=2000)return null;
            JSONObject art=HeritageLogoMedia.lookup(heritage,k);
            Bitmap logo=null;String asset=DataStore.str(art,"asset");
            if(!asset.isEmpty())try(InputStream in=c.getAssets().open(asset)){logo=BitmapFactory.decodeStream(in);}catch(IOException ignored){}
            if(logo==null)return null;
            MediaChoice choice=new MediaChoice(logo,"Reference logo",4);fallbackChoices.put(key,choice);return choice;
        }
        // Reviewed seasons: only vetted full supplied portraits, not neutral-headshot caches.
        // Explicit alternate year/team labels preserve the original portrait's provenance.
        if(portraitOnly(k.year)){
            JSONObject ref=DataStore.obj(modernPortraitReferences,key);
            String asset=ref.optString("asset");
            if(!asset.isEmpty())try(InputStream in=c.getAssets().open(asset)){
                Bitmap portrait=BitmapFactory.decodeStream(in);
                if(portrait!=null){
                    MediaChoice choice=new MediaChoice(portrait,ref.optString("label","Reference portrait"),2);
                    fallbackChoices.put(key,choice);return choice;
                }
            }catch(IOException ignored){}
            return null; // No headshot substitutes for supplied seasons.
        }
        // Remaining unreviewed historical seasons permit a nearest curated SAME-team
        // portrait. Clearly disclose its actual source year; never substitute another team's suit.
        for(String candidate:alternatives(k)){
            SeasonMedia.Key alt=SeasonMedia.parse(candidate);
            if(alt!=null&&alt.team.equals(k.team)&&"portrait".equals(DataStore.str(DataStore.obj(seasonal,candidate),"kind"))&&(supplied.has(candidate)||!DataStore.str(DataStore.obj(seasonal,candidate),"evidence").isEmpty())){
                Bitmap portrait=decodeEmbedded(candidate);if(portrait!=null){
                    MediaChoice choice=new MediaChoice(portrait,"Reference portrait · "+alt.year,2);fallbackChoices.put(key,choice);return choice;
                }
            }
        }
        // Across different teams, only identity-verified face crops are eligible.
        Bitmap b=readNeutral(DataStore.obj(pre2016Headshots,"driver:"+k.id));
        if(b==null)b=readNeutral(DataStore.obj(historical,"driver:"+k.id));
        if(b==null)b=readNeutral(DataStore.obj(offline,"driver:"+legacyId(k.id)));
        if(b==null)b=readNeutral(DataStore.obj(seasonal,key));
        if(b==null)for(String candidate:alternatives(k)){
            b=readNeutral(DataStore.obj(seasonal,candidate));if(b!=null)break;
        }
        if(b==null){File neutral=neutralFile(k.id);if(neutral.isFile())b=BitmapFactory.decodeFile(neutral.getPath());}
        if(b==null)return null;
        MediaChoice choice=new MediaChoice(b,"Reference headshot",3);fallbackChoices.put(key,choice);return choice;
    }
    private boolean curatedActive(String key){return supplied.has(key)&&!userFile(key).isFile();}
    Bitmap cached(String key){Bitmap raw=rawCached(key);return curatedActive(key)||displayLabel(key).startsWith("Reference ")?raw:studio.peek(key,raw);}
    Bitmap rawCached(String key){
        Bitmap b=exactCached(key);if(b!=null)return b;
        MediaChoice choice=fallback(key);return choice==null?null:choice.bitmap;
    }
    String displayLabel(String key){
        SeasonMedia.Key k=SeasonMedia.parse(key);if(k==null)return "";
        if(exactCached(key)!=null)return curatedActive(key)?DataStore.str(DataStore.obj(supplied,key),"referenceLabel"):"";
        MediaChoice choice=fallback(key);return choice==null?"":choice.label;
    }
    boolean lightLogo(String key){return false;}
    void styleLogo(ImageView view,String key){/* Transparent user-supplied emblems sit directly on the card. */}
    // Reject opaque rectangular photographs and trim padded transparent car renders.
    private Bitmap transparentCar(Bitmap b){
        if(b==null||!b.hasAlpha())return null;
        int w=b.getWidth(),h=b.getHeight();
        if(w<32||h<16)return null;
        int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);
        int x0=w,y0=h,x1=-1,y1=-1,clear=0;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int a=px[y*w+x]>>>24;
            if(a<=8)clear++;
            if(a>24){x0=Math.min(x0,x);y0=Math.min(y0,y);x1=Math.max(x1,x);y1=Math.max(y1,y);}
        }
        if(clear<px.length/12||x1<=x0||y1<=y0||(x1-x0+1)<1.65*(y1-y0+1))return null;
        return limit(Bitmap.createBitmap(b,x0,y0,x1-x0+1,y1-y0+1),640);
    }
    private Bitmap officialClockCar(String key){
        Bitmap b=memory.get("clock-official:"+key);if(b!=null)return b;
        File f=file(key);if(!f.isFile())return null;
        b=transparentCar(BitmapFactory.decodeFile(f.getAbsolutePath()));
        if(b!=null)memory.put("clock-official:"+key,b);
        return b;
    }
    Bitmap clockCar(String id){
        String key=carKey(id);Bitmap b=officialClockCar(key);if(b!=null)return b;
        b=memory.get("clock-fallback:"+key);if(b!=null)return b;
        String path=DataStore.str(DataStore.obj(offline,key),"clockAsset");
        if(path.isEmpty())return null;
        try(InputStream in=c.getAssets().open(path)){b=BitmapFactory.decodeStream(in);if(b!=null)memory.put("clock-fallback:"+key,b);return b;}catch(IOException e){return null;}
    }
    boolean needsOfficialCar(String key){return key.startsWith("car:")&&!url(key).isEmpty()&&officialClockCar(key)==null;}
    /** Always attempt the official transparent render once, even while an embedded photo is visible. */
    void requestOfficialCar(String key,Ready callback){
        if(!needsOfficialCar(key)){return;}
        synchronized(pending){
            if(failed.containsKey(key)&&System.currentTimeMillis()-failed.get(key)<5*60*1000)return;
            List<Ready> waiting=pending.get(key);if(waiting!=null){waiting.add(callback);return;}
            waiting=new ArrayList<>();waiting.add(callback);pending.put(key,waiting);
        }
        exec.submit(()->{
            Bitmap raw=download(key,url(key));Bitmap b=transparentCar(raw);if(b!=null){memory.put(key,raw);memory.put("clock-official:"+key,b);}
            List<Ready> callbacks;
            synchronized(pending){callbacks=pending.remove(key);if(b==null)failed.put(key,System.currentTimeMillis());else failed.remove(key);}
            final Bitmap render=b;if(callbacks!=null&&render!=null)main.post(()->{for(Ready cb:callbacks)try{cb.onReady(render);}catch(RuntimeException ignored){}});
        });
    }
    Bitmap teamMonogram(String id){
        String name=DataStore.str(ArchiveDb.teamMeta(id),"name");if(name.isEmpty())name=id.replace('_',' ');
        String[] parts=name.trim().split("[ -]+");String initials=parts.length>1?parts[0].substring(0,1)+parts[1].substring(0,1):name.substring(0,Math.min(3,name.length()));
        Bitmap b=Bitmap.createBitmap(192,192,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(theme(id).accent);p.setAlpha(55);canvas.drawRoundRect(10,10,182,182,24,24,p);p.setColor(0xffeeeeee);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));p.setTextSize(initials.length()>2?58:75);canvas.drawText(initials.toUpperCase(Locale.ROOT),96,96-(p.ascent()+p.descent())/2,p);return b;
    }
    void load(ImageView view,String key){load(view,key,null);}
    void load(ImageView view,String key,android.widget.TextView caption){
        view.setTag(key);styleLogo(view,key);SeasonMedia.Key k=SeasonMedia.parse(key);if(key.startsWith("driver:")||key.startsWith("logo:"))view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(k!=null&&!k.driver()&&k.year<2000)view.setImageDrawable(null);
        else view.setImageResource(key.startsWith("driver:")?R.drawable.ic_driver_placeholder:R.drawable.ic_team_placeholder);
        if(!known(key))return;
        request(key,b->{if(key.equals(view.getTag())){if(b!=null)view.setImageBitmap(b);else if(k!=null&&!k.driver()){if(k.year<2000)view.setImageDrawable(null);else view.setImageBitmap(teamMonogram(k.id));}styleLogo(view,key);
            String label=displayLabel(key);if(b==null&&k!=null)label=k.driver()?"Photo unavailable":"Logo unavailable";
            if(k!=null)view.setContentDescription(k.year+" "+(k.driver()?"driver portrait":"team emblem")+(label.isEmpty()?"":" · "+label));
            if(caption!=null){caption.setText(label);caption.setVisibility(label.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);}
        }});
    }
    void request(String key,Ready cb){
        requestRaw(key,raw->{
            if(raw==null){cb.onReady(null);return;}
            if(curatedActive(key)){cb.onReady(raw);return;} // preserve the reviewed alpha and logo inks
            boolean race=displayLabel(key).startsWith("Reference ");
            Bitmap shown=race?raw:studio.peek(key,raw);cb.onReady(shown);
            if(!race&&shown==raw)studio.prepare(key,raw,false,prepared->{
                Bitmap current=rawCached(key);
                if(current!=null&&studio.fingerprint(key,current).equals(studio.fingerprint(key,raw))){cb.onReady(prepared);if(SeasonMedia.parse(key)!=null&&SeasonMedia.parse(key).year==DataStore.year())StandingsWidget.update(c);}
            });
        });
    }
    private void requestRaw(String key,Ready cb){
        SeasonMedia.Key scope=SeasonMedia.parse(key);
        if(scope==null){requestLegacy(key,cb);return;}
        if(!scope.valid()){main.post(()->cb.onReady(null));return;}
        // Render the offline portrait straight away; don't make the entire standings wait
        // for slow network discovery. Upgrade independently when the actual year is found.
        Bitmap initial=rawCached(key);
        main.post(()->cb.onReady(initial));
        Bitmap exact=exactCached(key);
        if(exact!=null)return;
        // The app will not guess uniforms from a date or team name. Reusable discovery
        // is converted to a neutral headshot, while dated constructor logos use era evidence.
        if(initial!=null||(!scope.driver()&&scope.year<2000)|| (scope.driver()&&portraitOnly(scope.year)))return;
        String attempt="attempt21:"+(scope.driver()?"neutral:"+scope.id:key);
        long now=System.currentTimeMillis();
        if(now-discovered.getLong(attempt,0)<86400000L||!resolving.add(attempt))return;
        discovered.edit().putLong(attempt,now).apply();
        exec.submit(()->{
            try{
                if(scope.driver()){
                    String identity="identity:"+scope.id;
                    Bitmap raw=null;
                    File existing=oldFile(identity);
                    if(existing.isFile()&&discovered.contains("credit:"+identity))raw=BitmapFactory.decodeFile(existing.getPath());
                    // A previous version might have cached a dated photo without visually verifying
                    // its uniform. It can only supply a face crop, never a season-exact torso.
                    if(raw==null&&file(key).isFile()&&discovered.contains("credit:"+key))raw=BitmapFactory.decodeFile(file(key).getPath());
                    if(raw==null){
                        JSONObject generic=WikiMedia.discover(c,"driver:"+ArchiveDb.driverId(scope.id));
                        if(generic!=null){raw=download(identity,DataStore.str(generic,"url"));if(raw!=null)discovered.edit().putString("credit:"+identity,generic.toString()).apply();}
                    }
                    if(raw==null){
                        JSONObject generic=SeasonWikiMedia.discover(scope);
                        if(generic!=null){raw=download(identity,DataStore.str(generic,"url"));if(raw!=null)discovered.edit().putString("credit:"+identity,generic.toString()).apply();}
                    }
                    if(raw==null)return;
                    Bitmap head=studio.neutral(raw);
                    if(head==null)return; // Never expose unverified clothing if detection fails.
                    File f=neutralFile(scope.id),tmp=new File(dir,f.getName()+".tmp");
                    try(FileOutputStream os=new FileOutputStream(tmp)){if(!head.compress(Bitmap.CompressFormat.WEBP,94,os))return;}
                    if(!tmp.renameTo(f)){tmp.delete();return;}
                    fallbackChoices.clear();
                    main.post(()->{cb.onReady(rawCached(key));StandingsWidget.update(c);});
                }else{
                    JSONObject credit=SeasonWikiMedia.discover(scope);
                    if(credit!=null&&credit.optBoolean("eraVerified",false)&&!userFile(key).isFile()){
                        Bitmap b=download(key,DataStore.str(credit,"url"));
                        if(b!=null&&!userFile(key).isFile()){
                            discovered.edit().putString("credit:"+key,credit.toString()).apply();memory.put(key,b);
                            main.post(()->{cb.onReady(rawCached(key));StandingsWidget.update(c);ClockWidget.updateAll(c);});
                        }
                    }
                }
            }catch(Exception ignored){}finally{resolving.remove(attempt);}
        });
    }
    private void requestLegacy(String key,Ready cb){
        Bitmap have=memory.get(key);if(have!=null){main.post(()->cb.onReady(have));return;}
        final String u=url(key);if(!known(key)){main.post(()->cb.onReady(null));return;}
        synchronized(pending){
            if(failed.containsKey(key)&&System.currentTimeMillis()-failed.get(key)<90000){main.post(()->cb.onReady(null));return;}
            List<Ready> list=pending.get(key);if(list!=null){list.add(cb);return;}
            list=new ArrayList<>();list.add(cb);pending.put(key,list);
        }
        exec.submit(()->{
            Bitmap b=exactCached(key);if(b==null&&!u.isEmpty())b=download(key,u);
            if(b!=null)memory.put(key,b);final Bitmap result=b;
            List<Ready> list;
            synchronized(pending){list=pending.remove(key);if(result==null)failed.put(key,System.currentTimeMillis());else failed.remove(key);}
            if(list!=null)main.post(()->{for(Ready callback:list)try{callback.onReady(result);}catch(RuntimeException ignored){}});
        });
    }
    private Bitmap download(String key,String address){
        HttpURLConnection h=null;
        try{
            URL u=new URL(address);if(!"https".equals(u.getProtocol())||!("media.formula1.com".equals(u.getHost())||"upload.wikimedia.org".equals(u.getHost())||"thumb.wikimedia.org".equals(u.getHost())))return null;
            h=(HttpURLConnection)u.openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(8000);h.setReadTimeout(10000);
            h.setRequestProperty("User-Agent","APEX-RaceHub/1.4 (Android)");h.setRequestProperty("Accept","image/webp,image/*");
            if(h.getResponseCode()!=200)return null;
            byte[] bytes;try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>3*1024*1024)return null;out.write(buffer,0,n);}bytes=out.toByteArray();}
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
            if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>1600||bounds.outHeight>1600)return null;
            Bitmap b=BitmapFactory.decodeByteArray(bytes,0,bytes.length);if(b==null)return null;
            File f=file(key),tmp=new File(dir,f.getName()+".tmp");try(FileOutputStream os=new FileOutputStream(tmp)){os.write(bytes);}if(!tmp.renameTo(f))tmp.delete();return b;
        }catch(Exception e){return null;}finally{if(h!=null)h.disconnect();}
    }
    /** Bitmap sized for RemoteViews parcel limits; originals remain in the disk cache. */
    static Bitmap limit(Bitmap b,int max){if(b==null)return null;int side=Math.max(b.getWidth(),b.getHeight());if(side<=max)return b;float scale=(float)max/side;return Bitmap.createScaledBitmap(b,Math.max(1,Math.round(b.getWidth()*scale)),Math.max(1,Math.round(b.getHeight()*scale)),true);}
    void forWidget(String key,RemoteWidgetImage callback){
        Bitmap b=cached(key);if(b!=null)callback.set(b);else if(known(key))request(key,x->{if(x!=null)callback.set(x);});
    }
    private File userFile(String key){return new File(dir,"user_"+file(key).getName());}
    boolean saveUserImage(String key,android.net.Uri uri){
        SeasonMedia.Key k=SeasonMedia.parse(key);if(k==null||!k.valid()||uri==null)return false;
        try{
            BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream in=c.getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,bounds);}
            if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>22000||bounds.outHeight>22000)return false;
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;while(Math.max(bounds.outWidth,bounds.outHeight)/opt.inSampleSize>1200)opt.inSampleSize*=2;
            Bitmap bitmap;try(InputStream in=c.getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,opt);}
            if(bitmap==null)return false;Bitmap resized=limit(bitmap,960);File target=userFile(key),tmp=new File(dir,target.getName()+".tmp");
            try(FileOutputStream out=new FileOutputStream(tmp)){if(!resized.compress(Bitmap.CompressFormat.WEBP,92,out))return false;}
            if(!tmp.renameTo(target)){tmp.delete();return false;}
            discovered.edit().putString("credit:"+key,ArchiveDb.o("title",key,"license","User-supplied personal media","author","User-selected image","evidence","Manually assigned to this exact season and team","kind","user").toString()).apply();memory.put(key,resized);fallbackChoices.clear();return true;
        }catch(Exception e){return false;}
    }
    String discoveredKind(String key){try{return new JSONObject(discovered.getString("credit:"+key,"{}")).optString("kind","");}catch(Exception e){return "";}}
    String kind(String key){if(SeasonMedia.parse(key)!=null&&userFile(key).isFile())return "user";if(curatedActive(key))return DataStore.obj(supplied,key).optString("kind","");String found=discoveredKind(key);if(file(key).isFile()&&!found.isEmpty())return found;return DataStore.obj(seasonal,key).optString("kind","");}
    void prefetchRoster(){
        DataStore d=new DataStore(c);int year=d.latestStandingsYear();JSONArray a=DataStore.standings(d.get(year+"/driverstandings"),true);
        JSONArray roster=DataStore.arr(DataStore.obj(DataStore.obj(d.get(DataStore.year()+"/drivers"),"MRData"),"DriverTable"),"Drivers");
        for(int i=0;i<a.length();i++){JSONObject row=DataStore.at(a,i);DataStore.registerEntry(row);String id=DataStore.str(DataStore.obj(row,"Driver"),"driverId");if(!id.isEmpty())request(driverKey(year,id,DataStore.teamId(row)),b->{});}
        for(String id:teamIds())request(logoKey(DataStore.year(),id),b->{});
    }
    void refreshDiscovered(String key){request(key,b->{});}
    interface RemoteWidgetImage{void set(Bitmap b);}
}
