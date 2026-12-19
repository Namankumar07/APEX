package com.apex.racehub;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class CareerActivity extends Activity {
    private static final int BG=RaceStyle.BG,CARD=RaceStyle.CARD,CARD2=RaceStyle.CARD2,TEXT=RaceStyle.TEXT,MUTED=RaceStyle.MUTED,LINE=RaceStyle.LINE,RED=RaceStyle.RED,BLUE=0xffe4b58a,GOLD=0xffffc568;
    CareerStore archive;MediaAssets media;String a="max_verstappen",b="hamilton";int mode=0,period=0,start=2020,end=2026,single=2026;LinearLayout body;ScrollView scroll;Map<String,JSONObject> mediaRoster=new HashMap<>();
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        archive=CareerStore.of(this);media=MediaAssets.of(this);end=single=archive.last;start=Math.max(archive.first,archive.last-6);
        String id=getIntent().getStringExtra("driver_id"),id2=getIntent().getStringExtra("driver_b");if(id!=null&&archive.entry(id).length()>0)a=id;if(id2!=null&&archive.entry(id2).length()>0)b=id2;
        if(getIntent().getBooleanExtra("compare",false))mode=1;int initialYear=getIntent().getIntExtra("season",0);if(initialYear>=archive.first&&initialYear<=archive.last){period=1;single=initialYear;}
        if(saved!=null){a=saved.getString("a",a);b=saved.getString("b",b);mode=saved.getInt("mode",mode);period=saved.getInt("period",period);start=saved.getInt("start",start);end=saved.getInt("end",end);single=saved.getInt("single",single);}
        render(false);
    }
    @Override protected void onSaveInstanceState(Bundle x){super.onSaveInstanceState(x);x.putString("a",a);x.putString("b",b);x.putInt("mode",mode);x.putInt("period",period);x.putInt("start",start);x.putInt("end",end);x.putInt("single",single);}
    LinearLayout col(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);return x;}
    LinearLayout row(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.HORIZONTAL);x.setGravity(Gravity.CENTER_VERTICAL);return x;}
    TextView text(String s,int size,int color,boolean bold){TextView x=new TextView(this);x.setText(s);x.setTextSize(size);x.setTextColor(color);x.setIncludeFontPadding(false);if(bold)x.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return x;}
    GradientDrawable box(int c,int radius,int line){GradientDrawable x=new GradientDrawable();x.setColor(c);x.setCornerRadius(dp(radius));if(line!=0)x.setStroke(dp(1),line);return x;}
    LinearLayout card(){LinearLayout c=new RaceStyle.TiltCard(this);c.setPadding(dp(14),dp(14),dp(14),dp(14));c.setBackground(RaceStyle.surface(this,CARD,17,LINE));RaceStyle.elevate(c,4);return c;}
    void add(LinearLayout parent,View v){parent.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    void weight(LinearLayout parent,View v){parent.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void gap(LinearLayout p,int n){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    void hgap(LinearLayout p,int n){p.addView(new View(this),new LinearLayout.LayoutParams(dp(n),1));}
    void line(LinearLayout p){View d=new View(this);d.setBackgroundColor(LINE);p.addView(d,new LinearLayout.LayoutParams(-1,dp(1)));}
    TextView button(String label,boolean selected,Runnable cb){TextView t=text(label,13,selected?TEXT:MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(10),dp(8),dp(10));t.setBackground(RaceStyle.surface(this,selected?0xffe42e17:CARD2,11,selected?0xffff6455:LINE));RaceStyle.elevate(t,selected?4:1);RaceStyle.press(t);t.setOnClickListener(v->cb.run());return t;}
    String fmt(double x){return x==(long)x?String.format(Locale.UK,"%,d",(long)x):String.format(Locale.UK,"%,.1f",x);}
    String shortName(String id){String s=DataStore.str(archive.driver(id),"familyName");return s.isEmpty()?archive.name(id):s;}
    int from(){return period==0?(mode==0?archive.firstSeason(a):Math.min(archive.firstSeason(a),archive.firstSeason(b))):period==1?single:start;}
    int to(){return period==0?archive.last:period==1?single:end;}
    String range(){return period==0?"Full career · through "+archive.last:period==1?String.valueOf(single):start+"–"+end;}
    JSONObject mediaSeason(String id){JSONObject j=mediaRoster.get(ArchiveDb.resolve(id));if(j!=null)return j;
        if(!ArchiveDb.ready()&&to()>=2026&&from()<=2026&&!archive.teamId(id).isEmpty())return ArchiveDb.o("year",2026,"teamId",archive.teamId(id),"team",archive.team(id));return new JSONObject();}
    String mediaKey(String id){JSONObject j=mediaSeason(id);return MediaAssets.driverKey(j.optInt("year",period==1?single:to()),id,DataStore.str(j,"teamId"));}
    String mediaLabel(String id){JSONObject j=mediaSeason(id);return j.length()==0?"No season record":j.optInt("year")+" · "+DataStore.str(j,"team")+(media.displayLabel(mediaKey(id)).isEmpty()?"":" · "+media.displayLabel(mediaKey(id)));}
    ImageView portrait(String id,int color){ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setBackground(box(ClockArt.alpha(color,32),12,ClockArt.alpha(color,75)));v.setClipToOutline(true);media.load(v,mediaKey(id));v.setContentDescription(archive.name(id)+" · "+mediaLabel(id));return v;}
    LinearLayout teamBadge(String id){JSONObject j=mediaSeason(id);LinearLayout row=row();String tid=DataStore.str(j,"teamId");
        if(!tid.isEmpty()){ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.FIT_CENTER);row.addView(v,new LinearLayout.LayoutParams(dp(24),dp(24)));media.load(v,MediaAssets.logoKey(j.optInt("year"),tid));hgap(row,6);}
        weight(row,text(mediaLabel(id),12,MUTED,false));return row;}
    void heading(String title,String sub){gap(body,21);add(body,text(title,20,TEXT,true));if(sub!=null&&!sub.isEmpty()){gap(body,5);add(body,text(sub,12,MUTED,false));}gap(body,10);}
    void render(boolean keep){
        int old=keep&&scroll!=null?scroll.getScrollY():0;mediaRoster=ArchiveDb.mediaTeams(period==0?archive.first:from(),to());
        LinearLayout root=col();root.setBackgroundColor(BG);setContentView(root);LinearLayout header=row();header.setPadding(dp(17),dp(10),dp(17),dp(10));
        TextView back=button("‹",false,this::finish);back.setTextSize(24);header.addView(back,new LinearLayout.LayoutParams(dp(42),dp(42)));hgap(header,12);
        LinearLayout brand=col();TextView logo=text("APEX",22,TEXT,true);logo.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD_ITALIC));logo.setLetterSpacing(.12f);add(brand,logo);add(brand,text("DRIVER ARCHIVE",10,RED,true));weight(header,brand);add(root,header);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);body=col();body.setPadding(dp(16),dp(6),dp(16),dp(26));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        add(body,text(mode==0?"Driver history":"Head-to-head",30,TEXT,true));gap(body,5);add(body,text("F1 career statistics · "+archive.first+"–"+archive.last+"",12,MUTED,false));gap(body,15);
        LinearLayout sw=row();weight(sw,button("Driver profile",mode==0,()->{mode=0;render(false);}));hgap(sw,8);weight(sw,button("Compare drivers",mode==1,()->{mode=1;render(false);}));add(body,sw);gap(body,12);
        if(archive.drivers.length()==0){add(body,text("Career archive unavailable.",14,MUTED,false));return;}
        if(mode==0)add(body,selector(a,RED,()->chooseDriver(true),true));
        else{LinearLayout selection=row();weight(selection,selector(a,RED,()->chooseDriver(true),false));hgap(selection,8);weight(selection,selector(b,BLUE,()->chooseDriver(false),false));add(body,selection);}
        gap(body,14);add(body,text("STATISTICS PERIOD",10,MUTED,true));gap(body,6);LinearLayout periods=row();String[] options={"Career","Single year","Year range"};for(int i=0;i<3;i++){final int k=i;weight(periods,button(options[i],period==i,()->{period=k;render(false);}));if(i<2)hgap(periods,6);}add(body,periods);
        if(period==1){gap(body,8);add(body,button("Season: "+single+"  ▾",false,()->chooseYear(2)));}
        if(period==2){gap(body,8);LinearLayout yr=row();weight(yr,button("From "+start+"  ▾",false,()->chooseYear(0)));hgap(yr,8);weight(yr,button("To "+end+"  ▾",false,()->chooseYear(1)));add(body,yr);}
        gap(body,13);
        CareerStore.Stats aa=CareerStore.between(archive.entry(a),from(),to());
        if(mode==0)profile(aa);else comparison(aa,CareerStore.between(archive.entry(b),from(),to()));
        gap(body,22);TextView src=text("Career data: F1DB "+ArchiveDb.tag()+" · CC BY 4.0\nChampionship points and scoring rules vary by era. Portraits prioritize the selected season or the last season in a range. Nearby-season and identity reference images are labelled.",11,MUTED,false);add(body,src);
        gap(body,8);TextView credits=button("View data & image credits",false,()->MediaCreditsActivity.open(this));add(body,credits);
        if(old>0)scroll.post(()->scroll.scrollTo(0,old));
    }
    LinearLayout selector(String id,int color,Runnable change,boolean wide){
        LinearLayout tile=card();tile.setPadding(dp(10),dp(10),dp(10),dp(10));tile.setBackground(RaceStyle.surface(this,0xff2b2523,16,ClockArt.alpha(color,140)));
        if(wide){
            LinearLayout r=row();ImageView p=portrait(id,color);r.addView(p,new LinearLayout.LayoutParams(dp(92),dp(100)));hgap(r,13);
            LinearLayout labels=col();add(labels,text(archive.name(id),20,TEXT,true));gap(labels,5);add(labels,teamBadge(id));gap(labels,6);add(labels,text("Debut "+archive.firstSeason(id)+" · #"+DataStore.str(archive.driver(id),"permanentNumber"),11,color,true));gap(labels,6);add(labels,text("Change driver  ▾",11,MUTED,true));weight(r,labels);add(tile,r);
        }else{
            ImageView p=portrait(id,color);tile.addView(p,new LinearLayout.LayoutParams(-1,dp(91)));gap(tile,8);TextView n=text(shortName(id)+"  ▾",17,TEXT,true);n.setGravity(Gravity.CENTER);add(tile,n);gap(tile,4);add(tile,teamBadge(id));
        }
        tile.setOnClickListener(v->change.run());return tile;
    }
    void chooseDriver(boolean first){
        ArrayList<String> ids=archive.ids();ArrayList<ApexDialogs.Option> options=new ArrayList<>();for(String id:ids){JSONObject j=mediaSeason(id);options.add(new ApexDialogs.Option(archive.name(id),j.length()==0?"No season record":j.optInt("year")+" · "+DataStore.str(j,"team"),mediaKey(id),""));}
        ApexDialogs.choose(this,first?"Select driver":"Comparison driver","Driver career archive",options,ids.indexOf(first?a:b),"Search driver or team",w->{if(first)a=ids.get(w);else b=ids.get(w);render(false);});
    }
    void chooseYear(int which){
        int current=which==0?start:which==1?end:single;
        ApexDialogs.choose(this,which==0?"Starting year":which==1?"Ending year":"Select season","Career statistics period",ApexDialogs.years(archive.last,archive.first),archive.last-current,"Search year",w->{int y=archive.last-w;if(which==0){start=y;if(start>end)end=start;}else if(which==1){end=y;if(end<start)start=end;}else single=y;render(false);});
    }
    void profile(CareerStore.Stats s){
        LinearLayout points=card();points.setBackground(RaceStyle.hero(this));RaceStyle.elevate(points,6);
        add(points,text("CHAMPIONSHIP POINTS",10,0xffffb7a4,true));gap(points,7);TextView n=text(fmt(s.points),40,TEXT,true);n.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));add(points,n);gap(points,4);add(points,text(range()+" · "+s.seasons+" racing seasons",12,MUTED,false));gap(points,12);
        LinearLayout r=row();weight(r,heroStat("WINS",s.get("wins")));weight(r,heroStat("POLES",s.get("poles")));weight(r,heroStat("TITLES",s.get("titles")));add(points,r);add(body,points);
        if(s.seasons==0){heading("No racing seasons",null);add(body,text("This driver has no Formula 1 racing record in the selected period.",14,MUTED,false));return;}
        heading("Career statistics","Grand Prix totals for the selected period");
        statGrid(new String[]{"Race starts","Race entries","Podiums","Fastest laps","Sprint wins","Sprint starts","Win rate","Podium rate","Grand Slams","Points / start"},new String[]{fmt(s.get("starts")),fmt(s.get("entries")),fmt(s.get("podiums")),fmt(s.get("fastestLaps")),fmt(s.get("sprintWins")),fmt(s.get("sprintStarts")),fmt(s.winRate())+"%",fmt(s.podiumRate())+"%",fmt(s.get("grandSlams")),fmt(s.pointsPerStart())});
        heading("Season history","Tap a season to see every Grand Prix and sprint result");
        JSONArray seasons=DataStore.arr(archive.entry(a),"seasons");for(int i=seasons.length()-1;i>=0;i--){JSONObject season=DataStore.at(seasons,i);int y=season.optInt("year");if(y<from()||y>to())continue;
            LinearLayout c=card();LinearLayout top=row();LinearLayout labels=col();add(labels,text(String.valueOf(y),21,TEXT,true));gap(labels,4);add(labels,text(CareerStore.teams(season),12,MUTED,false));weight(top,labels);
            TextView pos=text("P"+season.optString("position","—"),19,season.optInt("titles")==1?GOLD:BLUE,true);top.addView(pos);hgap(top,8);top.addView(text("›",22,MUTED,true));add(c,top);gap(c,10);
            add(c,text(fmt(season.optDouble("points"))+" pts  ·  "+season.optInt("starts")+" starts  ·  "+season.optInt("wins")+" wins  ·  "+season.optInt("poles")+" poles",12,TEXT,false));c.setOnClickListener(v->seasonDetail(a,season));add(body,c);gap(body,8);
        }
    }
    LinearLayout heroStat(String label,int val){LinearLayout x=col();x.setGravity(Gravity.CENTER);TextView a=text(fmt(val),23,TEXT,true);a.setGravity(Gravity.CENTER);add(x,a);gap(x,4);TextView b=text(label,10,MUTED,true);b.setGravity(Gravity.CENTER);add(x,b);return x;}
    void statGrid(String[] names,String[] vals){for(int i=0;i<names.length;i+=2){LinearLayout r=row();for(int j=i;j<i+2&&j<names.length;j++){LinearLayout c=card();c.setPadding(dp(12),dp(11),dp(12),dp(11));add(c,text(names[j],12,MUTED,false));gap(c,6);add(c,text(vals[j],24,TEXT,true));weight(r,c);if(j==i)hgap(r,8);}add(body,r);gap(body,8);}}
    void comparison(CareerStore.Stats x,CareerStore.Stats y){
        LinearLayout card=card();add(card,text(range(),17,TEXT,true));gap(card,7);add(card,text(shortName(a)+"  vs  "+shortName(b),12,MUTED,false));gap(card,15);
        metric(card,"Championship points",x.points,y.points,"");metric(card,"World championships",x.get("titles"),y.get("titles"),"");metric(card,"Grand Prix wins",x.get("wins"),y.get("wins"),"");metric(card,"Pole positions",x.get("poles"),y.get("poles"),"");metric(card,"Podiums",x.get("podiums"),y.get("podiums"),"");metric(card,"Grand Prix starts",x.get("starts"),y.get("starts"),"");metric(card,"Fastest laps",x.get("fastestLaps"),y.get("fastestLaps"),"");metric(card,"Sprint wins",x.get("sprintWins"),y.get("sprintWins"),"");metric(card,"Win rate",x.winRate(),y.winRate(),"%");metric(card,"Points per race start",x.pointsPerStart(),y.pointsPerStart(),"");metric(card,"Race entries",x.get("entries"),y.get("entries"),"");metric(card,"Sprint starts",x.get("sprintStarts"),y.get("sprintStarts"),"");metric(card,"Podium rate",x.podiumRate(),y.podiumRate(),"%");metric(card,"Grand Slams",x.get("grandSlams"),y.get("grandSlams"),"");metric(card,"Grand Prix laps",x.get("laps"),y.get("laps"),"");
        add(body,card);if(x.seasons==0||y.seasons==0){gap(body,10);add(body,text((x.seasons==0?shortName(a):"")+(x.seasons==0&&y.seasons==0?" and ":"")+(y.seasons==0?shortName(b):"")+" has no racing seasons in this period.",12,MUTED,false));}
        heading("Season points progression","Official championship points by season");
        LinearLayout graph=card();LinearLayout legend=row();TextView al=text("●  "+shortName(a),12,RED,true);weight(legend,al);TextView bl=text("●  "+shortName(b),12,BLUE,true);bl.setGravity(Gravity.END);weight(legend,bl);add(graph,legend);gap(graph,8);
        PointsChart chart=new PointsChart(this,archive.entry(a),archive.entry(b),from(),to());graph.addView(chart,new LinearLayout.LayoutParams(-1,dp(184)));add(body,graph);
        heading("Season-by-season","Points and championship positions");
        LinearLayout table=card();LinearLayout hr=row();hr.addView(text("YEAR",11,MUTED,true),new LinearLayout.LayoutParams(dp(48),-2));TextView ha=text(shortName(a),11,RED,true);ha.setGravity(Gravity.CENTER);weight(hr,ha);TextView hb=text(shortName(b),11,BLUE,true);hb.setGravity(Gravity.CENTER);weight(hr,hb);add(table,hr);gap(table,8);line(table);
        for(int year=to();year>=from();year--){JSONObject aa=CareerStore.season(archive.entry(a),year),bb=CareerStore.season(archive.entry(b),year);if(aa==null&&bb==null)continue;
            LinearLayout r=row();r.setPadding(0,dp(9),0,dp(9));r.addView(text(String.valueOf(year),13,TEXT,true),new LinearLayout.LayoutParams(dp(48),-2));TextView s1=text(aa==null?"—":fmt(aa.optDouble("points"))+" pts · P"+aa.optString("position"),12,TEXT,false);s1.setGravity(Gravity.CENTER);weight(r,s1);TextView s2=text(bb==null?"—":fmt(bb.optDouble("points"))+" pts · P"+bb.optString("position"),12,TEXT,false);s2.setGravity(Gravity.CENTER);weight(r,s2);add(table,r);line(table);}
        add(body,table);
    }
    void metric(LinearLayout card,String label,double av,double bv,String suffix){
        LinearLayout r=row();TextView left=text(fmt(av)+suffix,15,RED,true);r.addView(left);TextView caption=text(label,12,TEXT,false);caption.setGravity(Gravity.CENTER);weight(r,caption);TextView right=text(fmt(bv)+suffix,15,BLUE,true);r.addView(right);add(card,r);gap(card,7);
        double max=Math.max(1,Math.max(av,bv));LinearLayout bars=row();LinearLayout l=row();View remain=new View(this);l.addView(remain,new LinearLayout.LayoutParams(0,dp(6),(float)(1-av/max)));View f=new View(this);f.setBackground(box(RED,4,0));l.addView(f,new LinearLayout.LayoutParams(0,dp(6),(float)(av/max)));l.setBackground(box(0xff3a3531,4,0));bars.addView(l,new LinearLayout.LayoutParams(0,-2,1));hgap(bars,5);
        LinearLayout rr=row();View f2=new View(this);f2.setBackground(box(BLUE,4,0));rr.addView(f2,new LinearLayout.LayoutParams(0,dp(6),(float)(bv/max)));rr.addView(new View(this),new LinearLayout.LayoutParams(0,dp(6),(float)(1-bv/max)));rr.setBackground(box(0xff3a3531,4,0));bars.addView(rr,new LinearLayout.LayoutParams(0,-2,1));add(card,bars);gap(card,14);
    }
    void seasonDetail(String id,JSONObject s){
        LinearLayout x=col();x.setPadding(dp(16),dp(8),dp(16),dp(14));int year=s.optInt("year");String tid=ArchiveDb.mediaTeam(id,year);if(tid.isEmpty()&&year==2026&&!ArchiveDb.ready())tid=archive.teamId(id);
        if(!tid.isEmpty()){LinearLayout r=row();ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.FIT_CENTER);media.load(img,MediaAssets.driverKey(year,id,tid));r.addView(img,new LinearLayout.LayoutParams(dp(100),dp(104)));hgap(r,10);ImageView logo=new ImageView(this);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);media.load(logo,MediaAssets.logoKey(year,tid));r.addView(logo,new LinearLayout.LayoutParams(dp(64),dp(64)));add(x,r);gap(x,8);add(x,text(year+" season"+(media.displayLabel(MediaAssets.driverKey(year,id,tid)).isEmpty()?"":" · "+media.displayLabel(MediaAssets.driverKey(year,id,tid))),11,MUTED,false));gap(x,8);}
        add(x,text(CareerStore.teams(s),15,TEXT,true));gap(x,6);add(x,text(fmt(s.optDouble("points"))+" championship pts · "+s.optInt("wins")+" wins · "+s.optInt("poles")+" poles",12,MUTED,false));gap(x,13);
        raceRows(x,DataStore.arr(s,"races"),"Grand Prix results",s.optInt("year"));JSONArray sp=DataStore.arr(s,"sprints");if(sp.length()>0){gap(x,14);raceRows(x,sp,"Sprint results",s.optInt("year"));}
        ScrollView view=new ScrollView(this);view.addView(x);new AlertDialog.Builder(this).setTitle(archive.name(id)+" · "+s.optInt("year")).setView(view).setPositiveButton("Close",null).show();
    }
    void raceRows(LinearLayout x,JSONArray races,String label,int year){
        add(x,text(label,16,TEXT,true));gap(x,8);
        for(int i=0;i<races.length();i++){JSONObject r=DataStore.at(races,i);LinearLayout top=row();top.setPadding(0,dp(9),0,dp(9));String country=CountryFlags.historicCountry(this,year,r.optInt("round"));if(!country.isEmpty()){top.addView(CountryFlags.view(this,country),new LinearLayout.LayoutParams(dp(30),dp(23)));hgap(top,8);}LinearLayout names=col();add(names,text("R"+r.optInt("round")+" · "+r.optString("name"),14,TEXT,true));gap(names,5);String status=r.optString("status");add(names,text("Grid "+r.optString("grid","—")+" · "+r.optString("team")+(status.isEmpty()?"":" · "+status),11,MUTED,false));weight(top,names);TextView pos=text(r.optString("position")+"  |  "+fmt(r.optDouble("points"))+" pts",13,BLUE,true);top.addView(pos);add(x,top);line(x);}
    }
    static final class PointsChart extends View {
        final JSONObject a,b;final int start,end;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        PointsChart(Context c,JSONObject a,JSONObject b,int start,int end){super(c);this.a=a;this.b=b;this.start=start;this.end=end;setContentDescription("Season points progression chart");}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float scale=getResources().getDisplayMetrics().density;float left=40*scale,right=getWidth()-12*scale,top=10*scale,bottom=getHeight()-25*scale;double max=1;
            for(int y=start;y<=end;y++){JSONObject aa=CareerStore.season(a,y),bb=CareerStore.season(b,y);if(aa!=null)max=Math.max(max,aa.optDouble("points",0));if(bb!=null)max=Math.max(max,bb.optDouble("points",0));}
            max=Math.ceil(max/50)*50;p.setTextSize(10*scale);p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setStrokeWidth(scale);
            for(int i=0;i<=4;i++){float yy=bottom-(bottom-top)*i/4;p.setColor(LINE);c.drawLine(left,yy,right,yy,p);p.setColor(MUTED);p.setTextAlign(Paint.Align.RIGHT);c.drawText(String.valueOf(Math.round(max*i/4)),left-5*scale,yy+3*scale,p);}
            for(int k=0;k<2;k++){JSONObject entry=k==0?a:b;p.setColor(k==0?RED:BLUE);p.setStrokeWidth(2.4f*scale);float px=0,py=0;boolean previous=false;
                for(int y=start;y<=end;y++){JSONObject s=CareerStore.season(entry,y);if(s==null){previous=false;continue;}float xx=start==end?(left+right)/2:left+(right-left)*(y-start)/(end-start);float yy=(float)(bottom-(bottom-top)*s.optDouble("points",0)/max);if(previous)c.drawLine(px,py,xx,yy,p);c.drawCircle(xx,yy,3*scale,p);px=xx;py=yy;previous=true;}}
            p.setColor(MUTED);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(10*scale);int steps=Math.min(4,end-start);for(int i=0;i<=steps;i++){int y=steps==0?start:start+Math.round((end-start)*(float)i/steps);float xx=start==end?(left+right)/2:left+(right-left)*(y-start)/(end-start);c.drawText(String.valueOf(y),xx,bottom+16*scale,p);}
        }
    }
}
