package local.igquota.core;

/** Allows a number of channel visits before the next distinct channel starts a break. */
public final class ChannelQuota {
    public static final int DEFAULT_LIMIT = 2;
    public static final int MAX_LIMIT = 10;
    public static final long BREAK_MS = 15 * 60_000L;
    private int visits;
    private long lastChannel, deadline;
    private boolean locked;

    public ChannelQuota(int visits, long lastChannel, long deadline, boolean locked, long now) {
        if (deadline > now && visits > 0 && lastChannel != 0) {
            this.visits = Math.min(visits, MAX_LIMIT);
            this.lastChannel = lastChannel;
            this.deadline = Math.min(deadline, now + BREAK_MS);
            this.locked = locked;
        }
    }

    public void observe(long now, int sample, long channel, int limit) {
        if (deadline != 0 && now >= deadline) reset();
        if (locked) return;
        if (sample == Site.TELEGRAM_CHANNEL && channel != 0 && channel != lastChannel) {
            locked = visits >= limit;
            if (!locked) {
                visits++;
                lastChannel = channel;
            }
        }
        if (visits > 0 && Site.countsTelegram(sample)) deadline = now + BREAK_MS;
    }

    public void reset() {
        visits = 0;
        lastChannel = 0;
        deadline = 0;
        locked = false;
    }

    public int visits() { return visits; }
    public long lastChannel() { return lastChannel; }
    public long deadline() { return deadline; }
    public boolean locked() { return locked; }

    public int remainingSeconds(long now) {
        return locked ? (int) ((Math.max(0, deadline - now) + 999) / 1000) : 0;
    }

    public static long restoreDeadline(long now, long wallNow, String boot, String savedBoot,
            long elapsedDeadline, long wallDeadline) {
        if (boot.equals(savedBoot)) return elapsedDeadline;
        if (wallDeadline <= wallNow) return 0;
        return now + Math.min(BREAK_MS, wallDeadline - wallNow);
    }
}
