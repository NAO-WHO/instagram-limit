package local.igquota.core;

/** Milliseconds are monotonic within a boot. Only the day boundary uses civil time. */
public final class Quota {
    public static final long FRESH_MS=3000;
    public static final int MAX_MINUTES = 60;
    public long day, used;
    private long cursor, validUntil;
    public Quota(long day,long used,long now){this.day=day;this.used=used;cursor=now;validUntil=now;}
    public void advance(long now,long today,long msSinceMidnight) {
        if(today>day){
            day=today; used=0; cursor=Math.max(cursor,now-msSinceMidnight);
        }
        used+=Math.max(0,Math.min(now,validUntil)-cursor);
        cursor=now;
    }
    public void sample(boolean instagram,long now){validUntil=instagram?now+FRESH_MS:now;}
    public static int pendingLimit(String[] pair,String boot){
        if (pair.length != 2 || pair[0].equals(boot) || !pair[1].matches("0|[1-9][0-9]{0,2}")) return -1;
        int minutes = Integer.parseInt(pair[1]);
        // The previous release allowed up to 240 minutes.
        return minutes <= 240 ? Math.min(minutes, MAX_MINUTES) : -1;
    }
    public boolean active(long now){return validUntil>now;}
    public boolean exhausted(int limit){return used>=limit*60000L;}
    public long durableUsed(long now,int limit){
        // Prepay at most five seconds while active, refund on normal backgrounding.
        return active(now) && !exhausted(limit)?Math.min(limit*60000L,used+5000):used;
    }
}
