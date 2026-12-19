package com.apex.racehub;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
import java.time.Instant;
import java.util.Locale;

public class ApexWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){update(c);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,android.os.Bundle options){update(c);}
    static void update(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);int[] ids=manager.getAppWidgetIds(new ComponentName(c,ApexWidget.class));if(ids.length==0)return;DataStore d=new DataStore(c);DataStore.Session next=d.next(false);
        for(int id:ids){int h=manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,0);RemoteViews v=new RemoteViews(c.getPackageName(),h>0&&h<132?R.layout.widget_compact:R.layout.widget);v.setImageViewBitmap(R.id.widget_art,ClockArt.racePanel());
        v.setTextViewText(R.id.widget_event,next==null?"Schedule pending":next.name());
        v.setTextViewText(R.id.widget_session,next==null?"":next.kind);
        if(next!=null){android.graphics.Bitmap flag=CountryFlags.image(c,CountryFlags.country(next.race));v.setViewVisibility(R.id.widget_flag,flag==null?android.view.View.GONE:android.view.View.VISIBLE);if(flag!=null)v.setImageViewBitmap(R.id.widget_flag,flag);long[] a=DataStore.countdown(next.start,Instant.now());
            v.setTextViewText(R.id.widget_days,String.format(Locale.UK,"%02d",a[0]));
            v.setTextViewText(R.id.widget_hours,String.format(Locale.UK,"%02d",a[1]));
            v.setTextViewText(R.id.widget_minutes,String.format(Locale.UK,"%02d",a[2]));
            v.setTextViewText(R.id.widget_leader,DataStore.date(next.start,DataStore.IST)+" IST");
        }else{v.setViewVisibility(R.id.widget_flag,android.view.View.GONE);v.setTextViewText(R.id.widget_days,"—");v.setTextViewText(R.id.widget_hours,"—");v.setTextViewText(R.id.widget_minutes,"—");v.setTextViewText(R.id.widget_leader,"Open APEX to refresh.");}
        PendingIntent open=PendingIntent.getActivity(c,1,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.widget_surface,open);manager.updateAppWidget(id,v);}
    }
}
