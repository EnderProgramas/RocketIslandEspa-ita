package com.hg.rocketislandfree.fantasy;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.content.SharedPreferences;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Bundle;
import android.view.View;
import java.io.*;
import java.util.Properties;
import java.util.zip.InflaterInputStream;

public final class StoryActivity extends Activity {
    FlightDeck deck;
    SharedPreferences prefs;
    MediaPlayer player;
    SoundPool effects;
    int[] sounds=new int[4];
    boolean active;
    String track="";
    Properties data=new Properties();
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("flight",MODE_PRIVATE);
        for(String file:new String[]{"islas","guion","dialogos","gameplay"}){
            try(Reader in=new InputStreamReader(getAssets().open(file+".properties"),"UTF-8")){
                data.load(in);
            }catch(IOException e){throw new IllegalStateException(e);}
        }
        if(!prefs.contains("cleared"))importProfiles();
        effects=new SoundPool.Builder().setMaxStreams(5).build();
        for(int i=0;i<4;i++)try(AssetFileDescriptor fd=getAssets().openFd("sound"+i+".wav")){
            sounds[i]=effects.load(fd,1);
        }catch(IOException e){android.util.Log.w("Vapor","Audio",e);}
        deck=new FlightDeck(this);
        setContentView(deck);
        if(state!=null)deck.restore(state);
    }
    private void importProfiles(){
        int done=0;
        for(String id:FlightDeck.ID){
            File f=new File(getFilesDir(),"mapa-"+id+"/savegames/profile");
            if(!f.isFile())break;
            try(DataInputStream s=new DataInputStream(new FileInputStream(f))){
                if(s.readInt()!=0x48475356||s.skipBytes(9)!=9)break;
                Properties profile=new Properties();
                profile.load(new InflaterInputStream(s));
                if(Integer.parseInt(profile.getProperty("achRockets","0").trim())<1)break;
                done++;
            }catch(Exception e){break;}
        }
        prefs.edit().putInt("cleared",done).apply();
    }
    void sound(int i){
        if(active&&prefs.getBoolean("effects",true))effects.play(sounds[i],.65f,.65f,1,0,1);
    }
    void music(){
        String next=!active||!prefs.getBoolean("music",true)?"":deck.page==FlightDeck.HOME?"himno":
            deck.page==FlightDeck.PLAY?"marcha":"";
        if(next.equals(track))return;
        if(player!=null){player.release();player=null;}
        track="";
        if(next.isEmpty())return;
        try(AssetFileDescriptor fd=getAssets().openFd(next+".ogg")){
            player=new MediaPlayer();
            player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
            player.setLooping(true);
            float volume=next.equals("himno")?.45f:.16f;
            player.setVolume(volume,volume);player.prepare();player.start();track=next;
        }catch(Exception e){
            if(player!=null)player.release();
            player=null;android.util.Log.w("Vapor","Música",e);
        }
    }
    @Override public void onWindowFocusChanged(boolean f){
        super.onWindowFocusChanged(f);
        if(f)getWindow().getDecorView().setSystemUiVisibility(5894);
        else if(deck!=null)deck.pause();
    }
    @Override public void onBackPressed(){deck.back();}
    @Override protected void onResume(){super.onResume();active=true;music();}
    @Override protected void onPause(){active=false;deck.pause();music();super.onPause();}
    @Override protected void onSaveInstanceState(Bundle b){deck.save(b);super.onSaveInstanceState(b);}
    @Override protected void onDestroy(){effects.release();super.onDestroy();}
}
