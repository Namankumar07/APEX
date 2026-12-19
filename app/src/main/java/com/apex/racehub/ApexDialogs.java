package com.apex.racehub;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Native searchable APEX selection panels. No system-grey list/dialog chrome. */
final class ApexDialogs {
    static int dp(Activity a,int n){return RaceStyle.dp(a,n);}
    static TextView text(Activity a,String value,int size,int color,boolean bold){TextView t=new TextView(a);t.setText(value);t.setTextColor(color);t.setTextSize(size);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));return t;}
    static LinearLayout col(Activity a){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Activity a){LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static void gap(Activity a,LinearLayout l,int x){l.addView(new View(a),new LinearLayout.LayoutParams(1,dp(a,x)));}
    static void weight(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    static TextView action(Activity a,String label,boolean primary,Runnable click){TextView t=text(a,label,13,primary?RaceStyle.TEXT:RaceStyle.MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(a,10),dp(a,12),dp(a,10),dp(a,12));t.setBackground(RaceStyle.surface(a,primary?0xffed2c15:RaceStyle.CARD2,11,primary?0xffff6048:RaceStyle.LINE));RaceStyle.press(t);t.setOnClickListener(v->click.run());return t;}
    static Dialog create(Activity a,LinearLayout content){
        Dialog d=new Dialog(a);d.requestWindowFeature(Window.FEATURE_NO_TITLE);d.setContentView(content);
        Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.67f);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        return d;
    }
    static LinearLayout panel(Activity a){LinearLayout x=col(a);x.setPadding(dp(a,15),dp(a,15),dp(a,15),dp(a,15));x.setBackground(RaceStyle.surface(a,0xff1c1b1a,20,0xff714139));return x;}
    static void head(Activity a,LinearLayout panel,String title,String subtitle,Dialog d,String country){
        LinearLayout top=row(a);if(country!=null&&!country.isEmpty()){ImageView flag=CountryFlags.view(a,country);top.addView(flag,new LinearLayout.LayoutParams(dp(a,46),dp(a,34)));View spacer=new View(a);top.addView(spacer,new LinearLayout.LayoutParams(dp(a,10),1));}
        LinearLayout info=col(a);TextView label=text(a,title,22,RaceStyle.TEXT,true);info.addView(label);if(subtitle!=null&&!subtitle.isEmpty()){gap(a,info,4);info.addView(text(a,subtitle,12,RaceStyle.MUTED,false));}weight(top,info);
        TextView close=text(a,"×",24,RaceStyle.MUTED,true);close.setGravity(Gravity.CENTER);top.addView(close,new LinearLayout.LayoutParams(dp(a,36),dp(a,36)));close.setContentDescription("Close");close.setOnClickListener(v->d.dismiss());panel.addView(top);gap(a,panel,11);
        View line=new View(a);line.setBackgroundColor(0xffb82b1a);panel.addView(line,new LinearLayout.LayoutParams(-1,dp(a,2)));gap(a,panel,10);
    }
    static void show(Activity a,Dialog d){if(a.isFinishing()||a.isDestroyed())return;d.show();Window w=d.getWindow();if(w!=null){int width=a.getResources().getDisplayMetrics().widthPixels;w.setLayout(Math.min(width-dp(a,28),dp(a,480)),-2);}}
    static final class Option{
        final String title,subtitle,mediaKey,country;
        Option(String title,String subtitle,String mediaKey,String country){this.title=title;this.subtitle=subtitle;this.mediaKey=mediaKey;this.country=country;}
        Option(String title){this(title,"","","");}
    }
    static List<Option> years(int max,int min){ArrayList<Option> rows=new ArrayList<>();for(int y=max;y>=min;y--)rows.add(new Option(String.valueOf(y)));return rows;}
    static void choose(Activity a,String title,String subtitle,List<Option> options,int selected,String searchHint,IntConsumer chosen){
        LinearLayout panel=panel(a);Dialog d=create(a,panel);head(a,panel,title,subtitle,d,"");
        final ArrayList<Integer> visible=new ArrayList<>();for(int i=0;i<options.size();i++)visible.add(i);
        ListView list=new ListView(a);list.setDivider(null);list.setSelector(new ColorDrawable(Color.TRANSPARENT));list.setVerticalScrollBarEnabled(true);list.setCacheColorHint(Color.TRANSPARENT);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return visible.size();}public Object getItem(int p){return options.get(visible.get(p));}public long getItemId(int p){return visible.get(p);}
            public View getView(int p,View unused,android.view.ViewGroup parent){
                int index=visible.get(p);Option o=options.get(index);boolean active=index==selected;LinearLayout wrap=col(a);wrap.setPadding(0,0,0,dp(a,5));
                LinearLayout card=row(a);card.setPadding(dp(a,10),dp(a,8),dp(a,10),dp(a,8));card.setMinimumHeight(dp(a,o.mediaKey.isEmpty()?48:64));card.setBackground(RaceStyle.surface(a,active?0xff4a2420:0xff282625,11,active?RaceStyle.RED:0xff3c3836));
                TextView imageNote=text(a,"",10,RaceStyle.MUTED,false);imageNote.setVisibility(View.GONE);if(!o.mediaKey.isEmpty()){ImageView img=new ImageView(a);img.setScaleType(ImageView.ScaleType.CENTER_CROP);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(0xff37312e);bg.setCornerRadius(dp(a,7));img.setBackground(bg);img.setClipToOutline(true);MediaAssets.of(a).load(img,o.mediaKey,imageNote);card.addView(img,new LinearLayout.LayoutParams(dp(a,45),dp(a,49)));}
                else if(!o.country.isEmpty())card.addView(CountryFlags.view(a,o.country),new LinearLayout.LayoutParams(dp(a,40),dp(a,30)));
                if(!o.mediaKey.isEmpty()||!o.country.isEmpty()){View sp=new View(a);card.addView(sp,new LinearLayout.LayoutParams(dp(a,10),1));}
                LinearLayout labels=col(a);labels.addView(text(a,o.title,15,RaceStyle.TEXT,true));if(!o.subtitle.isEmpty()){gap(a,labels,4);TextView sub=text(a,o.subtitle,11,RaceStyle.MUTED,false);sub.setMaxLines(2);labels.addView(sub);}if(!o.mediaKey.isEmpty())labels.addView(imageNote);weight(card,labels);
                TextView mark=text(a,active?"✓":"›",18,active?RaceStyle.RED:RaceStyle.MUTED,true);card.addView(mark);wrap.addView(card,new LinearLayout.LayoutParams(-1,-2));return wrap;
            }
        };
        list.setAdapter(adapter);list.setOnItemClickListener((parent,view,position,id)->{int choice=visible.get(position);d.dismiss();chosen.accept(choice);});
        if(searchHint!=null&&!searchHint.isEmpty()){EditText search=new EditText(a);search.setTextSize(14);search.setTextColor(RaceStyle.TEXT);search.setHintTextColor(RaceStyle.MUTED);search.setHint(searchHint);search.setSingleLine(true);search.setPadding(dp(a,12),dp(a,10),dp(a,12),dp(a,10));search.setBackground(RaceStyle.surface(a,0xff111111,10,RaceStyle.LINE));search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);panel.setFocusableInTouchMode(true);panel.addView(search,new LinearLayout.LayoutParams(-1,-2));gap(a,panel,9);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int aft){}public void onTextChanged(CharSequence s,int st,int before,int count){String q=s.toString().trim().toLowerCase(Locale.ROOT);visible.clear();for(int i=0;i<options.size();i++){Option o=options.get(i);if((o.title+" "+o.subtitle+" "+o.country).toLowerCase(Locale.ROOT).contains(q))visible.add(i);}adapter.notifyDataSetChanged();}public void afterTextChanged(Editable e){}});}
        int height=Math.min((int)(a.getResources().getDisplayMetrics().heightPixels*.53f),dp(a,Math.max(62,options.size()*65)));
        panel.addView(list,new LinearLayout.LayoutParams(-1,height));gap(a,panel,9);panel.addView(action(a,"Cancel",false,d::dismiss));
        panel.requestFocus();show(a,d);if(selected>=0&&selected<options.size())list.setSelection(selected);
    }
    static void content(Activity a,String title,String subtitle,String country,View content,String button,Runnable onAction){
        LinearLayout p=panel(a);Dialog d=create(a,p);head(a,p,title,subtitle,d,country);ScrollView scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        int max=(int)(a.getResources().getDisplayMetrics().heightPixels*.53);content.measure(View.MeasureSpec.makeMeasureSpec(a.getResources().getDisplayMetrics().widthPixels-dp(a,64),View.MeasureSpec.AT_MOST),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        p.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(max,Math.max(dp(a,50),content.getMeasuredHeight()))));gap(a,p,12);
        if(button==null)p.addView(action(a,"Close",false,d::dismiss));else {LinearLayout buttons=row(a);weight(buttons,action(a,"Close",false,d::dismiss));View sp=new View(a);buttons.addView(sp,new LinearLayout.LayoutParams(dp(a,8),1));weight(buttons,action(a,button,true,()->{d.dismiss();onAction.run();}));p.addView(buttons);}show(a,d);
    }
}
