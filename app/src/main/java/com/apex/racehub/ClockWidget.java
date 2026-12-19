package com.apex.racehub;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.Bitmap;
import android.widget.RemoteViews;
import android.os.Bundle;
import android.view.View;

public class ClockWidget extends AppWidgetProvider {
    static final String PREF="apex_clock_v1";
    static final String DEFAULT="default_team";
    static String team(Context c,int id){
        SharedPreferences p=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);
        String key="clock:"+id;
        String chosen=MediaAssets.of(c).theme(p.getString(key,p.getString(DEFAULT,"red_bull"))).id;
        // Launchers can skip the configuration activity. Lock the default to the
        // instance at its first update, rather than changing older clocks later.
        if(id!=AppWidgetManager.INVALID_APPWIDGET_ID&&!p.contains(key))p.edit().putString(key,chosen).apply();
        return chosen;
    }
    static void select(Context c,int id,String team){
        SharedPreferences.Editor e=c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit();
        e.putString(DEFAULT,team);if(id!=AppWidgetManager.INVALID_APPWIDGET_ID)e.putString("clock:"+id,team);e.apply();
    }
    static RemoteViews remote(Context c,String id,int widgetId,boolean click){
        MediaAssets m=MediaAssets.of(c);MediaAssets.Theme t=m.theme(id);
        Bundle options=widgetId==AppWidgetManager.INVALID_APPWIDGET_ID||!click?new Bundle():AppWidgetManager.getInstance(c).getAppWidgetOptions(widgetId);int h=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,0),w=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,0);
        RemoteViews v=new RemoteViews(c.getPackageName(),h==0||h>=152?R.layout.widget_clock_large:h>=96?R.layout.widget_clock:h>=82?R.layout.widget_clock_slim:R.layout.widget_clock_micro);
        v.setImageViewBitmap(R.id.clock_art,ClockArt.background(t));
        v.setTextViewText(R.id.clock_team,t.name.toUpperCase(java.util.Locale.ROOT));v.setTextColor(R.id.clock_seconds,t.id.equals("red_bull")?0xffff351e:t.accent);v.setTextColor(R.id.clock_apex,t.secondary);v.setTextColor(R.id.clock_date,t.id.equals("red_bull")?0xffff5a43:0xffded9d3);
        Bitmap logo=m.cached(MediaAssets.logoKey(t.id)),car=(h==0||h>=82)&&(w==0||w>=230)&&c.getResources().getConfiguration().fontScale<=(h==0||h>=152?1.4f:1.15f)?m.clockCar(t.id):null;
        if(logo!=null){v.setImageViewBitmap(R.id.clock_logo,MediaAssets.limit(logo,224));v.setInt(R.id.clock_logo,"setBackgroundColor",m.lightLogo(MediaAssets.logoKey(t.id))?0xffeeeae5:0x00000000);}
        if(car!=null){v.setImageViewBitmap(R.id.clock_car,MediaAssets.limit(car,800));v.setViewVisibility(R.id.clock_car,View.VISIBLE);}
        else v.setViewVisibility(R.id.clock_car,View.GONE);
        if(click){
            Intent i=new Intent(c,ClockStudioActivity.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId);
            PendingIntent pi=PendingIntent.getActivity(c,1000+widgetId,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            v.setOnClickPendingIntent(R.id.clock_surface,pi);
        }
        return v;
    }
    static void updateOne(Context context,int id){
        Context c=context.getApplicationContext();AppWidgetManager m=AppWidgetManager.getInstance(c);
        if(id==AppWidgetManager.INVALID_APPWIDGET_ID)return;
        String t=team(c,id);m.updateAppWidget(id,remote(c,t,id,true));
        MediaAssets media=MediaAssets.of(c);
        media.request(MediaAssets.logoKey(t),b->{if(b!=null&&m.getAppWidgetInfo(id)!=null&&t.equals(team(c,id)))m.updateAppWidget(id,remote(c,t,id,true));});String carKey=MediaAssets.carKey(t);media.requestOfficialCar(carKey,b->{if(b!=null&&m.getAppWidgetInfo(id)!=null&&t.equals(team(c,id)))m.updateAppWidget(id,remote(c,t,id,true));});
    }
    static void updateAll(Context c){
        int[] ids=AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c,ClockWidget.class));
        for(int id:ids)updateOne(c,id);
    }
    @Override public void onReceive(Context c,Intent i){super.onReceive(c,i);if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))updateAll(c);}
    @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){for(int id:ids)updateOne(c,id);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle options){updateOne(c,id);}
    @Override public void onDeleted(Context c,int[] ids){SharedPreferences.Editor e=c.getSharedPreferences(PREF,Context.MODE_PRIVATE).edit();for(int id:ids)e.remove("clock:"+id);e.apply();}
}
