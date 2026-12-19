package com.apex.racehub;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public class ClockStudioActivity extends Activity {
    int widgetId=AppWidgetManager.INVALID_APPWIDGET_ID;
    String selected;MediaAssets media;FrameLayout preview;LinearLayout grid;
    final Map<String,LinearLayout> cells=new HashMap<>();
    final int BG=RaceStyle.BG,TEXT=RaceStyle.TEXT,MUTED=RaceStyle.MUTED,CARD=RaceStyle.CARD;
    int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));return t;}
    GradientDrawable box(int c,int radius,int line){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));if(line!=0)d.setStroke(dp(1.5f),line);return d;}
    LinearLayout col(){LinearLayout x=new LinearLayout(this);x.setOrientation(LinearLayout.VERTICAL);return x;}
    void gap(LinearLayout x,int n){x.addView(new View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        widgetId=getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);
        if(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID)setResult(RESULT_CANCELED,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));
        media=MediaAssets.of(this);selected=ClockWidget.team(this,widgetId);if(state!=null)selected=state.getString("team",selected);
        ScrollView sv=new ScrollView(this);sv.setFillViewport(true);LinearLayout body=col();body.setBackgroundColor(BG);body.setPadding(dp(18),dp(18),dp(18),dp(24));sv.addView(body);setContentView(sv);
        LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.HORIZONTAL);head.setGravity(Gravity.CENTER_VERTICAL);
        TextView back=text("‹",30,TEXT,true);back.setGravity(Gravity.CENTER);back.setBackground(box(CARD,12,RaceStyle.LINE));head.addView(back,new LinearLayout.LayoutParams(dp(44),dp(40)));back.setOnClickListener(v->finish());
        TextView brand=text("APEX  /  WIDGET STUDIO",10,RaceStyle.RED,true);brand.setLetterSpacing(.09f);brand.setPadding(dp(13),0,0,0);head.addView(brand,new LinearLayout.LayoutParams(0,-2,1));body.addView(head);
        gap(body,20);body.addView(text("Team clocks",32,TEXT,true));gap(body,6);body.addView(text("Choose a team for your home-screen clock. Preview updates in real time.",13,MUTED,false));gap(body,16);
        preview=new FrameLayout(this);preview.setClickable(true);RaceStyle.press(preview);body.addView(preview,new LinearLayout.LayoutParams(-1,dp(160)));refreshPreview();
        gap(body,14);TextView choose=text(widgetId==AppWidgetManager.INVALID_APPWIDGET_ID?"Add clock to home screen":"Apply this team",15,TEXT,true);choose.setGravity(Gravity.CENTER);choose.setPadding(dp(12),dp(15),dp(12),dp(15));choose.setBackground(RaceStyle.surface(this,0xffed2c15,13,0xffff634e));RaceStyle.elevate(choose,4);RaceStyle.press(choose);body.addView(choose,new LinearLayout.LayoutParams(-1,-2));choose.setOnClickListener(v->apply());
        gap(body,21);body.addView(text("Select team",19,TEXT,true));gap(body,9);
        grid=col();body.addView(grid);
        String[] teamIds=media.teamIds();for(int i=0;i<teamIds.length;i+=2){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
            for(int j=i;j<Math.min(i+2,teamIds.length);j++){
                MediaAssets.Theme t=media.theme(teamIds[j]);
                LinearLayout cell=new RaceStyle.TiltCard(this);cell.setOrientation(LinearLayout.HORIZONTAL);cell.setGravity(Gravity.CENTER_VERTICAL);cell.setPadding(dp(9),dp(8),dp(7),dp(8));
                ImageView logo=new ImageView(this);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);cell.addView(logo,new LinearLayout.LayoutParams(dp(34),dp(34)));media.load(logo,MediaAssets.logoKey(t.id));
                TextView name=text(t.name,12,TEXT,true);name.setMaxLines(2);name.setPadding(dp(8),0,0,0);cell.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(60),1);if(j>i)cp.leftMargin=dp(8);row.addView(cell,cp);cells.put(t.id,cell);
                cell.setOnClickListener(v->{selected=t.id;paintCells();refreshPreview();});cell.setContentDescription("Choose "+t.name);
            }
            if(i+1==teamIds.length){row.addView(new View(this),new LinearLayout.LayoutParams(0,dp(60),1));}
            grid.addView(row,new LinearLayout.LayoutParams(-1,-2));gap(grid,8);
        }
        for(String id:teamIds)if(!id.equals(selected))media.requestOfficialCar(MediaAssets.carKey(id),b->{if(selected.equals(id))refreshPreview();});
        paintCells();gap(body,10);body.addView(text("Time follows your phone’s clock and 12/24-hour setting. All 11 clean emblems are bundled. Transparent official car renders download once and are cached; a bundled transparent car cutout is used if the render cannot be reached. Small widget sizes prioritize the clock over the car artwork. The clock artwork stays compact even in a tall launcher slot. For a smaller occupied space, resize the widget or remove it and add it again.",12,MUTED,false));
    }
    void paintCells(){for(Map.Entry<String,LinearLayout> e:cells.entrySet()){
        MediaAssets.Theme t=media.theme(e.getKey());boolean yes=e.getKey().equals(selected);e.getValue().setBackground(RaceStyle.surface(this,yes?RaceStyle.mix(CARD,t.accent,.15f):CARD,13,yes?t.accent:RaceStyle.LINE));RaceStyle.elevate(e.getValue(),yes?4:2);
    }}
    void refreshPreview(){
        if(preview==null||isFinishing()||isDestroyed())return;
        preview.removeAllViews();View v=ClockWidget.remote(this,selected,widgetId,false).apply(this,preview);preview.addView(v,new FrameLayout.LayoutParams(-1,-1));
        final String id=selected;
        media.requestOfficialCar(MediaAssets.carKey(id),b->{if(b!=null&&selected.equals(id)&&!isFinishing()&&!isDestroyed())refreshPreview();});
    }
    void apply(){
        ClockWidget.select(this,widgetId,selected);
        if(widgetId!=AppWidgetManager.INVALID_APPWIDGET_ID){ClockWidget.updateOne(this,widgetId);setResult(RESULT_OK,new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));finish();return;}
        AppWidgetManager m=AppWidgetManager.getInstance(this);
        if(m.isRequestPinAppWidgetSupported()){
            boolean requested=m.requestPinAppWidget(new ComponentName(this,ClockWidget.class),null,null);
            Toast.makeText(this,requested?"Confirm adding the clock with your launcher.":"Long-press your home screen → Widgets → APEX team clock.",Toast.LENGTH_LONG).show();
        }else new android.app.AlertDialog.Builder(this).setTitle("Add the clock").setMessage("Long-press your home screen, select Widgets, then APEX team clock. Your selected team will be the default.").setPositiveButton("OK",null).show();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("team",selected);}
}
