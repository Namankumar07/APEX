package com.apex.racehub;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.Instant;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL="apex_sessions";
    static void schedule(Context c){
        DataStore d=new DataStore(c);AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        Intent in=new Intent(c,ReminderReceiver.class).setAction("com.apex.racehub.REMINDER");
        PendingIntent existing=PendingIntent.getBroadcast(c,20,in,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);if(existing!=null)am.cancel(existing);
        if(!d.p.getBoolean("reminders",false))return;
        int mins=d.p.getInt("lead",30);
        DataStore.Session s=d.nextAfter(Instant.now().plusSeconds(60L*mins),false);
        if(s==null)return;
        in.putExtra("title",s.name());in.putExtra("kind",s.kind);in.putExtra("when",s.start.toEpochMilli());
        PendingIntent pi=PendingIntent.getBroadcast(c,20,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,s.start.toEpochMilli()-mins*60000L,pi);
    }
    @Override public void onReceive(Context c,Intent in){
        if("android.intent.action.BOOT_COMPLETED".equals(in.getAction())){schedule(c);return;}
        DataStore d=new DataStore(c);
        if(!d.p.getBoolean("reminders",false))return;
        long when=in.getLongExtra("when",0);if(when>System.currentTimeMillis()){
            NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            n.createNotificationChannel(new NotificationChannel(CHANNEL,"F1 session reminders",NotificationManager.IMPORTANCE_DEFAULT));
            PendingIntent open=PendingIntent.getActivity(c,1,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            if(Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==android.content.pm.PackageManager.PERMISSION_GRANTED){
                n.notify(20,new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_apex).setContentTitle(in.getStringExtra("title"))
                    .setContentText(in.getStringExtra("kind")+" starts at "+DataStore.date(Instant.ofEpochMilli(when),DataStore.IST)+" IST")
                    .setContentIntent(open).setAutoCancel(true).build());
            }
        }
        schedule(c);
    }
}
