package com.apex.racehub;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

public class CarActivity extends Activity {
    final ExecutorService worker=Executors.newSingleThreadExecutor(), photoWorker=Executors.newFixedThreadPool(2);
    final ArrayList<Future<?>> photoTasks=new ArrayList<>();
    int photoRevision=0;
    void cancelPhotos(){photoRevision++;for(Future<?> f:photoTasks)f.cancel(true);photoTasks.clear();}
    LinearLayout root,body;ScrollView scroll;boolean compare=false;int token=0; int restoreY=0; String restoreT="",restoreC="";
    final CarArchive.Choice[] choices=new CarArchive.Choice[2];
    int d(float n){return RaceStyle.dp(this,n);}
    TextView t(String s,int n,int color,boolean bold){return ApexDialogs.text(this,s,n,color,bold);}
    LinearLayout col(){return ApexDialogs.col(this);}
    LinearLayout row(){return ApexDialogs.row(this);}
    void gap(LinearLayout l,int n){ApexDialogs.gap(this,l,n);}
    void space(LinearLayout l){l.addView(new View(this),new LinearLayout.LayoutParams(d(8),1));}
    void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    TextView button(String s,boolean active,Runnable r){return ApexDialogs.action(this,s,active,r);}
    void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    LinearLayout card(){LinearLayout c=col();c.setPadding(d(13),d(13),d(13),d(13));c.setBackground(RaceStyle.surface(this,RaceStyle.CARD,16,RaceStyle.LINE));return c;}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);getWindow().setStatusBarColor(RaceStyle.BG);getWindow().setNavigationBarColor(RaceStyle.BG);
        root=col();root.setBackgroundColor(RaceStyle.BG);root.setPadding(d(15),d(12),d(15),0);
        LinearLayout header=row();header.addView(button("‹",false,this::finish),new LinearLayout.LayoutParams(d(44),d(44)));space(header);
        LinearLayout h=col();add(h,t("CARS",27,RaceStyle.TEXT,true));add(h,t("APEX / CHASSIS ARCHIVE",10,RaceStyle.RED,true));weight(header,h);add(root,header);gap(root,13);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);body=col();body.setPadding(0,0,0,d(22));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        load(0,b==null?2026:b.getInt("y0",2026),b==null?"red-bull":b.getString("t0","red-bull"),b==null?"":b.getString("c0",""),true);
        if(b!=null&&b.getBoolean("compare")){compare=true;restoreY=b.getInt("y1",2025);restoreT=b.getString("t1","mclaren");restoreC=b.getString("c1","");}
    }
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("compare",compare);for(int i=0;i<2;i++)if(choices[i]!=null){b.putInt("y"+i,choices[i].year);b.putString("t"+i,choices[i].team);b.putString("c"+i,choices[i].chassis);}}
    void load(int slot,int year,String team,String chassis,boolean latest){
        // The selector is disabled while a request is in flight, keeping both comparison slots independent.
        int request=++token;cancelPhotos();body.removeAllViews();add(body,t("Preparing car archive…",16,RaceStyle.MUTED,true));
        worker.execute(()->{
            boolean ready=ArchiveDb.prepare(this);CarArchive.Choice c=null;
            if(ready){int y=latest&&year==2026?ArchiveDb.last:Math.max(ArchiveDb.first,Math.min(year,ArchiveDb.last));c=new CarArchive.Choice(ArchiveDb.db,y,team,chassis,ArchiveDb.generation);}
            final CarArchive.Choice result=c;runOnUiThread(()->{if(isFinishing()||isDestroyed()||request!=token)return;if(result==null){body.removeAllViews();add(body,t("Archive unavailable. Try again.",16,RaceStyle.TEXT,true));add(body,button("Retry",true,()->load(slot,year,team,chassis,latest)));return;}choices[slot]=result;render();});
        });
    }
    void setCompare(boolean yes){compare=yes;if(yes&&choices[1]==null){CarArchive.Choice a=choices[0];load(1,Math.max(ArchiveDb.first,a.year-1),a.team,"",false);}else render();}
    void render(){
        cancelPhotos();body.removeAllViews();CarArchive.Choice a=choices[0];if(a==null){add(body,button("Load archive",true,()->load(0,ArchiveDb.last,"red-bull","",false)));return;}
        LinearLayout tabs=row();weight(tabs,button("Browse",!compare,()->setCompare(false)));space(tabs);weight(tabs,button("Compare",compare,()->setCompare(true)));add(body,tabs);gap(body,12);
        selectors(a,0);
        if(compare){
            if(choices[1]==null){load(1,restoreY>0?restoreY:Math.max(ArchiveDb.first,a.year-1),restoreY>0?restoreT:a.team,restoreC,false);restoreY=0;return;}
            selectors(choices[1],1);comparison(a,choices[1]);
        }else details(a);
        gap(body,14);add(body,t("Archive: F1DB "+ArchiveDb.tag()+" · CC BY 4.0",11,RaceStyle.MUTED,false));
    }
    void selectors(CarArchive.Choice c,int slot){
        LinearLayout box=card();if(compare){add(box,t(slot==0?"CAR A":"CAR B",11,RaceStyle.RED,true));gap(box,7);}
        LinearLayout yearTeam=row();yearTeam.addView(button(c.year+" ▾",false,()->ApexDialogs.choose(this,"Season","All archived seasons",ApexDialogs.years(ArchiveDb.last,ArchiveDb.first),ArchiveDb.last-c.year,"Search year",i->load(slot,ArchiveDb.last-i,c.team,"",false))),new LinearLayout.LayoutParams(d(92),-2));space(yearTeam);
        weight(yearTeam,button((c.teamName.isEmpty()?"Constructor":c.teamName)+" ▾",false,()->choose(c,slot,false)));add(box,yearTeam);gap(box,8);
        add(box,button(c.title()+" ▾",false,()->choose(c,slot,true)));add(body,box);gap(body,12);
    }
    void choose(CarArchive.Choice c,int slot,boolean car){
        List<JSONObject> v=car?c.cars:c.teams;ArrayList<ApexDialogs.Option> opts=new ArrayList<>();int selected=-1;
        for(int i=0;i<v.size();i++){JSONObject j=v.get(i);String id=CarArchive.s(j,"id");if(id.equals(car?c.chassis:c.team))selected=i;String key=car?"":"logo:"+c.year+":"+ArchiveDb.teamId(id);
            opts.add(new ApexDialogs.Option(CarArchive.s(j,car?"full_name":"name"),"",key,""));}
        ApexDialogs.choose(this,car?"Chassis":"Constructor",""+c.year,opts,selected,car?"Search chassis":"Search constructor",i->load(slot,c.year,car?c.team:CarArchive.s(v.get(i),"id"),car?CarArchive.s(v.get(i),"id"):"",false));
    }
    void details(CarArchive.Choice c){
        JSONObject media=CarMedia.get(this,c.year,c.chassis);
        LinearLayout hero=card();hero.setBackground(RaceStyle.hero(this));add(hero,t(c.title(),25,RaceStyle.TEXT,true));gap(hero,4);add(hero,t(c.year+" · "+c.teamName,13,RaceStyle.MUTED,false));gap(hero,9);
        staticPhoto(hero,c,media,168);
        add(body,hero);gap(body,12);technical(c,media);statistics(c);
    }
    void staticPhoto(LinearLayout parent,CarArchive.Choice c,JSONObject media,int height){
        JSONObject p=CarMedia.photo(media);
        if(p==null){add(parent,t("Car photo not available",11,RaceStyle.MUTED,false));return;}
        CarStillView image=new CarStillView(this,CarStillView.color(c.team));
        image.setContentDescription(c.year+" "+c.title()+" reference photograph");
        parent.addView(image,new LinearLayout.LayoutParams(-1,d(height)));
        gap(parent,6);
        TextView note=t("Loading car photo…",10,RaceStyle.MUTED,false);add(parent,note);
        final int revision=photoRevision;
        photoTasks.add(photoWorker.submit(()->{
            Bitmap cutout=CarMedia.cutout(this,p);boolean isolated=cutout!=null;
            Bitmap bmp=isolated?cutout:CarMedia.bitmap(this,p,true);
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing()||revision!=photoRevision)return;
                if(bmp!=null){
                    image.setCar(bmp,isolated);
                    note.setText(("chassis-reference".equals(p.optString("sourceKind"))?"Chassis reference · livery year unverified\n":(isolated?"Photo cutout · ":"Photo · "))+p.optString("author")+" · "+p.optString("license"));
                    note.setContentDescription("Photo credit and source");
                    note.setOnClickListener(v->openSource(p.optString("source")));
                }else{image.setVisibility(View.GONE);note.setText("Photo unavailable · tap to retry");note.setOnClickListener(v->{if(revision==photoRevision)render();});}
            });
        }));
    }
    void line(LinearLayout p,String label,String val){gap(p,9);add(p,t(label,11,RaceStyle.MUTED,true));gap(p,3);add(p,t(val,15,RaceStyle.TEXT,false));}
    void technical(CarArchive.Choice c,JSONObject media){
        LinearLayout box=card();add(box,t("Technical record",19,RaceStyle.TEXT,true));line(box,"Entrants",CarArchive.Choice.names(c.entrants));
        for(JSONObject e:c.engines){String cap=CarArchive.s(e,"capacity");line(box,"Engine",CarArchive.val(e,"name")+(cap.isEmpty()?"":" · "+cap+" L")+"\n"+CarArchive.val(e,"configuration")+" · "+CarArchive.val(e,"aspiration").replace('_',' ').toLowerCase(java.util.Locale.ROOT));}
        if(c.engines.isEmpty())line(box,"Engine","Not recorded");
        line(box,"Tyres",CarArchive.Choice.names(c.tyres));
        if(c.cars.size()>1){gap(box,9);add(box,t("Engine and tyre options are listed for matching season entrants; the archive does not always identify the exact pairing for each chassis.",11,RaceStyle.MUTED,false));}
        JSONObject specs=media.optJSONObject("specs");if(specs!=null){Iterator<String> keys=specs.keys();while(keys.hasNext()){String k=keys.next();line(box,k,specs.optString(k));}String source=media.optString("specSource");if(!source.isEmpty()){gap(box,8);add(box,button("Technical source",false,()->openSource(source)));}}
        add(body,box);gap(body,12);
    }
    void openSource(String source){try{if(source.startsWith("https://"))startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(source)));}catch(Exception ignored){}}
    String[][] metrics(CarArchive.Choice c){return new String[][]{{"Championship",c.position()},{"Championship points",c.points()},{"Grand Prix starts",CarArchive.val(c.stats,"total_race_starts")},{"Wins",CarArchive.val(c.stats,"total_race_wins")},{"Win rate",c.rate()},{"Podiums",CarArchive.val(c.stats,"total_podiums")},{"Poles",CarArchive.val(c.stats,"total_pole_positions")},{"Fastest laps",CarArchive.val(c.stats,"total_fastest_laps")},{"DNF car entries",c.retirements},{"Sprint wins",CarArchive.val(c.stats,"total_sprint_race_wins")}};}
    void statistics(CarArchive.Choice c){
        LinearLayout box=card();add(box,t("Constructor season stats",19,RaceStyle.TEXT,true));gap(box,5);add(box,t("All "+c.teamName+" chassis in "+c.year+". Not individual chassis results.",12,RaceStyle.MUTED,false));
        String[][] m=metrics(c);for(int i=0;i<m.length;i+=2){gap(box,12);LinearLayout r=row();for(int j=i;j<Math.min(m.length,i+2);j++){LinearLayout metric=col();add(metric,t(m[j][1],21,RaceStyle.TEXT,true));add(metric,t(m[j][0],11,RaceStyle.MUTED,false));weight(r,metric);}add(box,r);}
        if(c.standings.isEmpty()){gap(box,8);add(box,t(c.year<1958?"Constructors' championship began in 1958.":"No official constructor standing recorded.",11,RaceStyle.MUTED,false));}
        for(JSONObject s:c.standings)line(box,"Official standing · "+s.optString("engine"),"P"+CarArchive.val(s,"position")+" · "+CarArchive.val(s,"points")+" pts");
        line(box,"Race drivers · constructor season",CarArchive.Choice.names(c.drivers));add(body,box);
    }
    void comparison(CarArchive.Choice a,CarArchive.Choice b){
        LinearLayout box=card();add(box,t("Compare cars",19,RaceStyle.TEXT,true));gap(box,10);LinearLayout heads=row();
        for(CarArchive.Choice c:new CarArchive.Choice[]{a,b}){LinearLayout x=col();add(x,t(c.title(),16,RaceStyle.TEXT,true));add(x,t(""+c.year,12,RaceStyle.RED,true));gap(x,7);staticPhoto(x,c,CarMedia.get(this,c.year,c.chassis),90);if(c==b)space(heads);weight(heads,x);}add(box,heads);
        gap(box,10);add(box,t("Recorded engine options",12,RaceStyle.MUTED,true));compareRow(box,CarArchive.Choice.names(a.engines),CarArchive.Choice.names(b.engines));gap(box,9);add(box,t("Recorded tyres",12,RaceStyle.MUTED,true));compareRow(box,CarArchive.Choice.names(a.tyres),CarArchive.Choice.names(b.tyres));
        gap(box,16);add(box,t("Constructor season comparison",17,RaceStyle.TEXT,true));add(box,t("Each column includes all chassis raced by that constructor in its selected year.",11,RaceStyle.MUTED,false));String[][] am=metrics(a),bm=metrics(b);
        for(int i=0;i<am.length;i++){gap(box,10);add(box,t(am[i][0],11,RaceStyle.MUTED,true));compareRow(box,am[i][1],bm[i][1]);}
        add(body,box);
    }
    void compareRow(LinearLayout box,String a,String b){LinearLayout r=row();weight(r,t(a,15,RaceStyle.TEXT,true));space(r);weight(r,t(b,15,RaceStyle.TEXT,true));add(box,r);}
    @Override public void onDestroy(){token++;cancelPhotos();worker.shutdownNow();photoWorker.shutdownNow();super.onDestroy();}
}
