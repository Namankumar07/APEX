package com.apex.racehub;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int BG=RaceStyle.BG, CARD=RaceStyle.CARD, CARD2=RaceStyle.CARD2, TEXT=RaceStyle.TEXT, MUTED=RaceStyle.MUTED, RED=RaceStyle.RED, BORDER=RaceStyle.LINE, GREEN=0xff65dfac;
    final Handler handler=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    DataStore data; MediaAssets media; LinearLayout root,body,nav; ScrollView scroll; TextView status,clock; TextView[] countdownCells;
    int tab=0,standYear,calYear,resYear; boolean constructors=false,busy=false; String resultType="results",resultRound="last",compareA="",compareB="";
    String importMediaKey="";ImageView importImageView;Instant clockTarget; String notice=""; boolean active=true;int seenGeneration=-1,seenYear=DataStore.year();
    final String[] tabs={"Home","Standings","Calendar","Results","Insights"};
    final String[] symbols={"⌂","≡","▦","▤","↗"};
    final Runnable tick=new Runnable(){public void run(){if(countdownCells!=null&&clockTarget!=null){
        updateCountdown();
        if(!clockTarget.isAfter(Instant.now())&&tab==0)render(false);
    }handler.postDelayed(this,1000);}};
    void updateCountdown(){if(countdownCells==null||clockTarget==null)return;long[] a=DataStore.countdown(clockTarget,Instant.now());for(int i=0;i<4;i++)countdownCells[i].setText(String.format(Locale.UK,"%02d",a[i]));}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        data=new DataStore(this);media=MediaAssets.of(this);standYear=data.latestStandingsYear();calYear=DataStore.year();if(data.next(false)!=null)calYear=Integer.parseInt(DataStore.str(data.next(false).race,"season"));resYear=standYear;
        AutoSyncJob.schedule(this);if(getIntent().getBooleanExtra("open_standings",false))tab=1;render(false);handler.post(tick);refresh(false);}
    @Override protected void onDestroy(){active=false;handler.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
    @Override public void onResume(){super.onResume();if(data!=null){if(seenGeneration!=ArchiveDb.generation||seenYear!=DataStore.year()){seenGeneration=ArchiveDb.generation;seenYear=DataStore.year();if(tab==0&&!busy){standYear=data.latestStandingsYear();resYear=standYear;DataStore.Session next=data.next(false);if(next!=null)try{calYear=Integer.parseInt(DataStore.str(next.race,"season"));}catch(Exception ignored){}render(true);refresh(false);}}ApexWidget.update(this);StandingsWidget.update(this);ClockWidget.updateAll(this);ReminderReceiver.schedule(this);}}
    int dp(float v){return (int)(getResources().getDisplayMetrics().density*v+0.5f);}
    TextView t(String s,int size,int col,boolean bold){TextView x=new TextView(this);x.setText(s);x.setTextSize(size);x.setTextColor(col);x.setIncludeFontPadding(false);x.setGravity(Gravity.CENTER_VERTICAL);if(bold)x.setTypeface(Typeface.create(size>=19?"sans-serif-black":"sans-serif-medium",Typeface.NORMAL));return x;}
    GradientDrawable bg(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    LinearLayout col(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);return x;}
    LinearLayout row(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.HORIZONTAL);x.setGravity(Gravity.CENTER_VERTICAL);return x;}
    void add(LinearLayout x,View v){x.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void gap(LinearLayout x,int height){View v=new View(this);x.addView(v,new LinearLayout.LayoutParams(1,dp(height)));}
    void hgap(LinearLayout x,int width){View v=new View(this);x.addView(v,new LinearLayout.LayoutParams(dp(width),1));}
    void weight(LinearLayout x,View v){x.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void pad(View v,int a,int b,int c,int d){v.setPadding(dp(a),dp(b),dp(c),dp(d));}
    TextView button(String s,boolean chosen,Runnable on){TextView x=t(s,13,chosen?TEXT:MUTED,true);x.setGravity(Gravity.CENTER);pad(x,12,12,12,12);x.setBackground(RaceStyle.surface(this,chosen?0xffed2c15:CARD2,11,chosen?0xffff634e:0xff45413f));RaceStyle.elevate(x,chosen?4:1);RaceStyle.press(x);x.setOnClickListener(v->on.run());return x;}
    LinearLayout card(){LinearLayout x=new RaceStyle.TiltCard(this);pad(x,14,14,14,14);x.setBackground(RaceStyle.surface(this,CARD,17,BORDER));RaceStyle.elevate(x,4);return x;}
    void section(String title,String sub){gap(body,17);add(body,t(title,19,TEXT,true));if(sub!=null&&!sub.isEmpty()){gap(body,5);add(body,t(sub,12,MUTED,false));}gap(body,10);}
    void title(String title,String sub){add(body,t(title.toUpperCase(Locale.ROOT),27,TEXT,true));if(!sub.isEmpty()){gap(body,5);add(body,t(sub,12,MUTED,false));}gap(body,13);}
    void meta(LinearLayout box,String text){gap(box,9);add(box,t(text,11,MUTED,false));}
    void divider(LinearLayout x){View v=new View(this);v.setBackgroundColor(BORDER);x.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    void empty(String message){LinearLayout x=card();add(x,t(message,14,MUTED,false));add(body,x);}
    ZoneId zone(){String z=data.p.getString("timezone","IST");return z.equals("UTC")?ZoneOffset.UTC:z.equals("Local")?ZoneId.systemDefault():DataStore.IST;}
    String zoneLabel(){return data.p.getString("timezone","IST");}
    String when(Instant i){return DataStore.date(i,zone())+" "+zoneLabel();}
    ImageView mediaImage(String key,boolean portrait,int color){return mediaImage(key,portrait,color,null);}
    ImageView mediaImage(String key,boolean portrait,int color,TextView caption){
        ImageView v=new ImageView(this);v.setScaleType(portrait?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);
        v.setBackground(bg(portrait?ClockArt.alpha(color,35):0xff303030,12,ClockArt.alpha(color,75)));
        v.setClipToOutline(true);if(!portrait)v.setPadding(dp(5),dp(5),dp(5),dp(5));
        v.setContentDescription(portrait?"Driver portrait":"Team logo");media.load(v,key,caption);return v;
    }
    void raceHeading(LinearLayout parent,JSONObject race,int size){LinearLayout titleRow=row();String country=CountryFlags.country(race);if(!country.isEmpty()){titleRow.addView(CountryFlags.view(this,country),new LinearLayout.LayoutParams(dp(40),dp(30)));hgap(titleRow,10);}weight(titleRow,t(DataStore.str(race,"raceName"),size,TEXT,true));add(parent,titleRow);}
    void openCareer(String id,boolean compare,String other){openCareer(id,compare,other,0);}
    void openCareer(String id,boolean compare,String other,int year){Intent i=new Intent(this,CareerActivity.class).putExtra("compare",compare);if(year>0)i.putExtra("season",year);if(id!=null&&!id.isEmpty())i.putExtra("driver_id",id);if(other!=null&&!other.isEmpty())i.putExtra("driver_b",other);startActivity(i);}
    void clockStudio(){startActivity(new Intent(this,ClockStudioActivity.class));}
    ScrollView profileContent(JSONObject e,boolean driver,String description,int year){
        LinearLayout x=col();pad(x,20,8,20,12);String tid=DataStore.teamId(e);int color=teamColor(tid);
        String key=driver?MediaAssets.driverKey(year,DataStore.str(DataStore.obj(e,"Driver"),"driverId"),tid):MediaAssets.logoKey(year,tid);
        if(media.known(key)){
            TextView photoNote=t("",10,MUTED,false);photoNote.setVisibility(View.GONE);ImageView photo=mediaImage(key,driver,color,photoNote);photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            x.addView(photo,new LinearLayout.LayoutParams(-1,dp(driver?196:100)));
            if(!driver&&year==2026&&media.known(MediaAssets.carKey(tid))){gap(x,8);ImageView car=new ImageView(this);car.setScaleType(ImageView.ScaleType.FIT_CENTER);media.request(MediaAssets.carKey(tid),b->{if(b!=null)car.setImageBitmap(b);});x.addView(car,new LinearLayout.LayoutParams(-1,dp(76)));}
            gap(x,8);add(x,photoNote);gap(x,7);
            add(x,button("Choose your own season image",false,()->{importMediaKey=key;importImageView=photo;Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(pick,481);}catch(Exception ignored){Toast.makeText(this,"Image picker unavailable",Toast.LENGTH_SHORT).show();}}));gap(x,12);
        }
        add(x,t(description,14,TEXT,false));gap(x,10);add(x,button("Open official F1 "+year+" results ↗",false,()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.formula1.com/en/results/"+year+(driver?"/drivers":"/team"))));}catch(Exception ignored){Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show();}}));ScrollView sv=new ScrollView(this);sv.addView(x);return sv;
    }
    @Override protected void onActivityResult(int request,int result,Intent intent){super.onActivityResult(request,result,intent);
        if(request!=481||result!=RESULT_OK||intent==null||intent.getData()==null||importMediaKey.isEmpty())return;
        final String key=importMediaKey;final ImageView view=importImageView;final android.net.Uri uri=intent.getData();importMediaKey="";importImageView=null;
        worker.execute(()->{boolean ok=media.saveUserImage(key,uri);handler.post(()->{if(!active)return;if(ok){if(view!=null)media.load(view,key);render(true);StandingsWidget.update(this);}Toast.makeText(this,ok?"Season image saved":"Image could not be loaded",Toast.LENGTH_SHORT).show();});});
    }
    void render(boolean keep){
        if(!active)return;int old=keep&&scroll!=null?scroll.getScrollY():0;clock=null;countdownCells=null;clockTarget=null;
        root=col();root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=row();pad(header,17,10,15,7);
        LinearLayout brand=col();TextView logo=t("APEX",27,TEXT,true);logo.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC));logo.setLetterSpacing(0.13f);add(brand,logo);TextView tag=t("FORMULA 1  /  RACE HUB",9,RED,true);tag.setLetterSpacing(.10f);add(brand,tag);weight(header,brand);
        TextView studio=button("◷",false,this::clockStudio);studio.setTextSize(19);pad(studio,0,0,0,0);studio.setContentDescription("Team clock studio");header.addView(studio,new LinearLayout.LayoutParams(dp(42),dp(42)));hgap(header,8);
        TextView refresh=button(busy?"…":"↻",false,()->refresh(true));refresh.setTextSize(20);pad(refresh,0,0,0,0);refresh.setContentDescription("Refresh data");header.addView(refresh,new LinearLayout.LayoutParams(dp(46),dp(42)));hgap(header,8);
        TextView settings=button("⚙",false,this::settings);settings.setTextSize(19);pad(settings,0,0,0,0);settings.setContentDescription("Settings");header.addView(settings,new LinearLayout.LayoutParams(dp(46),dp(42)));add(root,header);View line=new View(this);line.setBackgroundColor(0xffbb2111);root.addView(line,new LinearLayout.LayoutParams(-1,dp(2)));
        status=t(notice.isEmpty()?"Race data · "+zoneLabel():notice,11,MUTED,false);pad(status,17,6,17,4);status.setOnClickListener(v->{LinearLayout x=col();add(x,t("Championship data",13,TEXT,true));meta(x,data.source(data.latestStandingsYear()+"/driverstandings"));gap(x,10);add(x,t("Next-season schedule",13,TEXT,true));meta(x,data.source((DataStore.year()+1)+"/races"));gap(x,10);add(x,t("Historical archive",13,TEXT,true));meta(x,ArchiveDb.ready()?"F1DB "+ArchiveDb.tag()+" · "+ArchiveDb.first+"–"+ArchiveDb.last:"Preparing offline archive");ApexDialogs.content(this,"Race data",notice.isEmpty()?"Data availability":notice,"",x,"Refresh",()->refresh(true));});add(root,status);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);body=col();pad(body,16,9,16,23);scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        switch(tab){case 0:home();break;case 1:standings();break;case 2:calendar();break;case 3:results();break;default:insights();}
        nav=row();nav.setBackgroundColor(0xff181716);pad(nav,6,7,6,8);
        for(int i=0;i<tabs.length;i++){final int k=i;LinearLayout item=col();item.setGravity(Gravity.CENTER);pad(item,2,6,2,5);if(i==tab)item.setBackground(RaceStyle.surface(this,0xff49231d,11,0xff8a3429));
            TextView icon=t(symbols[i],21,i==tab?RED:MUTED,true);icon.setGravity(Gravity.CENTER);add(item,icon);gap(item,4);
            TextView caption=t(tabs[i],10,i==tab?TEXT:MUTED,true);caption.setGravity(Gravity.CENTER);caption.setSingleLine(true);add(item,caption);
            RaceStyle.press(item);item.setOnClickListener(v->{tab=k;render(false);if(k==1)loadStandings(false);if(k==2)loadCalendar(false);if(k==3)loadResults(false);if(k==4)loadInsights(false);});weight(nav,item);}
        add(root,nav);if(old>0)scroll.post(()->scroll.scrollTo(0,old));updateCountdown();
    }
    void refresh(boolean forced){
        if(busy)return;int y=DataStore.year();String[] eps;
        if(tab==1)eps=new String[]{standYear+"/driverstandings",standYear+"/constructorstandings"};
        else if(tab==2)eps=new String[]{calYear+"/races"};
        else if(tab==3)eps=new String[]{resYear+"/races",resultEndpoint()};
        else eps=y>2026?new String[]{y+"/driverstandings",y+"/constructorstandings",y+"/races",(y+1)+"/races",y+"/last/results",y+"/drivers",y+"/constructors"}:new String[]{y+"/driverstandings",y+"/constructorstandings",y+"/races",(y+1)+"/races",y+"/last/results"};
        fetch(eps,forced,()->{if(tab==0){int previous=standYear;standYear=data.latestStandingsYear();if(resYear==previous)resYear=standYear;if(data.next(false)!=null)calYear=Integer.parseInt(DataStore.str(data.next(false).race,"season"));}});
    }
    void fetch(String[] eps,boolean force,Runnable done){
        if(busy){if(!force)handler.postDelayed(()->{if(active)fetch(eps,false,done);},1000);return;}
        boolean needs=force;for(String ep:eps)if(System.currentTimeMillis()-data.fetched(ep)>=300000)needs=true;
        if(!needs)return;busy=true;notice="Refreshing race data…";if(status!=null)status.setText(notice);
        worker.execute(()->{ArchiveDb.prepare(this);data.beginRefresh(force);int live=0,saved=0,official=0,missing=0;for(String ep:eps){DataStore.Refresh r=data.fetchDetailed(ep,force);switch(r){case LIVE:case EMPTY:live++;break;case OFFICIAL:official++;break;case SAVED:saved++;break;case UNAVAILABLE:missing++;break;}}
            for(String ep:eps)if(ep.matches("[0-9]{4}/driverstandings"))data.refreshTeamContributions(Integer.parseInt(ep.substring(0,4)),force);
            final int good=live,local=saved,officialCount=official,unavailable=missing;handler.post(()->{if(!active)return;busy=false;
                if(good>0)notice=(local>0||unavailable>0?"Data checked · some saved":"Data checked")+" · "+zoneLabel();else if(local>0||officialCount>0)notice="Saved race data · "+zoneLabel();else notice="Data unavailable · Tap refresh";
                if(force&&(local>0||unavailable>0))Toast.makeText(this,"Some online data could not be refreshed. Available saved records are still shown.",Toast.LENGTH_LONG).show();
                if(done!=null)done.run();seenGeneration=ArchiveDb.generation;ApexWidget.update(this);StandingsWidget.update(this);ClockWidget.updateAll(this);ReminderReceiver.schedule(this);render(true);});});
    }
    void home(){
        int y=data.latestStandingsYear();title("Race control","");
        DataStore.Session next=data.next(false);LinearLayout hero=card();hero.setBackground(RaceStyle.hero(this));RaceStyle.elevate(hero,7);
        LinearLayout highlight=row();TextView live=t("NEXT SESSION",10,RED,true);live.setLetterSpacing(.08f);weight(highlight,live);TextView tz=t(zoneLabel(),10,MUTED,true);highlight.addView(tz);add(hero,highlight);gap(hero,8);
        if(next!=null){
            raceHeading(hero,next.race,23);gap(hero,5);add(hero,t(next.kind+"  ·  "+next.circuit(),12,MUTED,false));gap(hero,13);
            clockTarget=next.start;countdownCells=new TextView[4];LinearLayout tiles=row();String[] units={"DAYS","HRS","MIN","SEC"};for(int i=0;i<4;i++){LinearLayout tile=col();tile.setGravity(Gravity.CENTER);tile.setBackground(RaceStyle.surface(this,0xff171615,10,0xff4e3a34));RaceStyle.elevate(tile,3);pad(tile,2,9,2,7);TextView num=t("00",25,i==3?RED:TEXT,true);num.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));num.setGravity(Gravity.CENTER);countdownCells[i]=num;add(tile,num);gap(tile,3);TextView unit=t(units[i],9,MUTED,true);unit.setGravity(Gravity.CENTER);add(tile,unit);weight(tiles,tile);if(i<3)hgap(tiles,6);}add(hero,tiles);updateCountdown();
            gap(hero,10);add(hero,t(when(next.start),12,TEXT,true));
            gap(hero,9);add(hero,button(next.race.optBoolean("testing")?"Testing schedule  ›":"Weekend schedule  ›",true,()->{tab=2;calYear=Integer.parseInt(DataStore.str(next.race,"season"));render(false);showWeekend(next.race);}));
            meta(hero,data.source(DataStore.str(next.race,"season")+(next.race.optBoolean("testing")?"/testing":"/races")));
        }else{add(hero,t("Schedule pending",25,TEXT,true));gap(hero,8);add(hero,t("The countdown will appear once a session time is published.",14,MUTED,false));}
        add(body,hero);
        DataStore.Session nextRace=data.next(true);
        if(nextRace!=null){gap(body,12);LinearLayout raceCard=card();add(raceCard,t("NEXT GRAND PRIX",11,RED,true));gap(raceCard,7);
            raceHeading(raceCard,nextRace.race,19);long[] count=DataStore.countdown(nextRace.start,Instant.now());
            meta(raceCard,when(nextRace.start)+" · "+count[0]+" days remaining");raceCard.setOnClickListener(v->showWeekend(nextRace.race));add(body,raceCard);}
        section(y+" championship", "");
        JSONArray ds=DataStore.standings(data.get(y+"/driverstandings"),true),cs=DataStore.standings(data.get(y+"/constructorstandings"),false);
        LinearLayout leaders=row();LinearLayout d=card(),c=card();
        add(d,t("DRIVERS",10,MUTED,true));gap(d,8);JSONObject driver=data.teamContributions(y,DataStore.parseRound(DataStore.standingsRound(data.get(y+"/driverstandings")))).primary(DataStore.at(ds,0));JSONObject di=DataStore.obj(driver,"Driver");
        TextView leaderPhotoNote=t("",9,MUTED,false);leaderPhotoNote.setVisibility(View.GONE);ImageView leaderPortrait=mediaImage(MediaAssets.driverKey(y,DataStore.str(di,"driverId"),DataStore.teamId(driver)),true,teamColor(DataStore.teamId(driver)),leaderPhotoNote);
        leaderPortrait.setScaleType(ImageView.ScaleType.FIT_CENTER);d.addView(leaderPortrait,new LinearLayout.LayoutParams(-1,dp(88)));gap(d,9);add(d,leaderPhotoNote);
        add(d,t(ds.length()==0?"—":DataStore.str(di,"familyName"),19,TEXT,true));gap(d,5);add(d,t(ds.length()==0?"Not published":DataStore.str(driver,"points")+" pts",14,RED,true));d.setOnClickListener(v->{tab=1;constructors=false;standYear=y;render(false);});weight(leaders,d);hgap(leaders,10);
        JSONObject team=DataStore.at(cs,0);add(c,t("CONSTRUCTORS",10,MUTED,true));gap(c,8);
        TextView leaderLogoNote=t("",9,MUTED,false);leaderLogoNote.setVisibility(View.GONE);ImageView leaderLogo=mediaImage(MediaAssets.logoKey(y,DataStore.teamId(team)),false,teamColor(DataStore.teamId(team)),leaderLogoNote);
        leaderLogo.setPadding(dp(12),dp(12),dp(12),dp(12));c.addView(leaderLogo,new LinearLayout.LayoutParams(-1,dp(88)));gap(c,9);add(c,leaderLogoNote);
        add(c,t(cs.length()==0?"—":DataStore.team(team),19,TEXT,true));gap(c,5);add(c,t(cs.length()==0?"Not published":DataStore.str(team,"points")+" pts",14,RED,true));c.setOnClickListener(v->{tab=1;constructors=true;standYear=y;render(false);});weight(leaders,c);add(body,leaders);
        if(ds.length()>1){JSONObject a=DataStore.at(ds,0),b=DataStore.at(ds,1);gap(body,12);LinearLayout card=card();add(card,t("WDC gap",13,MUTED,true));gap(card,5);add(card,t(formatNum(a.optDouble("points")-b.optDouble("points"))+" pts",26,TEXT,true));meta(card,DataStore.driverName(DataStore.obj(a,"Driver"))+" ahead of "+DataStore.driverName(DataStore.obj(b,"Driver")));add(body,card);}
        section("Driver archive","");careerShortcut();
        section("Team clock","Choose any of the 11 team designs for your Android home screen.");
        LinearLayout clockCard=card();String theme=ClockWidget.team(this,android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID);MediaAssets.Theme teamTheme=media.theme(theme);
        LinearLayout clockRow=row();ImageView clockLogo=mediaImage(MediaAssets.logoKey(theme),false,teamTheme.accent);clockRow.addView(clockLogo,new LinearLayout.LayoutParams(dp(49),dp(49)));hgap(clockRow,12);
        LinearLayout clockText=col();add(clockText,t("Widget studio",18,TEXT,true));gap(clockText,4);add(clockText,t(teamTheme.name+" · Live clock preview",12,MUTED,false));weight(clockRow,clockText);clockRow.addView(t("›",24,RED,true));add(clockCard,clockRow);clockCard.setOnClickListener(v->clockStudio());add(body,clockCard);
        section("Latest race","Classification after the race");JSONArray lr=DataStore.races(data.get(y+"/last/results"));
        if(lr.length()>0){JSONObject r=DataStore.at(lr,0);LinearLayout last=card();raceHeading(last,r,19);gap(last,12);JSONArray results=DataStore.arr(r,"Results");for(int i=0;i<Math.min(3,results.length());i++)entryRow(last,DataStore.at(results,i),true,DataStore.str(DataStore.at(results,i),"points")+" pts",false,y);
            gap(last,8);add(last,button("View classification",false,()->{tab=3;resYear=y;resultRound="last";resultType="results";render(false);loadResults(false);}));add(body,last);}
        else empty("Race results will appear after publication.");
    }
    void careerShortcut(){LinearLayout c=card();c.setBackground(RaceStyle.hero(this));LinearLayout r=row();LinearLayout x=col();add(x,t("Career statistics",18,TEXT,true));gap(x,5);add(x,t((ArchiveDb.ready()?ArchiveDb.count:25)+" drivers · seasons, wins, poles and more",11,0xffc6bbaf,false));weight(r,x);r.addView(t("›",24,RaceStyle.RED,true));add(c,r);gap(c,10);LinearLayout actions=row();weight(actions,button("Driver history",false,()->openCareer(null,false,null)));hgap(actions,7);weight(actions,button("Compare drivers",true,()->openCareer(null,true,null)));add(c,actions);c.setOnClickListener(v->openCareer(null,false,null));add(body,c);}
    void yearButton(int current,java.util.function.IntConsumer callback){
        LinearLayout r=row();TextView a=t("SEASON",11,MUTED,true);weight(r,a);
        r.addView(button(current+"  ▾",false,()->chooseYear(current,callback)));add(body,r);gap(body,12);
    }
    void chooseYear(int current,java.util.function.IntConsumer cb){
        int max=DataStore.year()+1;ApexDialogs.choose(this,"Select season","Formula 1 calendar years",ApexDialogs.years(max,1950),Math.max(0,max-current),"Search year",w->cb.accept(max-w));
    }
    void loadStandings(boolean force){fetch(new String[]{standYear+"/driverstandings",standYear+"/constructorstandings"},force,null);}
    void loadInsights(boolean force){int y=data.latestStandingsYear();fetch(new String[]{y+"/driverstandings",y+"/constructorstandings"},force,null);}
    void standings(){
        title("Championship","Drivers’ and constructors’ standings");
        yearButton(standYear,y->{standYear=y;render(false);loadStandings(false);});
        LinearLayout sw=row();weight(sw,button("Drivers",!constructors,()->{constructors=false;render(false);loadStandings(false);}));hgap(sw,8);weight(sw,button("Constructors",constructors,()->{constructors=true;render(false);loadStandings(false);}));add(body,sw);gap(body,12);
        String ep=standYear+(constructors?"/constructorstandings":"/driverstandings");JSONObject j=data.get(ep);JSONArray list=DataStore.standings(j,!constructors);
        if(list.length()==0){empty("No standings available for this season yet. Tap refresh to check the data source.");return;}
        LinearLayout header=row();pad(header,10,0,10,6);header.addView(t("POS",10,MUTED,true),new LinearLayout.LayoutParams(dp(42),-2));weight(header,t(constructors?"TEAM":"DRIVER",10,MUTED,true));header.addView(t("POINTS",10,MUTED,true));add(body,header);
        TeamPoints splits=data.teamContributions(standYear,DataStore.parseRound(DataStore.standingsRound(j)));
        LinearLayout table=card();pad(table,11,6,11,6);for(int i=0;i<list.length();i++){
            JSONObject x=DataStore.at(list,i);
            if(!constructors){
                // Preserve official driver position / total; actual team membership comes from race and sprint results.
                x=splits.primary(x);String details=splits.driverSummary(DataStore.str(DataStore.obj(x,"Driver"),"driverId"));
                if(!details.isEmpty())try{x=new JSONObject(x.toString());x.put("TeamPointsLabel",details);}catch(Exception ignored){}
            }
            entryRow(table,x,!constructors,DataStore.str(x,"points"),true,standYear);
            if(constructors)teamRoster(table,splits,DataStore.teamId(x));
            if(i<list.length()-1)divider(table);
        }add(body,table);meta(body,"After round "+DataStore.standingsRound(j)+" · "+data.source(ep));
        meta(body,splits.complete?"Team breakdowns: race + sprint points actually earned. Historical counted scores and constructor rules can differ.":"Team point breakdown available through round "+splits.throughRound+"; later classifications pending.");
        meta(body,"Season media where available; labelled reference portraits or team initials otherwise.");
    }
    void teamRoster(LinearLayout box,TeamPoints splits,String team){
        for(TeamPoints.Entry e:splits.forTeam(team)){
            LinearLayout line=row();pad(line,38,3,4,6);
            TextView label=t("",9,MUTED,false);label.setVisibility(View.GONE);ImageView portrait=mediaImage(MediaAssets.driverKey(splits.year,DataStore.str(e.driver,"driverId"),e.teamId),true,teamColor(e.teamId),label);
            line.addView(portrait,new LinearLayout.LayoutParams(dp(24),dp(26)));hgap(line,7);
            LinearLayout name=col();add(name,t(DataStore.driverName(e.driver),11,MUTED,false));add(name,label);weight(line,name);
            line.addView(t(TeamPoints.number(e.points)+" pts",11,TEXT,true));add(box,line);
        }
        if(!splits.forTeam(team).isEmpty())gap(box,6);
    }
    int teamColor(String id){switch(id){case "red_bull":return 0xff4776ff;case "ferrari":return 0xffed414d;case "mercedes":return 0xff32d4ca;case "mclaren":return 0xffff9a35;case "aston_martin":return 0xff47ad83;case "williams":return 0xff5ea2ff;case "alpine":return 0xfff781bb;case "haas":return 0xffc9cdd6;case "rb":case "racing_bulls":return 0xff8ca4ff;case "audi":return 0xffdf5964;case "cadillac":return 0xffc5a9e0;default:return 0xff9faabc;}}
    void entryRow(LinearLayout container,JSONObject e,boolean driver,String value,boolean clickable,int year){DataStore.registerEntry(e);
        LinearLayout r=row();pad(r,0,11,0,11);TextView pos=t(DataStore.str(e,"position"),16,MUTED,true);pos.setGravity(Gravity.CENTER);r.addView(pos,new LinearLayout.LayoutParams(dp(31),-2));
        View stripe=new View(this);int teamAccent=teamColor(DataStore.teamId(e));stripe.setBackground(bg(teamAccent,2,0));r.addView(stripe,new LinearLayout.LayoutParams(dp(3),dp(45)));hgap(r,7);
        JSONObject di=DataStore.obj(e,"Driver");String key=driver?MediaAssets.driverKey(year,DataStore.str(di,"driverId"),DataStore.teamId(e)):MediaAssets.logoKey(year,DataStore.teamId(e));
        TextView photoNote=t("",9,0xffc5b29f,false);photoNote.setVisibility(View.GONE);ImageView photo=mediaImage(key,driver,teamAccent,photoNote);r.addView(photo,new LinearLayout.LayoutParams(dp(driver?53:43),dp(driver?58:43)));hgap(r,8);
        LinearLayout names=col();add(names,t(driver?DataStore.driverName(di):DataStore.team(e),14,TEXT,true));
        gap(names,5);String sub=driver?DataStore.team(e):DataStore.str(DataStore.obj(e,"Constructor"),"nationality");
        if(e.has("wins"))sub+=(sub.isEmpty()?"":" · ")+DataStore.str(e,"wins")+" wins";
        if(driver){LinearLayout teamRow=row();String teamKey=MediaAssets.logoKey(year,DataStore.teamId(e));if(media.known(teamKey)){ImageView badge=new ImageView(this);badge.setScaleType(ImageView.ScaleType.FIT_CENTER);media.load(badge,teamKey);teamRow.addView(badge,new LinearLayout.LayoutParams(dp(16),dp(16)));hgap(teamRow,5);}weight(teamRow,t(sub,11,MUTED,false));add(names,teamRow);}else add(names,t(sub,11,MUTED,false));if(e.has("TeamPointsLabel")){gap(names,3);add(names,t(DataStore.str(e,"TeamPointsLabel"),10,MUTED,false));}add(names,photoNote);weight(r,names);hgap(r,8);TextView points=t(value,14,TEXT,true);points.setGravity(Gravity.END);r.addView(points);add(container,r);
        if(clickable)r.setOnClickListener(v->showEntry(e,driver,year));
    }
    void showEntry(JSONObject e,boolean driver,int year){
        JSONObject d=DataStore.obj(e,"Driver");StringBuilder b=new StringBuilder();
        if(driver){b.append(DataStore.team(e)).append("\nDriver code: ").append(DataStore.str(d,"code")).append("\nNumber: ").append(DataStore.str(d,"permanentNumber")).append("\nNationality: ").append(DataStore.str(d,"nationality")).append("\nDate of birth: ").append(DataStore.str(d,"dateOfBirth"));}
        else b.append("Nationality: ").append(DataStore.str(DataStore.obj(e,"Constructor"),"nationality"));
        b.append("\nPosition: ").append(DataStore.str(e,"position")).append("\nPoints: ").append(DataStore.str(e,"points")).append("\nWins: ").append(DataStore.str(e,"wins"));
        TeamPoints split=data.teamContributions(year,DataStore.parseRound(DataStore.standingsRound(data.get(year+"/driverstandings"))));
        if(driver){String text=split.driverSummary(DataStore.str(d,"driverId"));if(!text.isEmpty())b.append("\nEarned by team: ").append(text);}
        else{List<TeamPoints.Entry> roster=split.forTeam(DataStore.teamId(e));if(!roster.isEmpty()){b.append("\n\nDriver points earned for this team:");for(TeamPoints.Entry item:roster)b.append("\n").append(DataStore.driverName(item.driver)).append(" · ").append(TeamPoints.number(item.points)).append(" pts");}}
        if(!split.complete)b.append("\nTeam breakdown through round ").append(split.throughRound);
        AlertDialog.Builder a=new AlertDialog.Builder(this).setTitle(driver?DataStore.driverName(d):DataStore.team(e)).setView(profileContent(e,driver,b.toString(),year)).setPositiveButton("Close",null);
        if(driver&&CareerStore.of(this).entry(DataStore.str(d,"driverId")).length()>0)a.setNeutralButton("Career history",(di,w)->openCareer(DataStore.str(d,"driverId"),false,null,year));a.show();
    }
    void loadCalendar(boolean f){fetch(new String[]{calYear+"/races"},f,null);}
    void calendar(){
        title("Race calendar","All times shown in "+zoneLabel());yearButton(calYear,y->{calYear=y;render(false);loadCalendar(false);});
        JSONArray races=DataStore.races(data.get(calYear+"/races"));if(races.length()==0){empty("Schedule not available yet. Refresh to check for updates.");return;}
        meta(body,data.source(calYear+"/races"));gap(body,10);
        if(DataStore.races(data.get(calYear+"/testing")).length()>0){JSONObject test=DataStore.at(DataStore.races(data.get(calYear+"/testing")),0);LinearLayout testing=card();add(testing,t("PRE-SEASON TESTING",11,RED,true));gap(testing,7);raceHeading(testing,test,18);meta(testing,"Four scheduled testing days");testing.setOnClickListener(v->showWeekend(test));add(body,testing);gap(body,10);}
        for(int i=0;i<races.length();i++){JSONObject race=DataStore.at(races,i);Instant time=DataStore.time(race);boolean past=time!=null&&time.isBefore(Instant.now());
            LinearLayout c=card();LinearLayout top=row();TextView rnd=t("R"+DataStore.str(race,"round"),12,RED,true);pad(rnd,8,6,8,6);rnd.setBackground(bg(0xff432620,8,0));top.addView(rnd);hgap(top,8);top.addView(CountryFlags.view(this,CountryFlags.country(race)),new LinearLayout.LayoutParams(dp(36),dp(27)));hgap(top,9);
            LinearLayout names=col();add(names,t(DataStore.str(race,"raceName"),17,TEXT,true));gap(names,4);add(names,t(DataStore.str(DataStore.obj(race,"Circuit"),"circuitName"),12,MUTED,false));weight(top,names);top.addView(t(past?"✓":"›",19,past?GREEN:MUTED,true));add(c,top);
            gap(c,9);add(c,t(time==null?DataStore.str(race,"date")+" · time pending":when(time),12,TEXT,false));if(race.has("Sprint"))meta(c,"Sprint weekend");c.setOnClickListener(v->showWeekend(race));add(body,c);gap(body,9);
        }
    }
    void showWeekend(JSONObject race){
        LinearLayout x=col();JSONObject loc=DataStore.obj(DataStore.obj(race,"Circuit"),"Location");
        add(x,t(DataStore.str(DataStore.obj(race,"Circuit"),"circuitName"),15,TEXT,true));gap(x,4);add(x,t(DataStore.str(loc,"locality")+", "+DataStore.str(loc,"country"),12,MUTED,false));gap(x,12);
        List<DataStore.Session> sessions=DataStore.sessions(race);for(DataStore.Session ss:sessions){
            LinearLayout tile=row();pad(tile,11,10,11,10);boolean grand=ss.kind.equals("Race");tile.setBackground(RaceStyle.surface(this,grand?0xff46221d:0xff252322,12,grand?RED:BORDER));
            View strip=new View(this);strip.setBackgroundColor(grand?RED:ss.start.isBefore(Instant.now())?0xff77716c:0xffd29d6b);tile.addView(strip,new LinearLayout.LayoutParams(dp(3),dp(36)));hgap(tile,9);
            LinearLayout left=col();add(left,t(ss.kind,14,TEXT,true));gap(left,4);add(left,t(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM",Locale.UK).withZone(zone()).format(ss.start),11,MUTED,false));weight(tile,left);
            LinearLayout right=col();TextView hm=t(java.time.format.DateTimeFormatter.ofPattern("HH:mm",Locale.UK).withZone(zone()).format(ss.start),19,grand?RED:TEXT,true);hm.setGravity(Gravity.END);add(right,hm);TextView z=t(zoneLabel(),10,MUTED,true);z.setGravity(Gravity.END);add(right,z);tile.addView(right);add(x,tile);gap(x,7);
        }
        if(sessions.isEmpty())add(x,t("Session times have not been published yet.",13,MUTED,false));else if(!race.optBoolean("testing")&&sessions.size()<5){gap(x,3);add(x,t("Only published session times are shown.",11,MUTED,false));}
        String subtitle=race.optBoolean("testing")?"PRE-SEASON TESTING":"ROUND "+DataStore.str(race,"round")+" · "+DataStore.str(race,"season");
        ApexDialogs.content(this,DataStore.str(race,"raceName"),subtitle,CountryFlags.country(race),x,race.optBoolean("testing")?null:"Race results",()->{resYear=Integer.parseInt(DataStore.str(race,"season"));resultRound=DataStore.str(race,"round");resultType="results";tab=3;render(false);loadResults(false);});
    }
    String resultEndpoint(){return resYear+"/"+resultRound+"/"+resultType;}
    void loadResults(boolean force){fetch(new String[]{resYear+"/races",resultEndpoint()},force,null);}
    void results(){
        title("Race results","Recorded session classifications");yearButton(resYear,y->{resYear=y;resultRound="last";render(false);loadResults(false);});
        JSONObject selectedRace=new JSONObject();if(resultRound.equals("last"))selectedRace=DataStore.at(DataStore.races(data.get(resYear+"/last/results")),0);else{JSONArray selectionRaces=DataStore.races(data.get(resYear+"/races"));for(int i=0;i<selectionRaces.length();i++){JSONObject item=DataStore.at(selectionRaces,i);if(resultRound.equals(DataStore.str(item,"round"))){selectedRace=item;break;}}}LinearLayout picker=new RaceStyle.TiltCard(this);picker.setOrientation(LinearLayout.HORIZONTAL);picker.setGravity(Gravity.CENTER_VERTICAL);pad(picker,12,10,12,10);picker.setBackground(RaceStyle.surface(this,CARD2,12,BORDER));if(!CountryFlags.country(selectedRace).isEmpty()){picker.addView(CountryFlags.view(this,CountryFlags.country(selectedRace)),new LinearLayout.LayoutParams(dp(36),dp(27)));hgap(picker,10);}weight(picker,t(selectedRace.length()>0?DataStore.str(selectedRace,"raceName"):(resultRound.equals("last")?"Latest round":"Round "+resultRound),14,TEXT,true));picker.addView(t("▾",19,RED,true));picker.setOnClickListener(v->chooseRound());add(body,picker);gap(body,10);
        String[] labels={"Race","Qualifying","Sprint","Practice 1","Practice 2","Practice 3","Practice 4","Sprint qualifying","Pre-qualifying","Warm-up","Qualifying 1","Qualifying 2"},keys={"results","qualifying","sprint","practice1","practice2","practice3","practice4","sprintqualifying","prequalifying","warmup","qualifying1","qualifying2"};
        int pos=Arrays.asList(keys).indexOf(resultType);add(body,button("Session · "+labels[Math.max(0,pos)]+"  ▾",false,()->{ArrayList<ApexDialogs.Option> opts=new ArrayList<>();for(String label:labels)opts.add(new ApexDialogs.Option(label));ApexDialogs.choose(this,"Session","Published classifications",opts,pos,null,i->{resultType=keys[i];render(false);loadResults(false);});}));gap(body,13);
        JSONObject j=data.get(resultEndpoint());JSONArray races=DataStore.races(j);if(races.length()==0){empty("No classification published or cached for this selection. Choose another round, or refresh.");return;}
        JSONObject race=DataStore.at(races,0);raceHeading(body,race,22);gap(body,7);
        add(body,t(DataStore.str(race,"date")+" · Round "+DataStore.str(race,"round"),12,MUTED,false));gap(body,13);
        String key=ArchiveDb.resultKey(resultType);JSONArray items=DataStore.arr(race,key);
        if(items.length()==0){empty("Classification unavailable.");return;}
        LinearLayout c=card();pad(c,11,6,11,6);
        for(int i=0;i<items.length();i++){JSONObject e=DataStore.at(items,i);String value;
            if(resultType.equals("qualifying")){value="—";for(String k:new String[]{"Q3","Q2","Q1"}){String v=e.optString(k,"");if(!v.isEmpty()&&!v.equals("null")){value=v;break;}}}else if(ArchiveDb.archiveOnly(resultEndpoint()))value=e.optString("DisplayValue","—");else value=DataStore.str(e,"points")+" pts";
            entryRow(c,e,true,value,false,resYear);View previous=c.getChildAt(c.getChildCount()-1);previous.setOnClickListener(v->resultDetails(race,e));if(i<items.length()-1)divider(c);}
        add(body,c);meta(body,data.source(resultEndpoint()));
    }
    void chooseRound(){
        JSONArray rs=DataStore.races(data.get(resYear+"/races"));ArrayList<ApexDialogs.Option> options=new ArrayList<>();ArrayList<String> ids=new ArrayList<>();JSONObject latest=DataStore.at(DataStore.races(data.get(resYear+"/last/results")),0);options.add(new ApexDialogs.Option("Latest round",DataStore.str(latest,"raceName"),"",CountryFlags.country(latest)));ids.add("last");
        for(int i=0;i<rs.length();i++){JSONObject r=DataStore.at(rs,i);String id=DataStore.str(r,"round");ids.add(id);options.add(new ApexDialogs.Option(DataStore.str(r,"raceName"),"Round "+id+" · "+DataStore.str(r,"date"),"",CountryFlags.country(r)));}
        ApexDialogs.choose(this,"Select Grand Prix",String.valueOf(resYear)+" season",options,ids.indexOf(resultRound),"Search race or country",w->{resultRound=ids.get(w);render(false);loadResults(false);});
    }
    void resultDetails(JSONObject race,JSONObject e){
        JSONObject d=DataStore.obj(e,"Driver");StringBuilder b=new StringBuilder(DataStore.team(e)+"\nPosition: "+DataStore.str(e,"position"));
        for(String k:new String[]{"grid","laps","status","points","Q1","Q2","Q3"})if(e.has(k))b.append("\n").append(k.substring(0,1).toUpperCase(Locale.UK)).append(k.substring(1)).append(": ").append(DataStore.str(e,k));
        if(e.has("Time"))b.append("\nTime: ").append(DataStore.str(DataStore.obj(e,"Time"),"time"));if(e.has("FastestLap"))b.append("\nFastest lap: ").append(DataStore.str(DataStore.obj(DataStore.obj(e,"FastestLap"),"Time"),"time"));
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(DataStore.driverName(d)).setView(profileContent(e,true,b.toString(),resYear)).setPositiveButton("Close",null);
        if(resultType.equals("results"))dialog.setNeutralButton("Lap times",(a,w)->lapTimes(race,d));dialog.show();
    }
    void lapTimes(JSONObject race,JSONObject driver){
        String ep=DataStore.str(race,"season")+"/"+DataStore.str(race,"round")+"/drivers/"+DataStore.str(driver,"driverId")+"/laps";
        ProgressDialog p=ProgressDialog.show(this,"Lap times","Fetching lap data…",true,true);
        worker.execute(()->{data.fetch(ep,false);JSONArray r=DataStore.races(data.get(ep));JSONArray laps=DataStore.arr(DataStore.at(r,0),"Laps");StringBuilder b=new StringBuilder();
            for(int i=0;i<laps.length();i++){JSONObject lap=DataStore.at(laps,i);JSONObject timing=DataStore.at(DataStore.arr(lap,"Timings"),0);b.append("Lap ").append(DataStore.str(lap,"number")).append("    ").append(DataStore.str(timing,"time")).append("\n");}
            handler.post(()->{if(!active)return;p.dismiss();new AlertDialog.Builder(this).setTitle(DataStore.driverName(driver)+" · laps").setMessage(b.length()==0?"Lap timing is not available for this race.":b.toString()).setPositiveButton("Close",null).show();});});
    }
    String formatNum(double x){return Double.isNaN(x)?"—":x==(long)x?String.valueOf((long)x):String.format(Locale.UK,"%.1f",x);}
    void bar(LinearLayout x,String name,double points,double max,int color){LinearLayout r=row();weight(r,t(name,13,TEXT,true));r.addView(t(formatNum(points)+" pts",13,TEXT,true));add(x,r);gap(x,7);LinearLayout track=row();track.setBackground(bg(0xff393431,6,0));View fill=new View(this);fill.setBackground(bg(color,6,0));float fraction=(float)Math.max(0,Math.min(1,max==0?0:points/max));track.addView(fill,new LinearLayout.LayoutParams(0,dp(8),fraction));View remain=new View(this);track.addView(remain,new LinearLayout.LayoutParams(0,dp(8),1-fraction));add(x,track);gap(x,16);}
    void carShortcut(){LinearLayout c=card();c.setBackground(RaceStyle.hero(this));add(c,t("Car archive",18,TEXT,true));gap(c,5);add(c,t("Chassis · technical records · car photos",11,0xffc6bbaf,false));gap(c,9);add(c,button("Browse cars",true,()->startActivity(new Intent(this,CarActivity.class))));add(body,c);}
    void insights(){
        int year=data.latestStandingsYear();title("Performance","Career archive & championship analysis");careerShortcut();gap(body,15);carShortcut();gap(body,15);
        JSONArray list=DataStore.standings(data.get(year+"/driverstandings"),true);if(list.length()==0){empty("Driver standings are required for comparisons.");return;}
        double max=DataStore.at(list,0).optDouble("points",1);LinearLayout top=card();add(top,t("Top five drivers",18,TEXT,true));gap(top,16);
        for(int i=0;i<Math.min(5,list.length());i++){JSONObject e=DataStore.at(list,i);bar(top,DataStore.str(DataStore.obj(e,"Driver"),"familyName"),e.optDouble("points",0),max,teamColor(DataStore.teamId(e)));}add(body,top);
        section("Head-to-head","Choose any two drivers");
        JSONObject a=findDriver(list,compareA,0),b=findDriver(list,compareB,Math.min(1,list.length()-1));compareA=DataStore.str(DataStore.obj(a,"Driver"),"driverId");compareB=DataStore.str(DataStore.obj(b,"Driver"),"driverId");
        LinearLayout comp=card();LinearLayout select=row();weight(select,button(DataStore.str(DataStore.obj(a,"Driver"),"familyName")+" ▾",false,()->chooseDriver(list,true)));hgap(select,8);weight(select,button(DataStore.str(DataStore.obj(b,"Driver"),"familyName")+" ▾",false,()->chooseDriver(list,false)));add(comp,select);gap(comp,20);
        double p1=a.optDouble("points",0),p2=b.optDouble("points",0);bar(comp,DataStore.str(DataStore.obj(a,"Driver"),"familyName"),p1,Math.max(p1,p2),teamColor(DataStore.teamId(a)));bar(comp,DataStore.str(DataStore.obj(b,"Driver"),"familyName"),p2,Math.max(p1,p2),teamColor(DataStore.teamId(b)));
        add(comp,t(formatNum(Math.abs(p1-p2))+" point gap",21,TEXT,true));meta(comp,DataStore.str(a,"wins")+" vs "+DataStore.str(b,"wins")+" race wins");
        gap(comp,10);add(comp,button("Compare by career / year range",false,()->openCareer(compareA,true,compareB)));gap(comp,9);add(comp,button("Last 6 rounds · points progression",true,()->progression(year,compareA,compareB)));add(body,comp);
        TeamPoints splits=data.teamContributions(year,DataStore.parseRound(DataStore.standingsRound(data.get(year+"/driverstandings"))));
        section("Teammates","Points earned for each team · race + sprint");
        if(splits.entries.isEmpty())empty("Team results pending. Refresh to load the classifications.");
        for(String team:splits.teamIds()){List<TeamPoints.Entry> rows=splits.forTeam(team);if(rows.isEmpty())continue;LinearLayout x=card();add(x,t(DataStore.str(rows.get(0).team,"name"),16,TEXT,true));gap(x,12);double mx=0;for(TeamPoints.Entry e:rows)mx=Math.max(mx,e.points);for(TeamPoints.Entry e:rows)bar(x,DataStore.str(e.driver,"familyName"),e.points,mx,teamColor(e.teamId));add(body,x);gap(body,10);}
        if(!splits.complete)meta(body,"Team points available through round "+splits.throughRound+" only.");
        meta(body,data.source(year+"/driverstandings"));
    }
    JSONObject findDriver(JSONArray list,String id,int fallback){for(int i=0;i<list.length();i++){JSONObject e=DataStore.at(list,i);if(id.equals(DataStore.str(DataStore.obj(e,"Driver"),"driverId")))return e;}return DataStore.at(list,fallback);}
    void chooseDriver(JSONArray list,boolean first){
        ArrayList<ApexDialogs.Option> options=new ArrayList<>();int selected=-1;for(int i=0;i<list.length();i++){JSONObject e=DataStore.at(list,i),d=DataStore.obj(e,"Driver");String id=DataStore.str(d,"driverId");if(id.equals(first?compareA:compareB))selected=i;options.add(new ApexDialogs.Option(DataStore.driverName(d),DataStore.team(e),MediaAssets.driverKey(data.latestStandingsYear(),id,DataStore.teamId(e)),""));}
        ApexDialogs.choose(this,"Select driver","Championship comparison",options,selected,"Search driver",w->{String id=DataStore.str(DataStore.obj(DataStore.at(list,w),"Driver"),"driverId");if(first)compareA=id;else compareB=id;render(false);});
    }
    void progression(int year,String a,String b){
        int round;try{round=Integer.parseInt(DataStore.standingsRound(data.get(year+"/driverstandings")));}catch(Exception e){return;}
        final int end=round;ProgressDialog progress=ProgressDialog.show(this,"Championship progression","Loading official round standings…",true,true);
        worker.execute(()->{ArrayList<String> lines=new ArrayList<>();ArrayList<double[]> points=new ArrayList<>();String[] names={a,b};
            for(int r=Math.max(1,end-5);r<=end;r++){String ep=year+"/"+r+"/driverstandings";data.fetch(ep,false);JSONArray l=DataStore.standings(data.get(ep),true);double[] values={Double.NaN,Double.NaN};for(int i=0;i<l.length();i++){JSONObject e=DataStore.at(l,i);String id=DataStore.str(DataStore.obj(e,"Driver"),"driverId");for(int k=0;k<2;k++)if(id.equals(k==0?a:b)){values[k]=e.optDouble("points",Double.NaN);names[k]=DataStore.str(DataStore.obj(e,"Driver"),"familyName");}}lines.add("Round "+r);points.add(values);}
            handler.post(()->{if(!active)return;progress.dismiss();LinearLayout x=col();pad(x,18,6,18,12);add(x,t(names[0]+"  vs  "+names[1],15,TEXT,true));gap(x,12);double max=1;for(double[] q:points)for(double v:q)if(!Double.isNaN(v))max=Math.max(max,v);
                for(int i=0;i<points.size();i++){add(x,t(lines.get(i),12,MUTED,true));gap(x,8);double[] q=points.get(i);for(int k=0;k<2;k++){if(Double.isNaN(q[k])){add(x,t(names[k]+": unavailable",12,MUTED,false));gap(x,8);}else bar(x,names[k],q[k],max,k==0?RED:0xffe7c4a0);}divider(x);gap(x,10);}ScrollView sv=new ScrollView(this);sv.addView(x);new AlertDialog.Builder(this).setTitle("Points progression").setView(sv).setPositiveButton("Close",null).show();});});
    }
    void settings(){
        LinearLayout x=col();pad(x,20,10,20,15);add(x,t("TIME ZONE",11,RED,true));gap(x,8);
        String[] zones={"IST","Local","UTC"};RadioGroup rg=new RadioGroup(this);rg.setOrientation(RadioGroup.HORIZONTAL);
        for(int i=0;i<zones.length;i++){RadioButton rb=new RadioButton(this);rb.setId(100+i);rb.setText(zones[i]);rb.setTextColor(TEXT);rg.addView(rb);if(zones[i].equals(zoneLabel()))rb.setChecked(true);}rg.setOnCheckedChangeListener((g,id)->{if(id>=100&&id<103){data.p.edit().putString("timezone",zones[id-100]).apply();render(false);}});add(x,rg);
        gap(x,15);divider(x);gap(x,15);Switch rem=new Switch(this);rem.setText("Session reminders");rem.setTextColor(TEXT);rem.setChecked(data.p.getBoolean("reminders",false));add(x,rem);
        rem.setOnCheckedChangeListener((v,checked)->{data.p.edit().putBoolean("reminders",checked).apply();if(checked&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},31);ReminderReceiver.schedule(this);});
        gap(x,8);add(x,t("Reminder lead time",12,MUTED,true));LinearLayout lead=row();for(int num:new int[]{15,30,60}){weight(lead,button(num+" min",data.p.getInt("lead",30)==num,()->{data.p.edit().putInt("lead",num).apply();ReminderReceiver.schedule(this);Toast.makeText(this,"Reminder set to "+num+" minutes before",Toast.LENGTH_SHORT).show();}));if(num<60)hgap(lead,6);}gap(x,6);add(x,lead);
        meta(x,"Notifications use the saved schedule and are approximate; Android battery policies can delay them.");gap(x,14);divider(x);gap(x,12);add(x,t("Home-screen widget",15,TEXT,true));meta(x,"Long-press your Android home screen → Widgets → APEX. Choose countdown, championship or a team clock. The clock runs on the launcher; race data widgets use saved data and update periodically and when you open the app.");gap(x,14);
        add(x,button("Open team clock studio",true,this::clockStudio));gap(x,12);add(x,t("Data & sources",15,TEXT,true));meta(x,"Unofficial fan app · Jolpica F1 API for standings and classifications; official F1 2027 schedule fallback. Complete F1DB historical archive from 1950, updated daily on Wi-Fi when a verified release is published. Live data checks run in the background. Historical and new driver/team images are discovered and cached when available; some historical photos or logos do not exist under suitable licenses. No live timing feed. No account required.");
        gap(x,10);add(x,button("Sync historical archive now",false,()->{Toast.makeText(this,"Checking historical archive… A new release may use 16 MB or more.",Toast.LENGTH_LONG).show();worker.execute(()->{String message=ArchiveDb.update(this,true);handler.post(()->{if(active){Toast.makeText(this,message,Toast.LENGTH_LONG).show();render(true);}});});}));gap(x,10);add(x,button("Data & image credits",false,()->MediaCreditsActivity.open(this)));ScrollView settingsScroll=new ScrollView(this);settingsScroll.addView(x);
        new AlertDialog.Builder(this).setTitle("APEX settings").setView(settingsScroll).setPositiveButton("Done",null).show();
    }
}
