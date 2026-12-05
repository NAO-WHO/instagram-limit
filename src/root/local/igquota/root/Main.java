package local.igquota.root;

import static local.igquota.root.Fileset.*;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import java.io.*;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.time.*;
import java.util.Properties;
import local.igquota.core.Appearance;
import local.igquota.core.Quota;
import local.igquota.core.Site;

public final class Main {
    private static final String HELPER = "/data/user/0/local.igquota.observer";
    private final Policy policy = new Policy();
    private final AppBlock appBlock = new AppBlock();
    private final String boot = new String(Files.readAllBytes(
        new File("/proc/sys/kernel/random/boot_id").toPath())).trim();
    private final Properties config;
    private final ZoneId zone;
    private final Quota quota;
    private int limit, reading = Site.UNKNOWN;
    private long seen = -100000, nextPolicy, lastSave, nextStatus;
    private boolean dirty, lastActive, wasLocked, armed, previousGuard;
    private String previousStatus = "", applied = "unknown", appApplied = "off";
    private final long grace = SystemClock.elapsedRealtime() + 20000;
    private long nextAppPolicy, deferAppUntil, appearanceModified = -1;
    private Appearance appearance = new Appearance("ru", "");

    private Main() throws IOException {
        config = read("quota");
        armed = "1".equals(config.getProperty("armed"));
        limit = Math.max(0, Math.min(Quota.MAX_MINUTES, Integer.parseInt(config.getProperty("limit", "10"))));
        zone = ZoneId.of(config.getProperty("zone", ZoneId.systemDefault().getId()));
        long now = SystemClock.elapsedRealtime();
        quota = new Quota(Long.parseLong(config.getProperty("day", "" + LocalDate.now(zone).toEpochDay())),
            Long.parseLong(config.getProperty("used", "0")), now);
        File pending = file("pending");
        if (pending.isFile()) {
            String[] pair = new String(Files.readAllBytes(pending.toPath())).trim().split(" ");
            int value = Quota.pendingLimit(pair, boot);
            if (value >= 0) {
                limit = value;
                persist(now);
                pending.delete();
                log("limit=" + value);
            }
        }
        persist(now);
    }

    private void persist(long now) throws IOException {
        config.setProperty("zone", zone.getId());
        config.setProperty("limit", "" + limit);
        config.setProperty("day", "" + quota.day);
        config.setProperty("used", "" + quota.durableUsed(now, limit));
        save("quota", config);
        lastSave = now;
        dirty = false;
    }

    private int tick(int sample) throws IOException {
        long now = SystemClock.elapsedRealtime();
        ZonedDateTime civil = ZonedDateTime.now(zone);
        long day = civil.toLocalDate().toEpochDay();
        long sinceMidnight = Duration.between(civil.toLocalDate().atStartOfDay(zone), civil).toMillis();
        long oldDay = quota.day, oldUsed = quota.used;
        quota.advance(now, day, sinceMidnight);
        if (sample >= 0) {
            if (!armed) {
                armed = true;
                config.setProperty("armed", "1");
                dirty = true;
            }
            if (sample == Site.APP && reading != Site.APP) nextAppPolicy = 0;
            reading = sample;
            seen = now;
            quota.sample(Site.counts(sample) && !quota.exhausted(limit), now);
        }
        boolean active = quota.active(now), locked = quota.exhausted(limit);
        dirty |= oldDay != quota.day || oldUsed != quota.used || lastActive != active;
        if (dirty && (oldDay != quota.day || locked != wasLocked || lastActive != active || now - lastSave >= 4500))
            persist(now);

        boolean offlineGuard = armed && now >= grace && now - seen > 10000;
        if (offlineGuard != previousGuard) {
            nextPolicy = 0;
            nextAppPolicy = 0;
            log(offlineGuard ? "observer lost" : "observer connected");
        }
        previousGuard = offlineGuard;
        if (locked != wasLocked) {
            log(locked ? "quota reached" : "quota renewed");
            nextPolicy = 0;
            nextStatus = 0;
            nextAppPolicy = 0;
            // Deliver the overlay to a foreground app before Android suspends its activities.
            deferAppUntil = locked && sample == Site.APP ? now + 1400 : 0;
        }
        lastActive = active;
        wasLocked = locked;
        if (now >= nextPolicy) {
            String result;
            try {
                result = policy.apply(locked || offlineGuard);
            } catch (Exception e) {
                result = "error";
            }
            if (!result.equals(applied)) {
                applied = result;
                log("policy=" + result);
                nextStatus = 0;
            }
            nextPolicy = now + (applied.equals("error") ? 4000 : 15000);
        }

        String watch = "idle";
        if (now - seen > 6500) watch = "offline";
        else if (reading == Site.UNKNOWN) watch = "unknown";
        else if (reading == Site.INSTAGRAM) watch = "instagram";
        else if (reading == Site.APP) watch = "app";
        String sig = watch + ":" + locked + ":" + offlineGuard + ":" + applied + ":" + quota.used / 2000;
        if (!sig.equals(previousStatus) || now >= nextStatus) {
            previousStatus = sig;
            Properties p = new Properties();
            p.setProperty("limit", "" + limit);
            p.setProperty("seconds", "" + quota.used / 1000);
            p.setProperty("zone", zone.getId());
            p.setProperty("locked", locked ? "1" : "0");
            p.setProperty("watch", watch);
            p.setProperty("guard", offlineGuard ? "1" : "0");
            p.setProperty("policy", applied);
            p.setProperty("app", appApplied);
            p.setProperty("stamp", "" + System.currentTimeMillis() / 1000);
            p.setProperty("boot", boot);
            save("status", p);
            nextStatus = now + 60000;
        }
        if (!locked) return 0;
        return limit == 0 ? 2 : 1;
    }

    private Appearance appearance() {
        long modified = file("appearance").lastModified();
        if (modified != appearanceModified) {
            try {
                Properties prefs = read("appearance");
                appearance = Appearance.decode(prefs.getProperty("lang", "ru"), prefs.getProperty("name", ""));
                appearanceModified = modified;
                nextAppPolicy = 0;
            } catch (IOException ignored) {
                // Retry a transient read failure on the next sample.
            }
        }
        return appearance;
    }

    private void updateAppPolicy() {
        Appearance prefs = appearance();
        long now = SystemClock.elapsedRealtime();
        if (now < nextAppPolicy || now < deferAppUntil) return;
        String result;
        try {
            result = appBlock.apply(wasLocked || previousGuard, prefs.dialogMessage());
        } catch (Exception e) {
            result = "error";
        }
        if (!result.equals(appApplied)) {
            appApplied = result;
            log("app=" + result);
            nextStatus = 0;
        }
        nextAppPolicy = now + (appApplied.equals("error") ? 4000 : 15000);
    }

    private static boolean running() {
        return MOD.exists() && !new File(MOD, "disable").exists()
            && !new File(MOD, "remove").exists() && !file("stop").exists();
    }

    private void exchange() throws IOException {
        try (LocalSocket peer = new LocalSocket()) {
            peer.connect(new LocalSocketAddress("local.igquota.v2"));
            peer.setSoTimeout(6500);
            if (peer.getPeerCredentials().getUid() != Os.stat(HELPER).st_uid) return;
            InputStream in = peer.getInputStream();
            DataOutputStream out = new DataOutputStream(peer.getOutputStream());
            out.writeByte(7);
            while (running()) {
                int sample = in.read();
                if (sample < Site.IDLE || sample > Site.APP || !running()) return;
                int blocked = tick(sample);
                out.writeByte(blocked);
                if (blocked != 0 && Site.counts(sample)) {
                    Appearance prefs = appearance();
                    out.writeUTF(prefs.language);
                    out.writeUTF(prefs.name);
                }
                out.flush();
                updateAppPolicy();
            }
        } catch (IOException | ErrnoException ignored) {
            // The accessibility service may reconnect after configuration changes or boot.
        }
    }

    private static void clearPolicies(Policy chrome, AppBlock app) throws Exception {
        try {
            String result = chrome.apply(false);
            if (!"off".equals(result)) throw new IOException("Chrome policy cleanup: " + result);
        } finally {
            String result = app.apply(false, "");
            if (!"off".equals(result)) throw new IOException("Instagram suspension cleanup: " + result);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException();
        if ("check".equals(args[0])) {
            new Policy().verifyAccess();
            new AppBlock().verifyAccess();
            return;
        }
        boolean clean = "cleanup".equals(args[0]);
        if (!clean && !"run".equals(args[0])) throw new IllegalArgumentException();
        if (!DIR.exists() && clean) return;
        try (RandomAccessFile lock = new RandomAccessFile(file("engine.lock"), "rw");
             FileLock held = clean ? lock.getChannel().lock() : lock.getChannel().tryLock()) {
            if (held == null) return;
            if (clean) {
                clearPolicies(new Policy(), new AppBlock());
                log("cleanup complete");
                return;
            }
            Main module = new Main();
            log("started");
            while (running()) {
                module.exchange();
                if (running()) {
                    module.tick(-1);
                    module.updateAppPolicy();
                    Thread.sleep(1500);
                }
            }
            clearPolicies(module.policy, module.appBlock);
            log("stopped policy=off app=off");
        }
    }
}
