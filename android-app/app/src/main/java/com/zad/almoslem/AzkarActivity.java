package com.zad.almoslem;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class AzkarActivity extends Activity {
    private final int green=Color.rgb(8,48,40), ink=Color.rgb(40,58,48);
    private static class Zikr {
        String text, source, category; int count;
        Zikr(String c,String t,String s,int n){category=c;text=t;source=s;count=n;}
    }
    private final ArrayList<Zikr> items=new ArrayList<>();
    private final ArrayList<Zikr> localItems=new ArrayList<>();
    private final ArrayList<Zikr> shown=new ArrayList<>();
    private TextView zikrText, sourceText, countText, positionText;
    private Spinner categorySpinner;
    private int index=0, remaining=0;
    private String currentCategory="أذكار الصباح";

    @Override public void onCreate(Bundle state){super.onCreate(state);AppThemeColors.apply(this);load();localItems.addAll(items);build();applyRemoteAzkar();RemoteContentRepository.sync(this, "azkar", this::applyRemoteAzkar);}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER);t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(dp(5),1.08f);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private void add(String c,String t,String s,int n){items.add(new Zikr(c,t,s,n));}
    private void load(){
        String morning="أذكار الصباح", evening="أذكار المساء", sleep="أذكار النوم", prayer="أذكار بعد الصلاة";
        String wake="أذكار الاستيقاظ", sorrow="أذكار الهم والحزن", travel="دعاء السفر", istikhara="دعاء الاستخارة";
        add(morning,"أصبحنا وأصبح الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير. رب أسألك خير ما في هذا اليوم وخير ما بعده، وأعوذ بك من شر ما في هذا اليوم وشر ما بعده. رب أعوذ بك من الكسل وسوء الكبر، رب أعوذ بك من عذاب في النار وعذاب في القبر.","رواه مسلم",1);
        add(morning,"اللهم بك أصبحنا، وبك أمسينا، وبك نحيا، وبك نموت، وإليك النشور.","رواه أبو داود والترمذي، وصححه أهل العلم",1);
        add(morning,"اللهم أنت ربي لا إله إلا أنت، خلقتني وأنا عبدك، وأنا على عهدك ووعدك ما استطعت، أعوذ بك من شر ما صنعت، أبوء لك بنعمتك علي، وأبوء بذنبي، فاغفر لي؛ فإنه لا يغفر الذنوب إلا أنت.","سيد الاستغفار — رواه البخاري",1);
        add(morning,"اللهم إني أسألك العفو والعافية في الدنيا والآخرة، اللهم إني أسألك العفو والعافية في ديني ودنياي وأهلي ومالي.","رواه أبو داود وابن ماجه، وصححه الألباني",1);
        add(morning,"رضيت بالله ربًّا، وبالإسلام دينًا، وبمحمد ﷺ نبيًّا.","رواه أبو داود والترمذي",3);
        add(morning,"بسم الله الذي لا يضر مع اسمه شيء في الأرض ولا في السماء وهو السميع العليم.","رواه أبو داود والترمذي، وصححه الألباني",3);
        add(morning,"سبحان الله وبحمده.","رواه مسلم",100);
        add(morning,"اللهم صل وسلم على نبينا محمد.","ثبت الأمر بالإكثار من الصلاة عليه ﷺ، ولا يثبت لهذا الذكر عدد مخصوص في الصباح",1);
        add(evening,"أمسينا وأمسى الملك لله، والحمد لله، لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير. رب أسألك خير ما في هذه الليلة وخير ما بعدها، وأعوذ بك من شر ما في هذه الليلة وشر ما بعدها.","رواه مسلم",1);
        add(evening,"اللهم بك أمسينا، وبك أصبحنا، وبك نحيا، وبك نموت، وإليك المصير.","رواه أبو داود والترمذي",1);
        add(evening,"اللهم أنت ربي لا إله إلا أنت، خلقتني وأنا عبدك، وأنا على عهدك ووعدك ما استطعت، أعوذ بك من شر ما صنعت، أبوء لك بنعمتك علي، وأبوء بذنبي، فاغفر لي؛ فإنه لا يغفر الذنوب إلا أنت.","سيد الاستغفار — رواه البخاري",1);
        add(evening,"رضيت بالله ربًّا، وبالإسلام دينًا، وبمحمد ﷺ نبيًّا.","رواه أبو داود والترمذي",3);
        add(evening,"بسم الله الذي لا يضر مع اسمه شيء في الأرض ولا في السماء وهو السميع العليم.","رواه أبو داود والترمذي، وصححه الألباني",3);
        add(evening,"أعوذ بكلمات الله التامات من شر ما خلق.","رواه مسلم",3);
        add(evening,"سبحان الله وبحمده.","رواه مسلم",100);
        add(sleep,"باسمك اللهم أموت وأحيا.","رواه البخاري",1);
        add(sleep,"اللهم قني عذابك يوم تبعث عبادك.","رواه أبو داود والترمذي، وصححه الألباني",3);
        add(sleep,"يجمع كفيه ثم ينفث فيهما، ويقرأ: قل هو الله أحد، وقل أعوذ برب الفلق، وقل أعوذ برب الناس، ثم يمسح بهما ما استطاع من جسده، يبدأ برأسه ووجهه وما أقبل من جسده.","رواه البخاري",3);
        add(sleep,"آمَنَ الرَّسُولُ بِمَا أُنْزِلَ إِلَيْهِ مِنْ رَبِّهِ وَالْمُؤْمِنُونَ... إلى آخر سورة البقرة.","رواه البخاري ومسلم في فضل قراءة الآيتين من آخر سورة البقرة",1);
        add(sleep,"سبحان الله (33)، والحمد لله (33)، والله أكبر (34).","متفق عليه؛ وصية النبي ﷺ لفاطمة وعلي رضي الله عنهما",1);
        add(sleep,"آية الكرسي: ﴿اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ...﴾ إلى آخر الآية.","رواه البخاري في قصة أبي هريرة مع الشيطان",1);
        add(prayer,"أستغفر الله، أستغفر الله، أستغفر الله.","رواه مسلم",1);
        add(prayer,"اللهم أنت السلام، ومنك السلام، تباركت يا ذا الجلال والإكرام.","رواه مسلم",1);
        add(prayer,"سبحان الله، والحمد لله، والله أكبر؛ ثلاثًا وثلاثين، ثم تمام المائة: لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير.","رواه مسلم",1);
        add(prayer,"اللهم أعني على ذكرك وشكرك وحسن عبادتك.","رواه أبو داود والنسائي، وصححه أهل العلم",1);
        add(prayer,"قراءة آية الكرسي: ﴿اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ...﴾ إلى آخر الآية.","ورد في فضلها حديث صحيح رواه النسائي في عمل اليوم والليلة وغيره",1);
        add(morning,"اللهم عافني في بدني، اللهم عافني في سمعي، اللهم عافني في بصري، لا إله إلا أنت. اللهم إني أعوذ بك من الكفر والفقر، وأعوذ بك من عذاب القبر، لا إله إلا أنت.","رواه أبو داود، وحسّنه الألباني — تُقال ثلاثًا",3);
        add(morning,"أصبحنا على فطرة الإسلام، وعلى كلمة الإخلاص، وعلى دين نبينا محمد ﷺ، وعلى ملة أبينا إبراهيم حنيفًا مسلمًا وما كان من المشركين.","رواه أحمد، وحسّنه الألباني",1);
        add(morning,"اللهم ما أصبح بي من نعمة أو بأحد من خلقك فمنك وحدك لا شريك لك، فلك الحمد ولك الشكر.","رواه أبو داود، وحسّنه الألباني",1);
        add(morning,"قراءة: ﴿قل هو الله أحد﴾ و﴿قل أعوذ برب الفلق﴾ و﴿قل أعوذ برب الناس﴾.","رواه أبو داود والترمذي، وحسّنه الألباني — ثلاث مرات تكفيك من كل شيء",3);
        add(morning,"آية الكرسي: ﴿اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ...﴾ إلى آخر الآية.","رواه الحاكم، وصححه الألباني — من قالها حين يصبح أُجير من الجن حتى يمسي",1);
        add(morning,"لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير.","رواه البخاري — عشر مرات",10);
        add(morning,"سبحان الله وبحمده عدد خلقه، ورضا نفسه، وزنة عرشه، ومداد كلماته.","رواه مسلم",1);
        add(morning,"اللهم إني أسألك علمًا نافعًا، ورزقًا طيبًا، وعملًا متقبلًا.","رواه ابن ماجه، وحسّنه الألباني",1);
        add(evening,"اللهم عافني في بدني، اللهم عافني في سمعي، اللهم عافني في بصري، لا إله إلا أنت. اللهم إني أعوذ بك من الكفر والفقر، وأعوذ بك من عذاب القبر، لا إله إلا أنت.","رواه أبو داود، وحسّنه الألباني — تُقال ثلاثًا",3);
        add(evening,"أمسينا على فطرة الإسلام، وعلى كلمة الإخلاص، وعلى دين نبينا محمد ﷺ، وعلى ملة أبينا إبراهيم حنيفًا مسلمًا وما كان من المشركين.","رواه أحمد، وحسّنه الألباني",1);
        add(evening,"اللهم ما أمسى بي من نعمة أو بأحد من خلقك فمنك وحدك لا شريك لك، فلك الحمد ولك الشكر.","رواه أبو داود، وحسّنه الألباني",1);
        add(evening,"قراءة: ﴿قل هو الله أحد﴾ و﴿قل أعوذ برب الفلق﴾ و﴿قل أعوذ برب الناس﴾.","رواه أبو داود والترمذي، وحسّنه الألباني — ثلاث مرات تكفيك من كل شيء",3);
        add(evening,"آية الكرسي: ﴿اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ...﴾ إلى آخر الآية.","رواه الحاكم، وصححه الألباني — من قالها حين يمسي أُجير من الجن حتى يصبح",1);
        add(evening,"لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير.","رواه البخاري — عشر مرات",10);
        add(evening,"سبحان الله وبحمده عدد خلقه، ورضا نفسه، وزنة عرشه، ومداد كلماته.","رواه مسلم",1);
        add(prayer,"اللهم إني أعوذ بك من البخل، وأعوذ بك من الجبن، وأعوذ بك أن أُردّ إلى أرذل العمر، وأعوذ بك من فتنة الدنيا، وأعوذ بك من عذاب القبر.","رواه البخاري",1);
        add(prayer,"اللهم إني أعوذ بك من عذاب القبر، ومن عذاب جهنم، ومن فتنة المحيا والممات، ومن شر فتنة المسيح الدجال.","متفق عليه",1);
        add(prayer,"اللهم اغفر لي ما قدمت وما أخرت، وما أسررت وما أعلنت، وما أسرفت وما أنت أعلم به مني، أنت المقدم وأنت المؤخر، لا إله إلا أنت.","رواه مسلم — كان يقوله في دبر كل صلاة",1);
        add(sleep,"اللهم أسلمت نفسي إليك، ووجهت وجهي إليك، وفوضت أمري إليك، وألجأت ظهري إليك، رغبة ورهبة إليك، لا ملجأ ولا منجا منك إلا إليك، آمنت بكتابك الذي أنزلت، وبنبيك الذي أرسلت.","متفق عليه — من قالها ومات من ليلته مات على الفطرة",1);
        add(sleep,"اللهم رب السماوات والأرض، ورب العرش العظيم، ربنا ورب كل شيء، فالق الحب والنوى، منزل التوراة والإنجيل والفرقان، أعوذ بك من شر كل شيء أنت آخذ بناصيته. أنت الأول فليس قبلك شيء، وأنت الآخر فليس بعدك شيء، وأنت الظاهر فليس فوقك شيء، وأنت الباطن فليس دونك شيء، اقض عنا الدين وأغننا من الفقر.","رواه مسلم",1);
        add(sleep,"أعوذ بكلمات الله التامة من غضبه وعقابه، وشر عباده، ومن همزات الشياطين وأن يحضرون.","رواه أبو داود والترمذي، وحسّنه الألباني — لمن استيقظ مفزعًا في الليل",1);
        add(wake,"الحمد لله الذي أحيانا بعد ما أماتنا وإليه النشور.","رواه البخاري",1);
        add(wake,"لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير، سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر، ولا حول ولا قوة إلا بالله العلي العظيم، رب اغفر لي.","رواه البخاري — من تعارّ من الليل فقالها ثم دعا استُجيب له",1);
        add(wake,"الحمد لله الذي ردّ عليّ روحي، وعافاني في جسدي، وأذن لي بذكره.","رواه الترمذي، وحسّنه الألباني",1);
        add(wake,"أعوذ بكلمات الله التامة من غضبه وعقابه، وشر عباده، ومن همزات الشياطين وأن يحضرون.","رواه أبو داود والترمذي، وحسّنه الألباني — لمن استيقظ من الليل مفزعًا",1);
        add(sorrow,"لا إله إلا الله العظيم الحليم، لا إله إلا الله رب العرش العظيم، لا إله إلا الله رب السماوات ورب الأرض ورب العرش الكريم.","متفق عليه — دعاء الكرب",1);
        add(sorrow,"اللهم إني عبدك، ابن عبدك، ابن أمتك، ناصيتي بيدك، ماضٍ فيّ حكمك، عدل فيّ قضاؤك، أسألك بكل اسم هو لك، سميت به نفسك، أو أنزلته في كتابك، أو علمته أحدًا من خلقك، أو استأثرت به في علم الغيب عندك، أن تجعل القرآن ربيع قلبي، ونور صدري، وجلاء حزني، وذهاب همي.","رواه أحمد، وصححه الألباني",1);
        add(sorrow,"اللهم إني أعوذ بك من الهم والحزن، والعجز والكسل، والبخل والجبن، وضلع الدين وغلبة الرجال.","رواه البخاري",1);
        add(sorrow,"اللهم رحمتك أرجو، فلا تكلني إلى نفسي طرفة عين، وأصلح لي شأني كله، لا إله إلا أنت.","رواه أبو داود، وحسّنه الألباني",1);
        add(sorrow,"لا حول ولا قوة إلا بالله.","متفق عليه — كنز من كنوز الجنة",1);
        add(travel,"الله أكبر، الله أكبر، الله أكبر، سبحان الذي سخّر لنا هذا وما كنا له مقرنين، وإنا إلى ربنا لمنقلبون. اللهم إنا نسألك في سفرنا هذا البر والتقوى، ومن العمل ما ترضى. اللهم هوّن علينا سفرنا هذا واطوِ عنا بعده. اللهم أنت الصاحب في السفر، والخليفة في الأهل. اللهم إني أعوذ بك من وعثاء السفر، وكآبة المنظر، وسوء المنقلب في المال والأهل.","رواه مسلم — يقوله عند الركوب",1);
        add(travel,"آيبون، تائبون، عابدون، لربنا حامدون.","رواه مسلم — يقوله عند الرجوع من السفر",1);
        add(travel,"كان إذا صعد مكانًا كبّر، وإذا هبط سبّح.","رواه أبو داود، وصححه الألباني — التكبير عند الصعود والتسبيح عند الهبوط",1);
        add(travel,"أعوذ بكلمات الله التامات من شر ما خلق.","رواه مسلم — من نزل منزلًا فقالها لم يضره شيء حتى يرتحل",1);
        add(istikhara,"اللهم إني أستخيرك بعلمك، وأستقدرك بقدرتك، وأسألك من فضلك العظيم، فإنك تقدر ولا أقدر، وتعلم ولا أعلم، وأنت علام الغيوب. اللهم إن كنت تعلم أن هذا الأمر خير لي في ديني ومعاشي وعاقبة أمري، فاقدره لي ويسّره لي ثم بارك لي فيه، وإن كنت تعلم أن هذا الأمر شر لي في ديني ومعاشي وعاقبة أمري، فاصرفه عني واصرفني عنه، واقدر لي الخير حيث كان ثم رضّني به.","رواه البخاري — يسمّي حاجته عند الدعاء، ويصلي ركعتين قبلها",1);
    }
    private void applyRemoteAzkar(){
        // Rebuild from bundled content plus the latest published snapshot.
        // This removes remotely unpublished/deleted items and applies edits/count changes.
        String previous=currentCategory;
        items.clear();
        items.addAll(localItems);
        JSONArray remote=RemoteContentRepository.cached(this,"azkar");
        for(int i=0;i<remote.length();i++){
            JSONObject row=remote.optJSONObject(i);if(row==null)continue;
            String category=row.optString("category","").trim();
            String text=row.optString("text","").trim();
            String source=row.optString("source","").trim();
            int count=row.optInt("count",1);
            if(category.isEmpty()||text.isEmpty()||count<1)continue;
            if(source.isEmpty())source="لم يُذكر المصدر في بيانات الذكر";
            boolean exists=false;
            for(Zikr item:items){
                if(item.category.equals(category)&&item.text.equals(text)&&item.source.equals(source)){
                    item.count=count;
                    exists=true;break;
                }
            }
            if(!exists)items.add(new Zikr(category,text,source,count));
        }
        ArrayList<String> categories=new ArrayList<>();
        for(Zikr z:items)if(!categories.contains(z.category))categories.add(z.category);
        if(categories.isEmpty())return;
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,categories);
        categorySpinner.setAdapter(adapter);
        int selected=categories.indexOf(previous);
        categorySpinner.setSelection(selected>=0?selected:0);
        currentCategory=categories.get(selected>=0?selected:0);
        filter();
    }
    private void build(){
        ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);
        root.setPadding(Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,26));root.setBackgroundColor(AppThemeColors.bg(this));scroll.addView(root);
        TextView title=label("مكتبة الأذكار",24,AppThemeColors.text(this),true);root.addView(title);
        TextView intro=label("أذكار مأثورة مرتبة حسب الوقت والحال، مع المصدر والعدد الوارد.",13,AppThemeColors.muted(this),false);
        intro.setPadding(0,dp(8),0,dp(12));root.addView(intro);
        categorySpinner=new Spinner(this);
        String[] categories={"أذكار الصباح","أذكار المساء","أذكار الاستيقاظ","أذكار النوم","أذكار بعد الصلاة","أذكار الهم والحزن","دعاء السفر","دعاء الاستخارة"};
        categorySpinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,categories));root.addView(categorySpinner);
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);card.setGravity(Gravity.CENTER);
        card.setPadding(Ui.dp(this,18),Ui.dp(this,24),Ui.dp(this,18),Ui.dp(this,20));card.setBackground(Ui.card(this));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(14);root.addView(card,cp);
        zikrText=label("",20,AppThemeColors.text(this),true);zikrText.setPadding(0,dp(8),0,dp(18));card.addView(zikrText);
        sourceText=label("",12,AppThemeColors.muted(this),false);card.addView(sourceText);
        countText=label("",16,AppThemeColors.primary(this),true);countText.setPadding(0,dp(18),0,dp(8));card.addView(countText);
        Button count=new Button(this);count.setText("تسبيح / تم");count.setAllCaps(false);count.setTextColor(Color.WHITE);count.setTextSize(15);
        count.setBackground(Ui.round(this,Ui.primary(this),14));card.addView(count,new LinearLayout.LayoutParams(-1,Ui.dp(this,50)));
        Button reset=new Button(this);reset.setText("إعادة الذكر");reset.setAllCaps(false);reset.setTextColor(Ui.primary(this));reset.setTextSize(14);
        reset.setBackground(Ui.card(this));LinearLayout.LayoutParams resetLp=new LinearLayout.LayoutParams(-1,Ui.dp(this,46));resetLp.topMargin=Ui.dp(this,8);card.addView(reset,resetLp);
        LinearLayout nav=new LinearLayout(this);nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        Button prev=new Button(this),next=new Button(this);
        prev.setText("السابق");next.setText("التالي");
        prev.setAllCaps(false);next.setAllCaps(false);prev.setTextColor(Ui.primary(this));next.setTextColor(Ui.primary(this));
        prev.setTextSize(14);next.setTextSize(14);prev.setBackground(Ui.card(this));next.setBackground(Ui.card(this));
        LinearLayout.LayoutParams navLp=new LinearLayout.LayoutParams(0,Ui.dp(this,46),1);navLp.setMarginEnd(Ui.dp(this,8));
        nav.addView(prev,navLp);nav.addView(next,new LinearLayout.LayoutParams(0,Ui.dp(this,46),1));
        LinearLayout.LayoutParams navWrap=new LinearLayout.LayoutParams(-1,-2);navWrap.topMargin=Ui.dp(this,10);root.addView(nav,navWrap);
        positionText=label("",12,AppThemeColors.muted(this),false);root.addView(positionText);
        TextView note=label("تنبيه: تختلف أعداد بعض الأذكار باختلاف الروايات؛ التزمنا بالعدد المشهور في المصدر المذكور، وما لم يثبت له عدد محدد نُبّه عليه.",11,AppThemeColors.muted(this),false);note.setPadding(0,dp(14),0,0);root.addView(note);
        categorySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){} public void onItemSelected(AdapterView<?> p,View v,int pos,long id){Object selected=p.getItemAtPosition(pos);if(selected!=null){currentCategory=selected.toString();filter();}}});
        count.setOnClickListener(v->{if(remaining>0){remaining--;render();}if(remaining==0&&index<shown.size()-1){index++;remaining=shown.get(index).count;render();}});
        reset.setOnClickListener(v->{if(!shown.isEmpty()){remaining=shown.get(index).count;render();}});
        prev.setOnClickListener(v->{if(index>0){index--;remaining=shown.get(index).count;render();}});
        next.setOnClickListener(v->{if(index<shown.size()-1){index++;remaining=shown.get(index).count;render();}});
        setContentView(AppTabs.wrap(this,scroll,"azkar"));
    }
    private void filter(){shown.clear();for(Zikr z:items)if(z.category.equals(currentCategory))shown.add(z);index=0;remaining=shown.isEmpty()?0:shown.get(0).count;render();}
    private void render(){
        if(shown.isEmpty())return;Zikr z=shown.get(index);zikrText.setText(z.text);sourceText.setText("المصدر: "+z.source);
        countText.setText("المتبقي: "+remaining+" من "+z.count);positionText.setText("الذكر "+(index+1)+" من "+shown.size());
    }
}
