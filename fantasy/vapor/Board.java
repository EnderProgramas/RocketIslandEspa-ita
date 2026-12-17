package com.hg.rocketislandfree.fantasy;

import java.io.Serializable;


/** Pure turn model. All sets are bit masks of the 24 hexagons. */
final class Board implements Serializable {
    private static final long serialVersionUID = 1L;
    static final int STORY=0, TIME=1, PLAN=2, PRACTICE=3, DAILY=4, LAB=5;
    static final int[] WIDTH={4,5,6,5,4}, X=new int[24], Y=new int[24], NEAR=new int[24];
    static final int ALL=(1<<24)-1;
    static {
        int n=0;
        for(int r=0;r<5;r++) for(int c=0;c<WIDTH[r];c++) {
            X[n]=2*c-WIDTH[r]+1; Y[n++]=r-2;
        }
        for(int i=0;i<24;i++) for(int j=0;j<24;j++) {
            int dx=Math.abs(X[i]-X[j]),dy=Math.abs(Y[i]-Y[j]);
            if(dx==2 && dy==0 || dx==1 && dy==1) NEAR[i]|=1<<j;
        }
    }

    final int map,mode,seed;
    final int[] tile=new int[24];
    int need=1,points,turn,ships,warning,kind,delay,bonus,prize,shield,broken,combo,bestCombo;
    int lastImpact,lastRise,lastLaunch,lastBonus,lastSink;
    long remaining;
    boolean won,lost,reset,feat;
    int lastKind;
    boolean medal(){
        if(map!=0)return feat;
        // A continuous strip of land must still link the two original shipyards.
        int route=(1<<2)&valid(),before;
        do {
            before=route;
            route|=around(route)&valid();
        }while(route!=before);
        return (route&(1<<23))!=0;
    }
    Board(int map,int mode,int seed,String layout,int seconds) {
        this.map=map; this.mode=mode; this.seed=seed;
        String[] rows=layout.split(",");
        int at=0;
        if(rows.length!=5) throw new IllegalArgumentException(layout);
        for(int r=0;r<5;r++) {
            if(rows[r].length()!=WIDTH[r]) throw new IllegalArgumentException(layout);
            for(char c:rows[r].toCharArray()) {
                if(c<'0'||c>'5') throw new IllegalArgumentException(layout);
                tile[at++]=c-'0';
            }
        }
        remaining=seconds*1000L;
        if(mode==DAILY) for(int i=0;i<4;i++) tile[pick(ALL,i)]=2+i%2;
    }
    boolean timed(){return mode==TIME||mode==DAILY;}
    int goal(){return mode==STORY?3+map:0;}
    int turnsLeft(){return 30+map*4-turn;}
    int valid(){return ALL & ~broken;}
    static int first(int set){return Integer.numberOfTrailingZeros(set);}
    static int around(int set) {
        int next=0;
        while(set!=0){next|=NEAR[first(set)];set&=set-1;}
        return next;
    }
    int same(int i){
        int result=0;
        for(int k=0;k<24;k++) if(tile[i]==tile[k]) result|=1<<k;
        return result&valid();
    }
    int options(int group){
        if(group==0)return valid();
        return around(group)&same(first(group))&~group;
    }
    int component(int i){
        int group=1<<i,prev;
        do{prev=group;group|=options(group);}while(group!=prev);
        return group;
    }
    int possible(){
        int rest=valid(),result=0;
        while(rest!=0){
            int cluster=component(first(rest));
            if(Integer.bitCount(cluster)>=need)result|=cluster;
            rest&=~cluster;
        }
        return result;
    }
    int pick(int set,int salt){
        if(set==0)return -1;
        int n=(seed*1103515245+turn*16807+salt*7919);
        n^=n>>>16; n*=0x45d9f3b; n^=n>>>16;
        int idx=(n&0x7fffffff)%Integer.bitCount(set);
        while(idx-->0)set&=set-1;
        return first(set);
    }
    void threaten(int type){
        if(valid()==0)return;
        kind=type;delay=3;
        int pool=valid();
        if(type==1 && (pool&0x3c00)!=0)pool&=0x3c00;
        int at=pick(pool,12);
        warning=1<<at;
        int near=NEAR[at]&valid();
        if(type!=0 && near!=0)warning|=1<<pick(near,2);
        if(type==2)warning|=near&0x007e00;
        if(type==3){
            // The roots follow connected seats of the same height.
            warning=component(at);
            while(Integer.bitCount(warning)>4)warning&=warning-1;
        }
    }
    void restore(){
        if(broken!=0)broken&=broken-1;
        else shield++;
    }
    boolean play(int group){
        if(won||lost||group==0||(group&valid())!=group||Integer.bitCount(group)!=need)return false;
        int visited=Integer.lowestOneBit(group),old;
        do{old=visited;visited|=options(visited)&group;}while(old!=visited);
        if(visited!=group)return false;
        lastRise=lastLaunch=lastImpact=lastSink=lastBonus=0;
        turn++;combo++;bestCombo=Math.max(combo,bestCombo);
        points+=need*need*20+combo*5;
        if(tile[first(group)]==5){
            ships+=need;points+=need*300;lastLaunch=group;
            if(timed())remaining+=need*4000;
        }else lastRise=group;
        for(int i=0;i<24;i++)if((group&(1<<i))!=0)tile[i]=(tile[i]+1)%6;
        if((bonus&group)!=0){
            lastBonus=prize;bonus=0;
            if(prize==1)restore();
            if(prize==2)for(int j=0;j<24;j++)if((around(group)&~group&valid()&(1<<j))!=0&&tile[j]<5){
                tile[j]++;lastRise|=1<<j;
            }
            if(prize==3)remaining+=12000;
        }
        if(map==1&&(lastLaunch&0x1800)!=0)feat=true;
        if(map==2&&Integer.bitCount(lastRise&0x7e00)>=3)feat=true;
        if(map==3&&Integer.bitCount(lastLaunch)>=3)feat=true;
        if(mode==STORY&&ships>=goal()){won=true;return true;}
        if(warning!=0&&--delay==0){
            lastKind=kind;lastImpact=warning&valid();
            for(int i=0;i<24;i++)if((lastImpact&(1<<i))!=0)
                tile[i]=Math.max(0,tile[i]-(kind==1?2:1));
            warning=0;
        }
        if(mode!=PRACTICE&&mode!=LAB&&turn%7==4)threaten(map);
        if(need>=3&&bonus==0){
            int spot=pick(valid()&~group,7);
            if(spot>=0){
                bonus=1<<spot;
                prize=timed()&&turn%2==0?3:turn%3==0?4:turn%2==0&&mode!=PRACTICE&&mode!=LAB?1:2;
            }
        }
        need++;
        reset=possible()==0||lastBonus==4;
        if(reset){
            if(lastBonus!=4&&(mode==PLAN||mode==STORY)){
                if(shield>0)shield--;
                else {
                    int at=pick(valid()&~group,3);
                    if(at<0)at=first(valid());
                    lastSink=1<<at;broken|=lastSink;
                    bonus&=valid();warning&=valid();
                }
            }
            need=1;combo=0;
        }
        lost=valid()==0||mode==STORY&&turnsLeft()<=0;
        return true;
    }
}
