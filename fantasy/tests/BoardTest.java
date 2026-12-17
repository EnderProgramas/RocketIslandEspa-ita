package com.hg.rocketislandfree.fantasy;
import java.util.*;
import java.io.*;
import static com.hg.rocketislandfree.fantasy.Board.*;

public final class BoardTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static Properties data=new Properties();
    static String[] ids={"puerto","caldera","hielo","congreso"};
    static Board board(int map,int mode){return new Board(map,mode,1492+map,data.getProperty(ids[map]+".map"),120);}
    static String trace(Board b,int mask){
        List<String> path=new ArrayList<>();
        int visited=Integer.lowestOneBit(mask);
        path.add(""+first(visited));
        while(visited!=mask){
            int next=Integer.lowestOneBit(b.options(visited)&mask);
            check(next!=0);
            path.add(""+first(next));visited|=next;
        }
        return String.join("-",path);
    }
    static List<Integer> groups(Board b,Random r){
        List<Integer> result=new ArrayList<>();
        int rest=b.possible();
        while(rest!=0){
            int group=Integer.lowestOneBit(rest);rest&=rest-1;
            while(Integer.bitCount(group)<b.need){
                int near=b.options(group);
                int n=r.nextInt(Integer.bitCount(near));
                while(n-->0)near&=near-1;
                group|=Integer.lowestOneBit(near);
            }
            result.add(group);
        }
        return result;
    }
    static void solve(int map){
        Random r=new Random(7);
        Map<Integer,String> routes=new LinkedHashMap<>();
        int gold=0;
        for(int attempt=0;attempt<12000&&(routes.size()<2||gold<2);attempt++){
            Board b=board(map,STORY);
            StringJoiner route=new StringJoiner(" ");
            int initial=-1;
            while(!b.won&&!b.lost){
                List<Integer> choices=groups(b,r);
                if(choices.isEmpty())break;
                int best=0;double score=-1;
                for(int mask:choices){
                    int level=b.tile[first(mask)];
                    double value=level+r.nextDouble()*2+(level==5?10:0);
                    if(value>score){best=mask;score=value;}
                }
                if(initial<0)initial=first(best);
                String path=trace(b,best);check(b.play(best));
                route.add(path+(b.lastLaunch!=0?"*":""));
            }
            if(b.won&&b.medal()&&!routes.containsKey(initial)){
                routes.put(initial,route.toString());gold++;
            }
        }
        check(routes.size()==2&&gold==2);
        for(String route:routes.values())System.out.println(ids[map]+" "+route);
    }
    public static void main(String[] args)throws Exception{
        try(Reader in=new FileReader("fantasy/islas.properties")){data.load(in);}
        for(int map=0;map<4;map++){
            solve(map);
            for(int mode=0;mode<=5;mode++){
                Board b=board(map,mode);
                check(!b.play(0)&&!b.play(3)&&!b.play(1<<24));
                for(int turn=0;turn<150&&!b.lost&&!b.won;turn++){
                    int candidates=b.possible();
                    check(candidates!=0);
                    int group=Integer.lowestOneBit(candidates);
                    while(Integer.bitCount(group)<b.need){
                        int next=Integer.lowestOneBit(b.options(group));check(next!=0);group|=next;
                    }
                    int prev=b.ships,n=b.need,level=b.tile[first(group)];
                    check(b.play(group)&&b.ships==prev+(level==5?n:0));
                    for(int t:b.tile)check(t>=0&&t<=5);
                }
            }
        }
        Board b=board(0,LAB);
        b.need=2;check(!b.play((1<<2)|(1<<23)));check(!b.play(6));
        for(int kind=0;kind<4;kind++){
            b.threaten(kind);check(b.warning!=0&&b.delay==3);
        }
        Board clock=board(1,TIME);
        clock.tile[0]=5;check(clock.play(1));check(clock.remaining==124000&&clock.ships==1);
        Board campaign=board(0,STORY);
        campaign.turn=29;
        check(campaign.play(1)&&campaign.lost&&!campaign.play(1));
        Board safe=board(2,PRACTICE);
        for(int i=0;i<24;i++)safe.tile[i]=(X[i]+3*Y[i]+12)%6;
        check(safe.play(1)&&safe.broken==0&&safe.warning==0);
        Board sameDay=board(0,DAILY),replay=board(0,DAILY);
        check(Arrays.equals(sameDay.tile,replay.tile));
        for(int i=0;i<60;i++){
            int move=groups(sameDay,new Random(i)).get(0);
            check(sameDay.play(move)&&replay.play(move));
            check(Arrays.equals(sameDay.tile,replay.tile)&&sameDay.points==replay.points
                &&sameDay.warning==replay.warning&&sameDay.bonus==replay.bonus);
        }
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(ObjectOutputStream out=new ObjectOutputStream(data)){out.writeObject(sameDay);}
        try(ObjectInputStream in=new ObjectInputStream(new ByteArrayInputStream(data.toByteArray()))){
            Board copy=(Board)in.readObject();
            check(copy.points==sameDay.points&&copy.remaining==sameDay.remaining&&copy.turn==sameDay.turn
                &&Arrays.equals(copy.tile,sameDay.tile)&&copy.possible()==sameDay.possible());
        }
        System.out.println("OK");
    }
}
