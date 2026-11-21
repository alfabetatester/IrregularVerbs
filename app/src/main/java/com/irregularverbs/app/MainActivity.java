package com.irregularverbs.app;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
    private final ArrayList<String[]> verbs = new ArrayList<>();
    private final Random random = new Random();
    private LinearLayout root, content;
    private SharedPreferences prefs;
    private int current = 0, correct = 0, answered = 0, mode = 0, level = 0;
    private final String[] levels = {"A1", "A2", "B1", "B2", "C1", "C2"};
    private boolean locked = false;
    private final int GREEN = Color.rgb(64, 177, 100), DARK = Color.rgb(30, 50, 43);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(DARK);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        prefs = getSharedPreferences("progress", MODE_PRIVATE);
        try (InputStream in = getAssets().open("verbs.json")) {
            byte[] bytes = new byte[in.available()]; int offset = 0, n;
            while (offset < bytes.length && (n = in.read(bytes, offset, bytes.length - offset)) > 0) offset += n;
            JSONArray data = new JSONArray(new String(bytes, StandardCharsets.UTF_8));
            for (int i = 0; i < data.length(); i++) {
                JSONArray item = data.getJSONArray(i);
                verbs.add(new String[]{item.getString(0),item.getString(1),item.getString(2),item.getString(3)});
            }
        } catch (Exception e) { Toast.makeText(this,"Ошибка загрузки словаря",Toast.LENGTH_LONG).show(); }
        showHome();
    }
    private int dp(int n) { return (int)(getResources().getDisplayMetrics().density*n+.5f); }
    private GradientDrawable bg(int color,int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }
    private TextView text(String s,int size,boolean bold) { TextView v = new TextView(this); v.setText(s);v.setTextSize(size);v.setTextColor(DARK); if(bold)v.setTypeface(null,Typeface.BOLD);return v; }
    private void space(LinearLayout l,int height) { View v = new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(height))); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l; }
    private void start(String title) {
        root = column();root.setBackgroundColor(Color.rgb(247,250,248));setContentView(root);
        TextView header = text("‹    "+title,22,true);header.setTextColor(Color.WHITE);header.setPadding(dp(22),dp(18),dp(16),dp(18));header.setBackgroundColor(DARK);
        header.setOnClickListener(v->showHome());root.addView(header);
        ScrollView scroll = new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        content = column();content.setPadding(dp(20),dp(22),dp(20),dp(24));scroll.addView(content);
    }
    private void button(LinearLayout parent,String title,Runnable click) {
        TextView b = text(title,17,true);b.setGravity(Gravity.CENTER);b.setTextColor(Color.WHITE);b.setPadding(dp(14),dp(17),dp(14),dp(17));b.setBackground(bg(GREEN,15));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);parent.addView(b,p);b.setOnClickListener(v->click.run());
    }
    private void label(String value) { TextView t=text(value,17,false);t.setPadding(dp(4),dp(8),dp(4),dp(8));content.addView(t); }
    private void showHome() {
        start("Irregular Verbs");
        TextView hero=text("Учи неправильные глаголы 🇬🇧",27,true);content.addView(hero);space(content,12);
        label("В словаре: "+verbs.size()+" глаголов");
        label("Правильных ответов: "+prefs.getInt("right",0));
        label("Всего ответов: "+prefs.getInt("total",0));space(content,20);
        button(content,"🎯  Выбрать уровень",this::showLevels);
        button(content,"📖  Открыть словарь",this::showDictionary);
        button(content,"📊  Мой прогресс",this::showStats);
        label("Приложение работает без интернета. Результаты сохраняются на устройстве.");
    }
    private void showLevels() {
        start("Выбор уровня");
        label("Уровни — это сложность упражнений, а не официальная оценка CEFR.");
        space(content,12);
        String[] details = {
            "A1 · Начальный — русский глагол → три английские формы",
            "A2 · Базовый — три формы и Past Simple",
            "B1 · Средний — смешанные задания и переводы",
            "B2 · Выше среднего — смешанные задания в обе стороны",
            "C1 · Продвинутый — впиши Past Simple или Past Participle",
            "C2 · Мастерство — впиши все три формы без подсказок"
        };
        for (int i=0;i<details.length;i++) {
            final int chosen=i;
            button(content,details[i],()->{level=chosen;answered=0;correct=0;nextQuestion();});
        }
    }
    private void showDictionary() {
        start("Словарь");label("V1 — Infinitive  •  V2 — Past Simple  •  V3 — Past Participle");
        for(String[] verb:verbs) {
            LinearLayout card=column();card.setPadding(dp(16),dp(12),dp(16),dp(12));card.setBackground(bg(Color.WHITE,14));
            card.addView(text(verb[0]+" — "+verb[3],18,true));space(card,5);
            TextView forms=text(verb[0]+"  ·  "+verb[1]+"  ·  "+verb[2],15,false);forms.setTextColor(Color.DKGRAY);card.addView(forms);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);content.addView(card,p);
        }
    }
    private String forms(String[] item) {
        return item[0]+", "+item[1]+", "+item[2];
    }
    private void nextQuestion() {
        if(verbs.isEmpty()) {showHome();return;}
        if(answered>=10){showResults();return;}
        start("Уровень "+levels[level]+"  ·  "+(answered+1)+"/10");
        locked=false;
        current=random.nextInt(verbs.size());
        mode=level==0?0:level==1?random.nextInt(2):level==2?random.nextInt(4):level==3?random.nextInt(5):level==4?5+random.nextInt(2):7;
        String[] item=verbs.get(current);
        // 0: Russian -> full paradigm; 1: English -> V2;
        // 2: English -> V3; 3: English -> Russian; 4: English forms -> Russian.
        int field=mode==0?-1:mode==1||mode==5?1:mode==2||mode==6?2:3;
        String prompt=mode==0||mode==7?item[3]:mode==4?forms(item):item[0];
        String question=mode==0?"Выбери три формы глагола":mode==1?"Выбери Past Simple (V2)":mode==2?"Выбери Past Participle (V3)":mode==5?"Впиши Past Simple (V2)":mode==6?"Впиши Past Participle (V3)":mode==7?"Впиши V1, V2, V3 через запятую":"Выбери русский перевод";
        label(question);
        space(content,12);
        TextView word=text(prompt,mode==4?25:34,true);
        word.setGravity(Gravity.CENTER);
        content.addView(word);
        space(content,22);
        String answer=mode==7||field<0?forms(item):item[field];
        if(mode>=5) {
            EditText input=new EditText(this);
            input.setSingleLine(true);
            input.setTextSize(19);
            input.setHint(mode==7?"V1, V2, V3":"Английская форма");
            content.addView(input,new LinearLayout.LayoutParams(-1,-2));
            space(content,16);
            button(content,"Проверить ответ",()->{
                if(locked)return;
                locked=true;
                String entered=input.getText().toString().trim();
                boolean ok=matchesAnswer(entered,answer,mode==7);
                recordAnswer(item,ok);
                label(ok?"✓ Верно!":"✕ Правильный ответ: "+answer);
                button(content,"Продолжить →",this::nextQuestion);
            });
            return;
        }
        LinkedHashSet<String> options=new LinkedHashSet<>();
        options.add(answer);
        int attempts=0;
        while(options.size()<4 && attempts++<500) {
            String[] candidate=verbs.get(random.nextInt(verbs.size()));
            options.add(field<0?forms(candidate):candidate[field]);
        }
        ArrayList<String> shuffled=new ArrayList<>(options);
        Collections.shuffle(shuffled);
        for(String option:shuffled) {
            TextView b=text(option,mode==0?16:18,true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(12),dp(17),dp(12),dp(17));
            b.setBackground(bg(Color.WHITE,14));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
            p.bottomMargin=dp(10);
            content.addView(b,p);
            b.setOnClickListener(v->{
                if(locked)return;
                locked=true;
                boolean ok=option.equals(answer);
                recordAnswer(item,ok);
                b.setBackground(bg(ok?Color.rgb(201,245,214):Color.rgb(255,216,216),14));
                label(ok?"✓ Верно!":"✕ Правильный ответ: "+answer);
                space(content,10);
                button(content,"Продолжить →",this::nextQuestion);
            });
        }
    }
    private boolean matchesAnswer(String entered,String expected,boolean allForms) {
        String[] expectedForms=expected.split(",");
        String[] typed=entered.toLowerCase(Locale.ROOT).trim().split(",");
        if(allForms) {
            if(typed.length!=3)return false;
            for(int i=0;i<3;i++)if(!matchesVariant(typed[i].trim(),expectedForms[i].trim()))return false;
            return true;
        }
        return matchesVariant(entered.toLowerCase(Locale.ROOT),expected);
    }
    private boolean matchesVariant(String typed,String variants) {
        for(String v:variants.toLowerCase(Locale.ROOT).split("/")) {
            if(typed.trim().replaceAll("\\s+"," ").equals(v.trim().replaceAll("\\s+"," ")))return true;
        }
        return false;
    }
    private void recordAnswer(String[] item,boolean ok) {
        answered++;
        if(ok)correct++;
        prefs.edit().putInt("total",prefs.getInt("total",0)+1)
            .putInt("right",prefs.getInt("right",0)+(ok?1:0))
            .putInt("seen_"+item[0],prefs.getInt("seen_"+item[0],0)+1)
            .putInt("right_"+item[0],prefs.getInt("right_"+item[0],0)+(ok?1:0))
            .apply();
    }
    private void showResults() {
        start("Урок завершён");
        TextView trophy=text("🏆",54,true);trophy.setGravity(Gravity.CENTER);content.addView(trophy);
        TextView score=text(correct+" / 10",38,true);score.setGravity(Gravity.CENTER);content.addView(score);
        label("Правильных ответов: "+correct+". Продолжай тренироваться, чтобы закрепить формы.");space(content,20);
        button(content,"Ещё 10 вопросов",()->{answered=0;correct=0;nextQuestion();});button(content,"Выбрать уровень",this::showLevels);button(content,"На главную",this::showHome);
    }
    private void showStats() {
        start("Мой прогресс");int total=prefs.getInt("total",0),right=prefs.getInt("right",0),studied=0;
        for(String[] item:verbs)if(prefs.getInt("seen_"+item[0],0)>0)studied++;
        label("Ответов всего: "+total);label("Правильных: "+right);
        label("Точность: "+(total==0?0:Math.round(100f*right/total))+"%");
        label("Встречалось глаголов: "+studied+" из "+verbs.size());
        space(content,14);label("Сложные глаголы:");int mistakes=0;
        for(String[] item:verbs) {
            int seen=prefs.getInt("seen_"+item[0],0),ok=prefs.getInt("right_"+item[0],0);
            if(seen>ok){label(item[0]+" — "+item[3]+" (ошибок: "+(seen-ok)+")");mistakes++;}
        }
        if(mistakes==0)label("Пока нет ошибок — так держать!");
    }
}
