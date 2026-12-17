package com.hg.rocketislandfree.fantasy;

import android.graphics.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.*;
import android.util.Base64;
import java.io.*;
import java.util.*;
import static com.hg.rocketislandfree.fantasy.Board.*;

final class FlightDeck extends View {
    static final String[] ID={"puerto","caldera","hielo","congreso"};
    static final String[] SCENES={"bilbao","palma","ordesa","congreso"};
    static final String[] CITY={"Bilbao","La Palma","Ordesa","Madrid"};
    static final String[] MODE={"Campaña","Cuenta atrás","Planificación","Práctica","Reto diario","Laboratorio"};
    static final String[] MEDALS={"Conserva una ruta entre los talleres de las dos orillas.",
        "Lanza desde una de las dos casillas centrales.",
        "Eleva tres casillas de la fila central en un solo turno.",
        "Lanza tres leones o más a la vez."};
    static final int HOME=0,MAPS=1,MODES=2,PAPER=3,TALK=4,PLAY=5,PAUSE=6,RESULT=7,HELP=8,MOON=9,SETTINGS=10,LANDING=11;
    static final int GOLD=0xffffcf79,WHITE=0xffffefd2,INK=0xff392117,MINT=0xff92f3ce;
    static final Typeface BOLD=Typeface.create("serif",Typeface.BOLD),BODY=Typeface.create("sans-serif",0);
    final StoryActivity app;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final HashMap<String,Bitmap> art=new HashMap<>();
    final ArrayList<RectF> buttons=new ArrayList<>();
    final ArrayList<Runnable> actions=new ArrayList<>();
    final Path shape=new Path();
    final Shader[][] tilePaint=new Shader[4][6];
    Canvas c;
    int page=HOME,map,mode,index,origin=HOME,selection,possible,pressed=-1;
    Board b;
    float scale,W,cx,tx,ty,step,top;
    long now,start,last,move=-5000,messageEnd;
    String message="";
    boolean ignored,freeColony;
    FlightDeck(StoryActivity app){
        super(app);this.app=app;setFocusable(true);
        setKeepScreenOn(true);
        start=SystemClock.uptimeMillis();
    }
    void save(Bundle s){
        s.putIntArray("nav",new int[]{page,map,mode,index,origin});
        s.putSerializable("board",b);s.putBoolean("freeColony",freeColony);
    }
    void restore(Bundle s){
        int[] a=s.getIntArray("nav");if(a==null)return;
        map=a[1];mode=a[2];index=a[3];origin=a[4];
        b=(Board)s.getSerializable("board");freeColony=s.getBoolean("freeColony");
        if(b!=null)possible=b.possible();
        go(a[0]==PLAY?PAUSE:a[0]);
    }
    String prop(String key){return app.data.getProperty(key,"");}
    String name(int i){return prop(ID[i]+".name");}
    int done(){return app.prefs.getInt("cleared",0);}
    int day(){return Integer.parseInt(new java.text.SimpleDateFormat("yyyyMMdd",Locale.ROOT).format(new Date()));}
    String key(){return mode+"."+map+(mode==DAILY?"."+(b!=null&&b.mode==DAILY?b.seed:day()):"");}
    int record(){return app.prefs.getInt("best."+key(),0);}
    String shipments(int zone,boolean free){return "cargo."+(free?"libre.":"story.")+zone;}
    int cargo(int zone,boolean free){return app.prefs.getInt(shipments(zone,free),0);}
    void checkpoint(){checkpoint(0);}
    void checkpoint(int delivered){
        if(b==null)return;
        android.content.SharedPreferences.Editor edit=app.prefs.edit();
        if(delivered>0)edit.putInt(shipments(map,mode!=STORY),cargo(map,mode!=STORY)+delivered);
        edit.putInt("best."+key(),Math.max(record(),b.points));
        if(b.won||b.lost||mode==LAB){
            edit.remove("run."+key());
            if(b.won){
                edit.putInt("cleared",Math.max(done(),map+1));
                if(b.medal())edit.putBoolean("medal."+map,true);
            }
        }else try{
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(ObjectOutputStream stream=new ObjectOutputStream(out)){stream.writeObject(b);}
            edit.putString("run."+key(),Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP));
        }catch(IOException ex){throw new IllegalStateException(ex);}
        edit.apply();
    }
    boolean resumeRun(){
        String encoded=app.prefs.getString("run."+key(),"");
        if(encoded.isEmpty())return false;
        try(ObjectInputStream stream=new ObjectInputStream(new ByteArrayInputStream(Base64.decode(encoded,Base64.DEFAULT)))){
            Board saved=(Board)stream.readObject();
            if(saved.map!=map||saved.mode!=mode||mode==DAILY&&saved.seed!=day())return false;
            b=saved;possible=b.possible();move=-5000;go(PAUSE);return true;
        }catch(Exception ex){return false;}
    }
    void go(int to){
        page=to;start=last=SystemClock.uptimeMillis();selection=0;pressed=-1;
        messageEnd=0;buttons.clear();actions.clear();
        app.music();invalidate();
    }
    void pause(){
        if(page==PLAY){
            checkpoint();
            go(b.won||b.lost?(b.ships>0?LANDING:RESULT):PAUSE);
        }
    }
    void back(){
        if(page==HOME){app.finish();return;}
        if(page==LANDING){go(RESULT);return;}
        if(page==PLAY){pause();return;}
        if(page==PAUSE){go(PLAY);return;}
        if(page==HELP||page==SETTINGS||page==MOON){go(origin);return;}
        if(page==TALK||page==PAPER){
            if(index>1){index--;go(page);return;}
            if(page==TALK){index=pages();go(PAPER);return;}
        }
        if(page==RESULT||page==TALK||page==PAPER){leave();return;}
        if(page==MAPS&&mode!=STORY)go(MODES);
        else go(HOME);
    }
    void leave(){b=null;go(mode==DAILY?MODES:MAPS);}
    void begin(){
        int seed=mode==DAILY?day():mode==STORY?1492+map:(int)System.nanoTime();
        b=new Board(map,mode,seed,prop(ID[map]+".map"),Integer.parseInt(prop("action.startSeconds")));
        possible=b.possible();move=-5000;checkpoint();go(PLAY);
    }
    void choose(int i){
        map=i;b=null;
        if(resumeRun())return;
        if(mode!=STORY){begin();return;}
        index=1;go(PAPER);
    }
    int pages(){return map==0||map==3?4:1;}
    String prefix(){return map==0?"":map==3?"pleno.":ID[map]+".";}
    void info(int to){origin=page;freeColony=false;go(to);}
    Bitmap image(String id){
        Bitmap img=art.get(id);
        if(img==null){
            try(InputStream stream=app.getAssets().open(id+".png")){
                img=BitmapFactory.decodeStream(stream);art.put(id,img);
            }catch(IOException ex){throw new IllegalStateException(id,ex);}
        }
        return img;
    }
    void picture(String id,float x,float y,float w,float h,boolean fill){
        Bitmap bm=image(id);
        float k=fill?Math.max(w/bm.getWidth(),h/bm.getHeight()):Math.min(w/bm.getWidth(),h/bm.getHeight());
        float dx=k*bm.getWidth()/2,dy=k*bm.getHeight()/2;
        p.setColor(Color.WHITE);
        c.drawBitmap(bm,null,new RectF(x-dx,y-dy,x+dx,y+dy),p);
    }
    void pic(String id,float x,float y,float w,float h){picture(id,x,y,w,h,false);}
    void box(float x,float y,float w,float h,float r,int color){
        p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,p);
    }
    void disc(float x,float y,float r,int col){p.setColor(col);c.drawCircle(x,y,r,p);}
    void line(float x,float y,float a,float d,float width,int col){
        p.setStrokeWidth(width);p.setColor(col);c.drawLine(x,y,a,d,p);
    }
    void grad(float x,float y,float w,float h,float r,int a,int d){
        p.setShader(new LinearGradient(x,y,x,y+h,a,d,Shader.TileMode.CLAMP));
        box(x,y,w,h,r,0xffffffff);p.setShader(null);
    }
    void panel(float x,float y,float w,float h){
        box(x,y+5,w,h,17,0x64000000);
        grad(x,y,w,h,16,0xffffda8b,0xff945729);
        grad(x+2,y+2,w-4,h-4,14,0xff37271f,0xff1d1615);
        for(float dx:new float[]{11,w-11})for(float dy:new float[]{11,h-11}){
            disc(x+dx,y+dy,3,0xff9f6734);disc(x+dx-.6f,y+dy-1,1.5f,GOLD);
        }
    }
    void label(String s,float x,float y,float size,float width,int color,boolean bold){
        p.setTypeface(bold?BOLD:BODY);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);
        float length=p.measureText(s);
        if(length>width)p.setTextSize(size*width/length);
        p.setColor(color);c.drawText(s,x,y-(p.ascent()+p.descent())*.5f,p);
    }
    void words(String s,float x,float y,float w,float h,float size,int color){
        p.setTypeface(BODY);p.setTextAlign(Paint.Align.LEFT);p.setColor(color);
        ArrayList<String> lines=new ArrayList<>();
        do{
            lines.clear();p.setTextSize(size);
            String current="";
            for(String word:s.split(" ")){
                String next=current.isEmpty()?word:current+" "+word;
                if(p.measureText(next)>w){lines.add(current);current=word;}else current=next;
            }
            lines.add(current);
            if(lines.size()*size*1.29f<=h)break;
            size-=.5f;
        }while(size>10);
        float first=y+(h-lines.size()*size*1.29f)/2+size;
        for(String row:lines){c.drawText(row,x,first,p);first+=size*1.29f;}
    }
    void button(String text,float x,float y,float w,float h,boolean hot,Runnable action){
        boolean down=buttons.size()==pressed;
        buttons.add(new RectF(x-w/2,y-h/2,x+w/2,y+h/2));actions.add(action);
        int color=action==null?0xff796b5e:hot?0xfff8cc79:0xffc28a4c;
        box(x-w/2,y-h/2+3,w,h,11,0x89000000);
        box(x-w/2,y-h/2,w,h,10,color);
        grad(x-w/2+2,y-h/2+2,w-4,h-4,8,down?0xff98623c:hot?0xff26776d:0xff62432b,hot?0xff103f40:0xff36231b);
        label(text,x,y,Math.min(23,h*.42f),w-19,action==null?0xffbdaf9f:WHITE,true);
    }
    void background(){
        picture("reyes",cx,270,W,540,true);
        if(page!=HOME)c.drawColor(0x9a130f0a);
    }
    void home(){
        float x=W*.734f,w=Math.min(W*.46f,516);
        pic("titulo-fantasy-spain",x,114,w,195);
        button("Campaña",x,260,307,64,true,()->{mode=STORY;go(MAPS);});
        button("Juego libre",x,337,307,61,false,()->go(MODES));
        button("Colonia lunar",x,411,307,61,false,()->info(MOON));
        button("Guía",x-81,480,145,49,false,()->info(HELP));
        button("Ajustes",x+81,480,145,49,false,()->info(SETTINGS));
        box(21,463,Math.min(W*.44f,390),50,9,0xcf211815);
        label("Isabel de Castilla   ·   Fernando de Aragón",21+Math.min(W*.44f,390)/2,488,18,Math.min(W*.44f,390)-20,GOLD,true);
    }
    void maps(){
        float w=Math.min(W-50,910),x=cx-w*.25f;
        panel(cx-w/2,24,w,492);
        label(mode==STORY?"La ruta de la Gaceta":MODE[mode],cx,69,34,w-60,GOLD,true);
        label(mode==STORY?done()+" de 4 focos aislados   /   "+(done()>=3?"Portal abierto a 2026":"Expedición de 1492"):"Elige un tablero para empezar o retomar tu partida",cx,114,19,w-50,WHITE,false);
        for(int i=0;i<4;i++){
            int n=i;float a=x+i%2*w/2,y=212+i/2*155;
            boolean lock=mode==STORY&&i>done();
            boolean hot=mode==STORY&&i==Math.min(done(),3);
            float dw=w/2-36;
            String k=mode+"."+i;
            boolean saved=app.prefs.contains("run."+k);
            boolean down=buttons.size()==pressed;
            buttons.add(new RectF(a-dw/2,y-65,a+dw/2,y+65));
            actions.add(lock?null:()->choose(n));
            box(a-dw/2,y-65,dw,130,12,hot?GOLD:0xff926744);
            c.save();c.clipRect(a-dw/2+3,y-62,a+dw/2-3,y+62);
            grad(a-dw/2,y-65,dw,130,0,0xff395159,0xff111c21);
            picture(SCENES[i],a,y,dw,130,true);
            grad(a-dw/2,y-65,dw,130,0,0x36120800,0xf5100d0b);
            if(lock)c.drawColor(0x77090604);
            if(down)c.drawColor(0x55ffdb8d);
            c.restore();
            label(name(i),a,y+1,24,dw-24,WHITE,true);
            label(lock?"Bloqueado":saved?"Continuar partida":mode==STORY?(i<done()?(app.prefs.getBoolean("medal."+i,false)?"Medalla de oro":"Completado"):"Misión  ·  "+(3+i)+" envíos"):"Récord  ·  "+app.prefs.getInt("best."+k,0),a,y+37,18,dw-24,lock?WHITE:GOLD,false);
        }
        button("Volver",cx,472,196,51,false,this::back);
    }
    void modes(){
        panel(cx-330,16,660,508);
        label("Juego libre",cx,58,32,570,GOLD,true);
        String[] desc={"","Tiempo extra por lanzamiento","Sin reloj, con vórtice","Sin reloj ni desastres","Misma partida durante todo el día","Provoca los desastres a voluntad"};
        for(int i=1;i<=5;i++){
            int n=i;float y=122+(i-1)*73;
            button(MODE[i],cx-166,y,260,59,i==4,()->{mode=n;b=null;if(n==DAILY)choose(day()%4);else go(MAPS);});
            words(desc[i],cx-12,y-30,302,60,19,WHITE);
        }
        button("Volver",cx,479,190,53,false,this::back);
    }
    void scenery(){
        if(map==3){
            p.setColor(Color.WHITE);c.drawBitmap(image("congreso"),null,new RectF(0,0,W,540),p);c.drawColor(0x410a0500);
            if(page==PLAY&&app.prefs.getBoolean("motion",true)){
                for(int j=0;j<5;j++){
                    float y=70+j*92;
                    int alpha=(int)(43+34*Math.sin(now*.002+j));
                    disc(28,y,19,Color.argb(alpha,255,200,94));disc(28,y,3,GOLD);
                }
            }
            return;
        }
        p.setColor(Color.WHITE);
        c.drawBitmap(image(SCENES[map]),null,new RectF(0,0,W,540),p);
        c.drawColor(page==PLAY?0x30111b22:0x65130c09);
        boolean moving=app.prefs.getBoolean("motion",true);float time=moving?now%300000/1400f:0;
        for(int i=0;i<94;i++){
            float y=180+i*73%360,x=(i*127)%((int)W)+8*(float)Math.sin(time+i);
            if(map==0)line(x,y,x+12+i%36,y,1.4f,0x35d2ffff);
            else if(map==1)disc(x,540-(i*87+time*(25+i%39))%540,1+i%3,i%3==0?0x88ffb448:0x68ff6940);
            else disc(x,(i*87+time*(20+i%35))%540,1+i%3,0x9fe5ffff);
        }
    }
    void story(){
        scenery();
        if(page==PAPER){
            float w=Math.min(W-64,896),left=cx-w/2;
            box(left,32,w,412,6,0xff78472c);
            grad(left+4,36,w-8,404,3,0xffffedc5,0xffdcb77d);
            label(prop("paper"),cx,84,38,w-60,INK,true);
            line(left+24,117,left+w-24,117,3,INK);
            label((map==3?"2026 ALTERNATIVO":"1492 ALTERNATIVO")+"     /     "+CITY[map].toUpperCase(Locale.ROOT)+"     /     "+index+" DE "+pages(),cx,140,17,w-52,INK,false);
            line(left+24,161,left+w-24,161,1,INK);
            label(prop(prefix()+"title."+index),cx,202,29,w-50,INK,true);
            String photo=map==3?(index==4?"leon":index==3?"retrato-vaina":"congreso"):
                map==0?(index==4?"invernadero":index==2?"retrato-musk":index==3?"retrato-epstein":"grabado"):ID[map];
            pic(photo,left+w*.226f,327,w*.385f,176);
            words(prop(prefix()+"text."+index),left+w*.441f,231,w*.52f,190,22,INK);
        }else{
            String[] line=prop(ID[map]+"."+index).split("\\|",3);
            float w=Math.min(W-60,940),left=cx-w/2;
            pic("retrato-"+line[0],left+w*.21f,274,w*.43f,465);
            panel(left+w*.395f,91,w*.605f,317);
            label("CONSEJO DE VUELO   /   "+CITY[map].toUpperCase(Locale.ROOT),left+w*.697f,139,17,w*.54f,GOLD,false);
            label(line[1]+":",left+w*.697f,193,28,w*.54f,WHITE,true);
            words(line[2],left+w*.435f,224,w*.52f,155,23,WHITE);
        }
        boolean end=page==TALK&&prop(ID[map]+"."+(index+1)).isEmpty();
        button("Anterior",cx-207,483,174,56,false,this::back);
        if(!end)button("Saltar al mapa",cx,483,212,56,false,this::begin);
        button(end?"Jugar":"Siguiente",cx+207,483,176,56,true,()->{
            if(end){begin();return;}
            if(page==PAPER&&index==pages()){index=1;go(TALK);}
            else{index++;go(page);}
        });
    }
    void moon(int count,float x,float y,float width){
        int n=Math.min(4,count);
        box(x-width/2,y-46,width,92,18,0xff141e2e);
        for(int j=0;j<28;j++)disc(x-width*.46f+(j*73)%(int)(width*.91f),y-38+j*7%55,j%4==0?1.5f:.8f,WHITE);
        c.save();c.clipRect(x-width/2+2,y-43,x+width/2-2,y+42);
        p.setColor(0xffc7b992);c.drawOval(x-width*.6f,y+4,x+width*.6f,y+112,p);
        for(int i=0;i<4;i++){
            float a=x+(i-1.5f)*width*.226f;
            disc(a,y+18,6,0xff8a8268);
            int district=page==RESULT&&b.won?i:map;
            if(i<n)pic(district==3?"pieza8":"zona"+(3*district+1),a,y-2,width*.219f,65);
        }
        c.restore();
    }
    void shadow(float x,float y,float width){
        p.setColor(0x760a1525);c.drawOval(x-width/2,y-6,x+width/2,y+7,p);
    }
    void colony(){
        boolean arrival=page==LANDING;
        boolean free=arrival?mode!=STORY:freeColony;
        boolean animate=app.prefs.getBoolean("motion",true);
        float elapsed=animate?(now-start)/1000f:10;
        // Anchor the lunar horizon at the same height on ultra-wide screens.
        p.setColor(Color.WHITE);
        c.drawBitmap(image("luna"),null,new RectF(0,0,W,540),p);
        int total=0;
        for(int i=0;i<4;i++)total+=cargo(i,free);
        float span=Math.min(W-68,1000),left=cx-span/2;
        label(arrival?"Mar de la Serenidad":"Colonia lunar",cx+35,47,36,W*.53f,GOLD,true);
        String subtitle=arrival?CITY[map]+"   /   "+b.ships+(b.ships==1?" envío en esta partida":" envíos en esta partida"):
            (free?"Juego libre":"Campaña")+"   /   "+total+(total==1?" envío":" envíos");
        label(subtitle,cx+35,93,22,W*.56f,WHITE,false);
        for(int i=0;i<4;i++){
            int count=cargo(i,free);
            float x=left+(i+.5f)*span/4,y=290;
            shadow(x,y,142);
            if(count>0||!free&&i<done()){
                float height=93+Math.min(5,count)*7;
                pic(i==3?"pieza8":"zona"+(3*i+1),x,y-height/2,150,height);
                int boxes=Math.min(5,count);
                for(int j=0;j<boxes;j++)pic("lunar2",x-56+j*28,y-7,30,30);
            }else{
                box(x-41,y-10,82,9,3,0xff695444);
                line(x-25,y-10,x-25,y-57,4,INK);
                box(x-25,y-56,37,21,3,0xffa87d45);
            }
            box(x-85,y+13,170,39,9,0xe7191a26);
            String rank=!free&&app.prefs.getBoolean("medal."+i,false)?"★ ":"";
            label(rank+CITY[i]+"   ·   "+count,x,y+32,18,151,rank.isEmpty()?WHITE:GOLD,true);
        }
        float gardener=left+span*.126f,bot=left+span*.83f;
        shadow(gardener,479,123);pic("lunar0",gardener,415,138,139);
        if(total>0){
            bot+=animate?18*(float)Math.sin(elapsed*1.25f):0;
            shadow(bot,467,120);pic("lunar1",bot,411,114,117);
        }
        if(arrival){
            int visible=Math.min(24,b.ships);
            int rows=(visible+7)/8,perRow=(visible+rows-1)/rows;
            float space=Math.min(69,span*.45f/perRow);
            for(int i=0;i<visible;i++){
                int row=i/perRow,across=Math.min(perRow,visible-row*perRow);
                float x=cx+space*(i%perRow-(across-1)/2f);
                float t=Math.max(0,1-(elapsed-i*.65f/visible)/1.15f);
                float base=rows==1?411:rows==2?373+row*55:365+row*36;
                float size=rows==1?Math.min(1.08f,space/60):rows==2?.74f:.5f;
                shadow(x,base+25*size,space*.8f*(1-t));
                craft(x,base-492*t*t,size,t>0);
            }
            button("Leer el parte",cx,494,252,58,true,()->go(RESULT));
        }else{
            labelOnDark(total==0?"A la espera del primer envío":"Cargas en cuarentena   ·   "+total,cx,394,span*.45f);
            button(free?"Ver campaña":"Ver juego libre",cx-108,485,203,56,false,()->{freeColony=!freeColony;invalidate();});
            button("Volver",cx+108,485,184,56,true,this::back);
        }
        if(animate)postInvalidateDelayed(elapsed<2?16:65);
    }
    void labelOnDark(String value,float x,float y,float width){
        box(x-width/2,y-22,width,44,11,0xdf162238);
        label(value,x,y,20,width-18,WHITE,true);
    }
    void details(){
        panel(cx-342,22,684,496);
        label(page==HELP?"Manual de vuelo":"Ajustes",cx,72,34,610,GOLD,true);
        if(page==HELP){
            String[] guide={"Toca una casilla para empezar. Después arrastra por tantas casillas vecinas del mismo nivel como indique el contador. Levanta el dedo para confirmar.",
                "Cada jugada sube un nivel, del 0 al 5. Al seleccionar un 5, despega el cohete. Cuando el grupo ya no cabe, vuelves a 1. En Campaña y Planificación el vórtice se lleva una casilla.",
                "El aviso rojo marca dónde caerá el próximo golpe. Los impactos bajan un nivel y la lava baja dos. Los grupos de tres o más dejan premios. Recoge el signo dorado al pasar por su casilla."};
            for(int i=0;i<3;i++){
                disc(cx-288,157+106*i,19,0xff826038);label(""+(i+1),cx-288,157+106*i,21,30,WHITE,true);
                words(guide[i],cx-252,106+106*i,546,100,20,WHITE);
            }
        }else{
            String[] keys={"music","effects","hint","motion"},names={"Música","Efectos","Ayuda de selección","Animaciones"};
            for(int i=0;i<4;i++){
                String key=keys[i];boolean on=app.prefs.getBoolean(key,true);
                button(names[i]+"   ·   "+(on?"Sí":"No"),cx,155+73*i,441,58,on,()->{
                    app.prefs.edit().putBoolean(key,!on).apply();app.music();invalidate();
                });
            }
        }
        button("Volver",cx,466,196,55,true,this::back);
    }
    void pauseMenu(){
        panel(cx-306,24,612,492);
        label(name(map),cx,80,31,555,GOLD,true);
        label(MODE[mode]+"   /   "+b.points+" puntos   /   "+b.ships+" envíos",cx,126,21,554,WHITE,false);
        if(mode==STORY)label("Oro  ·  "+MEDALS[map],cx,164,18,555,GOLD,false);
        button("Continuar",cx,215,379,54,true,()->go(PLAY));
        button("Guía",cx-99,281,180,59,false,()->info(HELP));
        button("Ajustes",cx+99,281,180,59,false,()->info(SETTINGS));
        button("Reiniciar partida",cx,348,379,59,false,()->new android.app.AlertDialog.Builder(app)
            .setMessage("¿Empezar de nuevo este tablero? Conservarás tus récords.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Reiniciar",(d,n)->begin()).show());
        if(mode!=STORY&&b.ships>0){
            button("Salir",cx-100,429,166,59,false,this::leave);
            button("Finalizar",cx+100,429,204,59,true,()->{
                b.lost=true;checkpoint();go(LANDING);
            });
        }else button(mode==LAB?"Salir del laboratorio":"Guardar y salir",cx,429,379,59,false,this::leave);
    }
    void result(){
        scenery();
        panel(cx-353,24,706,492);
        label(b.won?prop(ID[map]+".end"):b.timed()&&b.remaining==0?"Tiempo agotado":b.valid()==0?"La isla se ha hundido":"Fin de la expedición",cx,76,33,633,GOLD,true);
        label(b.points+" puntos   /   "+b.ships+" envíos   /   Récord "+record(),cx,128,21,630,WHITE,false);
        moon(b.won?done():Math.min(4,b.ships),cx,207,602);
        String copy=b.won?prop(ID[map]+".report"):mode==STORY?"Faltan "+(b.goal()-b.ships)+" envíos. Prepara varios cohetes juntos y reserva un grupo bajo para el siguiente turno.":"Tu mejor cadena duró "+b.bestCombo+" turnos. Las jugadas largas hacen aparecer premios en el tablero.";
        words(copy,cx-300,257,600,116,22,WHITE);
        if(mode==STORY)label(b.won&&b.medal()?"Medalla de oro   /   "+CITY[map]:"Oro  ·  "+MEDALS[map],cx,396,18,620,GOLD,true);
        button(mode==DAILY?"Modos":"Mapas",cx-208,456,158,58,false,this::leave);
        if(b.won)button("Repetir",cx-32,456,161,58,false,this::begin);
        button(!b.won?"Reintentar":map==3?"Colonia lunar":map==2?"Cruzar portal":"Continuar",cx+177,456,221,58,true,()->{
            if(!b.won)begin();
            else if(map<3)choose(map+1);
            else{b=null;origin=MAPS;freeColony=false;go(MOON);}
        });
    }
    static final int[][] TONES={
        {0xff206078,0xffd0a356,0xff588e5e,0xff297874,0xffab6137,0xff633740},
        {0xff453031,0xff9a7761,0xff847e4b,0xff763e3b,0xffb05128,0xff59283a},
        {0xff2a607b,0xffc7dae3,0xff73a39f,0xff5584a3,0xff636487,0xff523657},
        {0xff54434a,0xff996943,0xffa43f4a,0xff762136,0xff425477,0xff432035}};
    static int tint(int color,float k){
        return Color.rgb(Math.min(255,(int)(Color.red(color)*k)),Math.min(255,(int)(Color.green(color)*k)),Math.min(255,(int)(Color.blue(color)*k)));
    }
    void hex(float size,int color){
        shape.reset();shape.moveTo(0,-size);
        shape.lineTo(.866f*size,-size/2);shape.lineTo(.866f*size,size/2);
        shape.lineTo(0,size);shape.lineTo(-.866f*size,size/2);
        shape.lineTo(-.866f*size,-size/2);shape.close();
        p.setColor(color);c.drawPath(shape,p);
    }
    void craft(float x,float y,float factor,boolean firing){
        c.save();c.translate(x,y);c.scale(factor,factor);
        if(firing){
            float len=22+8*(float)Math.sin(now*.043);
            for(int i=-1;i<=1;i++){
                p.setColor(0xffed8130);c.drawOval(i*9-5,13,i*9+5,23+len,p);
                p.setColor(0xffffeb8f);c.drawOval(i*9-3,14,i*9+3,17+len,p);
            }
        }
        pic(map==3?"leon":"zona"+(3*map+2),0,-9,59,68);
        c.restore();
    }
    void building(int level){
        if(level==0){
            c.save();
            for(int i=-1;i<=1;i++){
                if(map==3)box(-18,10*i,36,4,2,0xffc59057);
                else if(map==1){
                    line(-20,11*i,-5,11*i-4,2,0xffff8745);
                    line(-5,11*i-4,14,11*i+5,2,0xffdd5028);
                }else if(map==2){
                    c.rotate(60);line(0,-19,0,19,3,WHITE);
                    line(0,-10,5,-15,2,WHITE);line(0,10,-5,15,2,WHITE);
                }
                else{
                    line(-20,10*i,-8,10*i-3,2,0x90dfffff);
                    line(-8,10*i-3,6,10*i+1,2,0x90dfffff);
                    line(6,10*i+1,19,10*i-2,2,0x90dfffff);
                }
            }
            c.restore();
        }else if(level==5) craft(0,-5,1,false);
        else{
            String id=map==3?"pieza"+(level+3):level>=3?"zona"+(map*3+level-3):"pieza"+(level-1);
            float h=level==1?42:level==2?51:60;
            pic(id,0,15-h/2,64,h);
        }
    }
    float px(int i){return tx+Board.X[i]*step/2;}
    float py(int i){return ty+Board.Y[i]*step*.8660254f;}
    void tile(int i,float t,int options){
        int bit=1<<i,level=b.tile[i],color=TONES[map][level];
        boolean selected=(selection&bit)!=0,impact=(b.lastImpact&bit)!=0&&t<1;
        float z=selected?6:0;
        if(t<1&&(b.lastRise&bit)!=0)z+=9*(float)Math.sin(t*Math.PI);
        float shift=impact?(1-t)*6*(float)Math.sin(t*35):0;
        c.save();c.translate(px(i)+shift,py(i)-z);c.scale(step/94,step/94);
        if((b.broken&bit)!=0){
            if((b.lastSink&bit)!=0&&t<1)c.scale(t,t);
            hex(50,0x99101721);
            for(int j=0;j<4;j++){
                p.setStyle(Paint.Style.STROKE);p.setColor(0x76539094);p.setStrokeWidth(3);
                float r=9+j*6;
                c.drawArc(-r,-r,r,r,((app.prefs.getBoolean("motion",true)?now/9:0)+j*37)%360,215,false,p);p.setStyle(Paint.Style.FILL);
            }
            c.restore();return;
        }
        c.translate(0,6);hex(53,0xff241a1a);c.translate(0,-6);
        boolean hint=app.prefs.getBoolean("hint",true)&&(options&bit)!=0;
        int edge=selected?0xffffffff:hint&&selection!=0?MINT:hint&&b.need>1?0xfff8db93:0xff986838;
        hex(53,edge);hex(selected||hint&&selection!=0?48:51,0xff45362c);
        if(tilePaint[map][level]==null)tilePaint[map][level]=new LinearGradient(0,-38,0,47,tint(color,1.32f),tint(color,.69f),Shader.TileMode.CLAMP);
        p.setShader(tilePaint[map][level]);
        hex(48,Color.WHITE);p.setShader(null);
        if(selected)hex(48,0x632eedc0);
        p.setColor(0x500d0806);c.drawOval(-26,4,26,18,p);
        building(level);
        disc(0,28,13,level==5?GOLD:0xffe6bc7e);disc(0,28,11,0xff29201e);
        label(""+level,0,27,17,20,WHITE,true);
        if(mode==STORY&&((map==0&&(i==2||i==23))||(map==1&&(i==11||i==12)))){
            disc(-24,17,7,INK);disc(-24,17,4,GOLD);
        }
        if((b.warning&bit)!=0){
            disc(26,-22,14,0xffffde95);disc(26,-22,12,0xffab2b22);
            label("!"+b.delay,26,-23,15,21,WHITE,true);
        }
        if((b.bonus&bit)!=0){
            disc(-26,-22,14,0xff79451b);disc(-26,-22,12,GOLD);
            label(new String[]{"","V","+","T","1"}[b.prize],-26,-22,19,22,INK,true);
        }
        if(impact){
            int red=Color.argb((int)(255*(1-t)),255,114,52);
            if(b.lastKind==3){
                for(int j=0;j<4;j++){
                    float y=35*(1-t);
                    line(0,0,9,y,5,0xff395d29);line(9,y,1,y+8,4,0xff729433);
                    disc(9,y,5,0xffb5cc47);c.rotate(90);
                }
            }else if(b.lastKind==2){
                for(int k=0;k<3;k++){
                    line(-30,-25,3,-8,4,INK);line(3,-8,-4,9,4,INK);
                    line(-4,9,8,41,4,INK);c.rotate(120);
                }
            }else if(b.lastKind==1){
                for(int j=0;j<5;j++) {
                    disc(0,-29,12*(1-t),red);
                    line(0,-30,0,-12,4,red);c.rotate(72);
                }
            }else{
                float d=Math.max(0,1-t*3);
                line(-95*d,-165*d,-46*d,-80*d,13,red);
                disc(-46*d,-80*d,14,INK);disc(-46*d,-80*d,10,red);
            }
            for(int j=0;j<10;j++){disc(0,-12-37*t,5*(1-t),red);c.rotate(36);}
        }
        c.restore();
    }
    void flight(float progress){
        if(progress>=1)return;
        for(int i=0;i<24;i++)if((b.lastLaunch&(1<<i))!=0){
            float x=px(i),y=py(i)-5,t=progress*progress;
            for(int j=0;j<10;j++){
                float u=progress-j*.043f;
                if(u>0)disc(x+(W-143-x)*u*u,y+(177-y)*u*u-Math.min(133,y*.42f)*4*u*(1-u),3+j*.9f,0x88ffda8b);
            }
            craft(x+(W-143-x)*t,y+(177-y)*t-Math.min(133,y*.42f)*4*progress*(1-progress),1-progress*.68f,true);
        }
    }
    void board(){
        float rail=Math.min(265,W*.288f),x=W-rail/2-14;
        tx=(W-rail-24)/2;ty=281;
        step=Math.min(98,(tx*2-18)/6);
        scenery();
        float age=now-move;
        boolean motion=app.prefs.getBoolean("motion",true);
        float t=motion?Math.min(1,age/380):1;
        float air=motion?Math.min(1,age/980):1;
        int candidates=selection==0?possible:Integer.bitCount(selection)<b.need?b.options(selection):0;
        for(int i=0;i<24;i++)tile(i,t,candidates);
        box(tx-175,6,350,40,13,0xe5231b19);
        label(name(map),tx,25,21,326,GOLD,true);
        panel(x-rail/2,10,rail,518);
        label(MODE[mode],x,43,22,rail-30,GOLD,true);
        long seconds=(b.remaining+999)/1000;
        String status=b.timed()?seconds/60+":"+(seconds%60<10?"0":"")+seconds%60:
            mode==STORY?b.turnsLeft()+" turnos":"Turno "+(b.turn+1);
        label(status,x,79,26,rail-32,b.timed()&&b.remaining<11000?0xffff8c67:WHITE,true);
        label(b.points+" puntos",x,111,19,rail-30,WHITE,false);
        int delivered=b.ships-(air<1?Integer.bitCount(b.lastLaunch):0);
        moon(Math.min(4,delivered),x,175,rail-28);
        label("Envíos   "+delivered+(mode==STORY?" / "+b.goal():""),x,241,20,rail-24,MINT,true);
        label(Integer.bitCount(selection)+" de "+b.need,x,288,39,rail-25,GOLD,true);
        String help=b.need==1?"Toca una casilla":"Une "+b.need+" del mismo nivel";
        if(selection!=0&&b.tile[first(selection)]==5)help="¡Listos para despegar!";
        if(now<messageEnd)help=message;
        label(help,x,331,18,rail-20,WHITE,false);
        if(mode==LAB){
            for(int i=0;i<3;i++){
                int k=i;float w=(rail-18)/3;
                button(new String[]{"Roca","Lava","Falla"}[i],x+(i-1)*w,387,w-3,49,false,()->{b.threaten(k);invalidate();});
            }
        }else{
            String warning=b.warning==0?"":new String[]{"Meteorito","Lava","Grieta","Raíces"}[b.kind]+" en "+b.delay;
            label(warning.isEmpty()?"Cadena   ×"+b.combo:warning,x,370,19,rail-22,b.warning==0?GOLD:0xffff9a79,true);
            label(b.bonus==0?(b.shield>0?"Escudo   ×"+b.shield:"Nivel 5  ·  Lanzamiento"):
                new String[]{"","V  ·  Repara o protege","+  ·  Eleva vecinas","T  ·  12 s extra","1  ·  Reinicia grupo"}[b.prize],x,406,17,rail-25,MINT,false);
        }
        button("Pausa",x,474,rail-36,61,false,this::pause);
        if(b.lastLaunch!=0)flight(air);
        if(b.turn==0&&mode==STORY&&selection==0){
            box(tx-211,493,422,40,9,0xf3221917);
            label("Oro  ·  "+MEDALS[map],tx,513,17,408,GOLD,true);
        }
    }
    void toast(String msg){message=msg;messageEnd=SystemClock.uptimeMillis()+1450;}
    void resolve(){
        int group=selection;selection=0;
        if(!b.play(group)){toast("Completa el grupo");return;}
        move=SystemClock.uptimeMillis();
        possible=b.possible();
        app.sound(b.lastLaunch!=0?2:b.lastImpact!=0?3:1);
        if(b.reset)toast(b.lastSink!=0?"Vórtice · vuelves a 1":"Vuelves a 1");
        else if(b.lastBonus!=0)toast(new String[]{"","Escudo activado","Elevación","Tiempo extra","Grupo libre"}[b.lastBonus]);
        else if(b.lastLaunch!=0)toast("¡Rumbo a la Luna!");
        else messageEnd=0;
        checkpoint(Integer.bitCount(b.lastLaunch));
    }
    boolean busy(){return b.won||b.lost||b.lastLaunch!=0&&SystemClock.uptimeMillis()-move<980&&app.prefs.getBoolean("motion",true);}
    float previousX,previousY;
    void stroke(float x,float y){
        float dx=x-previousX,dy=y-previousY;
        int n=Math.max(1,(int)Math.ceil(Math.hypot(dx,dy)/(step*.32f)));
        for(int i=1;i<=n;i++)sample(previousX+dx*i/n,previousY+dy*i/n);
        previousX=x;previousY=y;
    }
    void sample(float x,float y){
        if(Integer.bitCount(selection)>=b.need)return;
        for(int i=0;i<24;i++){
            float dx=x-px(i),dy=y-py(i);
            if(dx*dx+dy*dy>step*step*.235f)continue;
            int bit=1<<i;
            if((selection&bit)!=0)return;
            if(((selection==0?possible:b.options(selection))&bit)!=0){
                selection|=bit;messageEnd=0;app.sound(0);
            }else if(selection==0)toast("Busca un grupo de "+b.need);
            return;
        }
    }
    int hit(float x,float y){
        for(int i=0;i<buttons.size();i++)if(buttons.get(i).contains(x,y)&&actions.get(i)!=null)return i;
        return -1;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(scale==0)return true;
        float x=(e.getX()-offset)/scale,y=(e.getY()-top)/scale;
        int event=e.getActionMasked();
        if(event==MotionEvent.ACTION_CANCEL||event==MotionEvent.ACTION_POINTER_DOWN){
            ignored=true;pressed=-1;selection=0;invalidate();return true;
        }
        if(event==MotionEvent.ACTION_DOWN){
            ignored=false;pressed=hit(x,y);selection=0;previousX=x;previousY=y;
            if(pressed<0&&page==PLAY&&busy())ignored=true;
        }
        if(ignored)return true;
        if(pressed>=0){
            if(event==MotionEvent.ACTION_UP){
                int n=pressed;pressed=-1;
                if(n==hit(x,y)){app.sound(0);actions.get(n).run();}
            }
        }else if(page==PLAY&&!busy()){
            for(int i=0;i<e.getHistorySize();i++)stroke((e.getHistoricalX(i)-offset)/scale,(e.getHistoricalY(i)-top)/scale);
            stroke(x,y);
            if(event==MotionEvent.ACTION_UP&&selection!=0)resolve();
        }
        invalidate();return true;
    }
    float offset;
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        c=canvas;now=SystemClock.uptimeMillis();
        if(page==PLAY){
            if(b.timed()&&!busy()){
                b.remaining=Math.max(0,b.remaining-(now-last));
                if(b.remaining==0){b.lost=true;move=now;checkpoint();}
            }
            if((b.won||b.lost)&&now-move>1150){go(b.ships>0?LANDING:RESULT);return;}
        }
        last=now;
        int inset=0;
        if(android.os.Build.VERSION.SDK_INT>=28&&getRootWindowInsets()!=null&&getRootWindowInsets().getDisplayCutout()!=null){
            DisplayCutout cut=getRootWindowInsets().getDisplayCutout();
            inset=Math.max(cut.getSafeInsetLeft(),cut.getSafeInsetRight());
        }
        scale=Math.min((getWidth()-2*inset)/800f,getHeight()/540f);
        W=Math.min(1290,(getWidth()-2*inset)/scale);cx=W/2;
        offset=(getWidth()-W*scale)/2;top=(getHeight()-540*scale)/2;
        c.drawColor(0xff171315);c.save();c.translate(offset,top);c.scale(scale,scale);c.clipRect(0,0,W,540);
        buttons.clear();actions.clear();
        if(page!=PLAY&&page!=TALK&&page!=PAPER&&page!=RESULT&&page!=MOON&&page!=LANDING)background();
        switch(page){
            case HOME:home();break;
            case MAPS:maps();break;
            case MODES:modes();break;
            case TALK:case PAPER:story();break;
            case PLAY:board();break;
            case PAUSE:pauseMenu();break;
            case RESULT:result();break;
            case MOON:case LANDING:colony();break;
            default:details();
        }
        if(now-start<170&&app.prefs.getBoolean("motion",true)){
            c.drawColor(Color.argb((int)(135*(170-now+start)/170),23,18,14));
            postInvalidateOnAnimation();
        }
        c.restore();
        if(page==PLAY)postInvalidateDelayed(now-move<1100?16:50);
    }
}
