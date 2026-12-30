package tv.simba.remote;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.hardware.ConsumerIrManager;
import android.os.*;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
  static final String[] N={"Marche","Source","Muet","Menu","▲","Retour","◀","OK","▶","Vol +","▼","Chaîne +","Vol −","","Chaîne −"};
  // Profils : LG, Samsung, Toshiba (-1 = touche inconnue)
  static final int[] AD={0xFB04,0x0707,0xBF40};
  static final int[][] T={
    {8,11,9,67,64,40,7,68,6,2,65,0,3,-1,1},
    {2,1,15,26,96,88,101,104,98,7,97,18,11,-1,16},
    {18,15,16,-1,-1,-1,-1,-1,-1,26,-1,27,30,-1,31}};
  static final int[] P={0x12,0x0A,0x08,0x02,0x0D,0x01,0x00,0x1C,0x45,0x15};
  ConsumerIrManager ir; SharedPreferences sp; TextView info;
  Handler h=new Handler(); int target=-1, i=-1; boolean run;
  Runnable loop=new Runnable(){ public void run(){ if(run){ step(1); h.postDelayed(this,700); } } };

  public void onCreate(Bundle b){
    super.onCreate(b);
    ir=(ConsumerIrManager)getSystemService(CONSUMER_IR_SERVICE);
    sp=getPreferences(0);
    LinearLayout root=new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setPadding(24,48,24,24);
    info=new TextView(this); info.setTextColor(-1); info.setTextSize(16); info.setMinLines(3);
    info.setText("Appuie longuement sur Marche pour trouver ta TV.");
    root.addView(info);
    LinearLayout row=null;
    for(int k=0;k<15;k++){
      if(k%3==0) row=row(root);
      final int key=k;
      Button x=button(row,N[k],k==0?0xFFC96F12:0xFF2A3B59);
      if(k==13){ x.setVisibility(View.INVISIBLE); continue; }
      x.setOnClickListener(v->{ stop(); target=-1; info.setText(N[key]); send(sp.getInt("a",AD[0]), sp.getInt("k"+key,T[0][key])); });
      x.setOnLongClickListener(v->{ stop(); target=key; i=-1; info.setText("Réglage de « "+N[key]+" » : touche Auto ou Suivant, puis Valider quand la TV réagit."); return true; });
    }
    row=row(root);
    button(row,"Précédent",0xFF44506A).setOnClickListener(v->{ stop(); step(-1); });
    button(row,"Auto / Stop",0xFF44506A).setOnClickListener(v->{
      if(run) stop(); else if(target>=0){ run=true; loop.run(); } });
    button(row,"Suivant",0xFF44506A).setOnClickListener(v->{ stop(); step(1); });
    button(row(root),"Valider ce code",0xFF23794A).setOnClickListener(v->save());
    ScrollView s=new ScrollView(this); s.setBackgroundColor(0xFF101828); s.addView(root);
    setContentView(s);
  }
  LinearLayout row(LinearLayout root){ LinearLayout r=new LinearLayout(this); root.addView(r); return r; }
  Button button(LinearLayout row,String text,int color){
    Button x=new Button(this); x.setText(text); x.setTextColor(-1); x.setAllCaps(false);
    GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(36); x.setBackground(g);
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,150,1); p.setMargins(8,8,8,8);
    row.addView(x,p); return x;
  }
  int[] candidate(int n){
    if(target!=0) return new int[]{sp.getInt("a",AD[0]),n};
    if(n<3) return new int[]{AD[n],T[n][0]};
    if(n==3) return new int[]{0xBF00,0x0D};
    int j=n-4, a=j%256;
    return new int[]{a|((255-a)<<8),P[j/256]};
  }
  void step(int d){
    if(target<0) return;
    int max=target==0?4+P.length*256:256;
    i=Math.max(0,Math.min(max-1,i+d));
    if(i==max-1) run=false;
    int[] c=candidate(i);
    info.setText("« "+N[target]+" » : essai "+(i+1)+"/"+max);
    send(c[0],c[1]);
  }
  void save(){
    stop();
    if(target<0||i<0) return;
    int[] c=candidate(i);
    SharedPreferences.Editor e=sp.edit();
    if(target==0){
      int m=-1;
      for(int p=0;p<3;p++) if(AD[p]==c[0]&&T[p][0]==c[1]) m=p;
      e.clear().putInt("a",c[0]);
      for(int k=0;k<15;k++) e.putInt("k"+k, m>=0?T[m][k]:(k==0?c[1]:-1));
    } else e.putInt("k"+target,c[1]);
    e.apply();
    info.setText("« "+N[target]+" » enregistré. Appuie longuement sur une autre touche pour la régler.");
    target=-1;
  }
  void send(int a,int cmd){
    if(ir==null||!ir.hasIrEmitter()){ info.setText("Aucun émetteur infrarouge détecté."); return; }
    if(cmd<0){ info.setText("Touche non réglée : appuie longuement dessus."); return; }
    int[] s=new int[67];
    s[0]=a==0x0707?4500:9000; s[1]=4500;
    int v=a|(cmd<<16)|((~cmd&255)<<24);
    for(int n=0;n<32;n++){ s[2+2*n]=560; s[3+2*n]=((v>>>n)&1)!=0?1690:560; }
    s[66]=560;
    ir.transmit(38000,s);
  }
  void stop(){ run=false; h.removeCallbacks(loop); }
  protected void onPause(){ super.onPause(); stop(); }
}
