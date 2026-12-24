package com.jayflyhigh.marquee.home;
import java.util.HashSet;

public class PrintStripTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        PrintStrip strip=new PrintStrip("movie",new int[]{99,99,99});
        HashSet<String> ids=new HashSet<>();
        for(int i=0;i<297;i++) {
            check(ids.add(strip.number(i)));
            check(strip.type(i).equals(i<99?"Adult":i<198?"Child":"Senior"));
        }
        PrintStrip single=new PrintStrip("other",new int[]{0,1,0});
        check(!ids.contains(single.number(0))&&single.type(0).equals("Child"));
        check(strip.end(-297*300,300,600)==0);
        check(strip.end(295*300,300,600)==297);
        check(PrintStrip.first(295*300,300)==295);
        check(single.end(0,300,600)==1);
        float last=0;
        float previous=0;
        for(int i=0;i<=10000;i++){
            float progress=strip.feedProgress(i/10000f);
            check(progress>=previous && progress-previous<.00012f);
            previous=progress;
            float feed=PrintStrip.advance(i/10000f);
            check(feed>=last&&feed<=1);
            last=feed;
            float offset=strip.offset(feed,300,0);
            // First visible ticket straddles the slot, last edge follows the rollers.
            check(offset>=0 && offset<=297*300);
            check(Math.abs((297*300-offset)-feed*297*300)<.02f);
            int first=PrintStrip.first(offset,300);
            check(first*300-offset<=0 && (first+1)*300-offset>0);
            check(Math.abs(single.offset(feed,300,0)+feed*300-300)<.001f);
            check(strip.end(offset,300,640)-PrintStrip.first(offset,300)<=4);
        }
        check(previous==1 && strip.feedProgress(0)==0);
        check(last==1&&PrintStrip.advance(0)==0);
        check(PrintStrip.resistance(40,50)<40&&PrintStrip.resistance(80,50)>50);
        check(PrintStrip.rebound(0)==1&&PrintStrip.rebound(1)==0);
        System.out.println("Print strip, admission identity, viewport and motion checks passed.");
    }
}
