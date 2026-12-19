package com.apex.racehub;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.widget.RemoteViews;
import org.json.*;

public class StandingsWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){update(c);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,android.os.Bundle options){update(c);}
    static final int[] PHOTOS={R.id.stand_photo_1,R.id.stand_photo_2,R.id.stand_photo_3};
    static final int[] NAMES={R.id.stand_name_1,R.id.stand_name_2,R.id.stand_name_3};
    static final int[] POINTS={R.id.stand_points_1,R.id.stand_points_2,R.id.stand_points_3};
    static void update(Context context){
        Context c=context.getApplicationContext();AppWidgetManager am=AppWidgetManager.getInstance(c);ComponentName comp=new ComponentName(c,StandingsWidget.class);
        if(am.getAppWidgetIds(comp).length==0)return;
        DataStore d=new DataStore(c);int y=d.latestStandingsYear();MediaAssets media=MediaAssets.of(c);
        JSONArray ds=DataStore.standings(d.get(y+"/driverstandings"),true),cs=DataStore.standings(d.get(y+"/constructorstandings"),false);
        TeamPoints splits=d.teamContributions(y,DataStore.parseRound(DataStore.standingsRound(d.get(y+"/driverstandings"))));
        java.util.HashSet<String> pending=new java.util.HashSet<>();
        for(int widgetId:am.getAppWidgetIds(comp)){int h=am.getAppWidgetOptions(widgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,0);RemoteViews v=new RemoteViews(c.getPackageName(),h>0&&h<158?R.layout.widget_standings_compact:R.layout.widget_standings);v.setImageViewBitmap(R.id.stand_art,ClockArt.racePanel());
        v.setTextViewText(R.id.stand_widget_title,"APEX / "+y+" CHAMPIONSHIP");

        for(int i=0;i<3;i++){
            JSONObject row=splits.primary(DataStore.at(ds,i)),driver=DataStore.obj(row,"Driver");
            String position=DataStore.str(row,"position"),code=DataStore.str(driver,"code"),points=DataStore.str(row,"points");
            v.setTextViewText(NAMES[i],position.isEmpty()?"—":"P"+position+"  "+code);
            v.setTextViewText(POINTS[i],points.isEmpty()?"—":points+" pts");
            String key=MediaAssets.driverKey(y,DataStore.str(driver,"driverId"),DataStore.teamId(row));Bitmap b=media.cached(key);
            if(b!=null)v.setImageViewBitmap(PHOTOS[i],MediaAssets.limit(b,192));else if(media.known(key))pending.add(key);
        }
        JSONObject team=DataStore.at(cs,0);String key=MediaAssets.logoKey(y,DataStore.teamId(team));
        Bitmap logo=media.cached(key);if(logo!=null){v.setImageViewBitmap(R.id.stand_team_logo,MediaAssets.limit(logo,96));v.setInt(R.id.stand_team_logo,"setBackgroundColor",media.lightLogo(key)?0xffeeeae5:0x00000000);}else if(media.known(key))pending.add(key);
        v.setTextViewText(R.id.stand_widget_teams,cs.length()==0?"WCC pending":"WCC · "+DataStore.team(team)+"  "+DataStore.str(team,"points")+" pts");
        PendingIntent open=PendingIntent.getActivity(c,2,new Intent(c,MainActivity.class).putExtra("open_standings",true),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.stand_widget_surface,open);am.updateAppWidget(widgetId,v);}
        for(String missing:pending)media.request(missing,b->{if(b!=null)update(c);});
    }
}
