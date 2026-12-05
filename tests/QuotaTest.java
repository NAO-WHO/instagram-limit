import local.igquota.core.*;
public class QuotaTest {
    static int checks;
    static void check(boolean yes,String name){if(!yes)throw new AssertionError(name);checks++;}
    public static void main(String[] args){
        for(String url:new String[]{"instagram.com","www.instagram.com/reels/42","https://INSTAGRAM.com./?q=1","https://m.instagram.com:443/x"})
            check(Site.classify(url)==Site.INSTAGRAM,url);
        for(String u:new String[]{"https://notinstagram.com","https://instagram.com.example.org","https://example.org/instagram.com","https://instagram.com@other.org","Search words","", "about:blank","chrome://newtab"})
            check(Site.classify(u)!=Site.INSTAGRAM,u);
        Quota q=new Quota(7,0,0);
        for(int i=0;i<360;i++){long n=i*1000L;q.advance(n,7,n);q.sample(true,n);}
        q.advance(360000,7,360000);q.sample(false,360000);
        q.advance(600000,7,600000);
        check(q.used==360000,"background pause");
        for(int i=0;i<240;i++){long n=600000+i*1000L;q.advance(n,7,n);q.sample(true,n);}
        q.advance(840000,7,840000);
        check(q.used==600000 && q.exhausted(10),"six plus four minutes");
        Quota reboot=new Quota(q.day,q.durableUsed(840000,10),0);
        check(reboot.exhausted(10),"reboot locked");
        check(!reboot.exhausted(15) && reboot.used==600000,"higher limit retains use");
        reboot.advance(1000,6,0);check(reboot.exhausted(10),"clock rolled back");
        reboot.advance(2000,8,0);check(reboot.used==0,"daily reset");
        Quota midnight=new Quota(7,20000,0);
        midnight.sample(true,0);midnight.advance(2000,8,500);
        check(midnight.day==8 && midnight.used==500,"split at midnight");
        midnight.advance(120000,8,118500);check(midnight.used==1500,"observer disconnected");
        check(Quota.pendingLimit(new String[]{"a","15"},"a")==-1,"same boot");
        check(Quota.pendingLimit(new String[]{"a","15"},"b")==15,"new boot");
        check(Quota.pendingLimit(new String[]{"a","0"},"b")==0,"zero-minute block");
        check(Quota.pendingLimit(new String[]{"a","240"},"b")==60,"migrate old limit");
        check(new Quota(7,0,0).exhausted(0),"zero blocks even before any use");
        for(String n:new String[]{"025","241","1;0","-1","99999"})check(Quota.pendingLimit(new String[]{"a",n},"b")==-1,"reject "+n);
        check(Site.counts(Site.INSTAGRAM) && Site.counts(Site.APP) && !Site.counts(Site.IDLE), "shared budget targets");
        check(Appearance.decode("ru","d0a1d0bbd0b0d0b2d0b0").dialogMessage()
            .equals("СЛАВА\nТы ебучий\nДОЛБОЁБ.\nИди займись делом…"),"Russian personalized overlay copy");
        check(Appearance.decode("en","536c617661").dialogMessage()
            .equals("SLAVA\nYou fucking\nIDIOT.\nGo do something…"),"English personalized overlay copy");
        check(Appearance.decode("en","").headline().equals("Go do something useful."),"English neutral");
        check(Appearance.decode("ru","00").name.isEmpty(),"control characters removed");
        Quota active=new Quota(7,42000,1000);active.sample(true,1000);
        check(active.durableUsed(1000,10)==47000,"bounded reserve");
        System.out.println(checks+" domain, timing and configuration checks passed");
    }
}

