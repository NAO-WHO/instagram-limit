package local.igquota.observer;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Browser;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import local.igquota.core.Appearance;
import local.igquota.core.Site;
import local.igquota.core.TelegramScreen;

public final class Observer extends AccessibilityService {
    private static final String CHROME = "com.android.chrome";
    private final Handler main = new Handler(android.os.Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Object signal = new Object();
    private TelegramObserver telegramObserver;
    private boolean telegramEnabled = true;
    private volatile boolean running;
    private volatile LocalServerSocket server;
    private volatile LocalSocket connection;
    private int latest = Site.IDLE, revision;
    private long latestChannel;
    private int window = -1, last = Site.UNKNOWN;
    private long nextShow;
    private BlockScreen screen;
    private String homePackage = "";
    private int overlayTarget;

    private final Runnable inspect = this::inspectWindow;
    private final Runnable inspectSoon = this::inspectWindow;
    private final Runnable expireScreen = () -> screen.hide();
    private final BroadcastReceiver display = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                main.removeCallbacks(inspect);
                main.removeCallbacks(inspectSoon);
                forget();
                telegramObserver.forget();
                publish(Site.IDLE);
                screen.hide();
            } else {
                scheduleInspection();
            }
        }
    };

    @Override protected void onServiceConnected() {
        if (!running) {
            telegramObserver = new TelegramObserver(this);
            screen = new BlockScreen(this, this::goHome, this::openChromeTab, this::backToTelegramChats);
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            ResolveInfo launcher = getPackageManager().resolveActivity(home, 0);
            if (launcher != null) homePackage = launcher.activityInfo.packageName;
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            registerReceiver(display, filter, Context.RECEIVER_NOT_EXPORTED);
            running = true;
            worker.execute(this::serve);
        }
        scheduleInspection();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && event.getEventType() != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;
        if (!getPackageName().contentEquals(event.getPackageName() == null ? "" : event.getPackageName())) {
            scheduleInspection();
        }
    }

    @Override public void onInterrupt() {
        forget();
        if (telegramObserver != null) telegramObserver.forget();
        publish(Site.IDLE);
        if (screen != null) screen.hide();
    }

    @Override public void onDestroy() {
        if (running) unregisterReceiver(display);
        running = false;
        main.removeCallbacksAndMessages(null);
        if (screen != null) screen.hide();
        try { if (connection != null) connection.close(); } catch (IOException ignored) {}
        try { if (server != null) server.close(); } catch (IOException ignored) {}
        worker.shutdownNow();
        super.onDestroy();
    }

    private boolean screenAvailable() {
        return getSystemService(PowerManager.class).isInteractive()
            && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    private void scheduleInspection() {
        if (!running || main.hasCallbacks(inspectSoon)) return;
        main.removeCallbacks(inspect);
        main.postDelayed(inspectSoon, 55);
    }

    private void forget() {
        window = -1;
        last = Site.UNKNOWN;
    }

    private static AccessibilityNodeInfo visible(AccessibilityNodeInfo root, String id) {
        for (AccessibilityNodeInfo node : root.findAccessibilityNodeInfosByViewId(CHROME + ":id/" + id)) {
            if (node.isVisibleToUser()) return node;
        }
        return null;
    }

    private int chromeSite(AccessibilityNodeInfo root) {
        if (root.getWindowId() != window) {
            forget();
            window = root.getWindowId();
        }
        if (visible(root, "tab_list_recycler_view") != null || visible(root, "new_tab_page_layout") != null
                || visible(root, "omnibox_results_container") != null) {
            last = Site.UNKNOWN;
            return Site.IDLE;
        }
        AccessibilityNodeInfo url = visible(root, "url_bar");
        if (url != null && url.isFocused()) {
            last = Site.UNKNOWN;
            return Site.IDLE;
        }
        if (url != null && url.getText() != null) last = Site.classify(url.getText().toString());
        // Chrome retracts the address bar while scrolling.
        return last;
    }

    private void inspectWindow() {
        main.removeCallbacks(inspect);
        main.removeCallbacks(inspectSoon);
        if (!running || !screenAvailable()) {
            forget();
            telegramObserver.forget();
            publish(Site.IDLE);
            return;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        String pkg = root == null || root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (CHROME.equals(pkg)) {
            telegramObserver.forget();
            int sample = chromeSite(root);
            if (screen.visible() && (sample == Site.IDLE || Site.telegram(overlayTarget))) screen.hide();
            publish(sample);
            main.postDelayed(inspect, sample == Site.INSTAGRAM ? 850 : 1300);
            return;
        }
        if (TelegramScreen.supported(pkg)) {
            forget();
            if (!telegramEnabled) {
                if (screen.visible()) screen.hide();
                publish(Site.IDLE);
                return;
            }
            int sample = telegramSample(root);
            if (screen.visible() && (!Site.countsTelegram(sample) || !Site.telegram(overlayTarget))) screen.hide();
            publish(sample, telegramObserver.channelToken());
            main.postDelayed(inspect, Site.countsTelegram(sample) ? 850 : 1100);
            return;
        }
        if (getPackageName().equals(pkg) && screen.visible()) {
            if (Site.telegram(overlayTarget)) main.postDelayed(inspect, 850);
            return;
        }
        telegramObserver.forget();
        if (screen.visible() && !pkg.isEmpty() && !Site.APP_PACKAGE.equals(pkg)
                && !(overlayTarget == Site.APP && (homePackage.equals(pkg) || "android".equals(pkg)))) {
            screen.hide();
        }
        boolean retry = pkg.isEmpty() && window != -1;
        forget();
        publish(Site.APP_PACKAGE.equals(pkg) ? Site.APP : Site.IDLE);
        if (retry) main.postDelayed(inspect, 400);
    }

    private void publish(int sample) {
        publish(sample, 0);
    }

    private void publish(int sample, long channel) {
        synchronized (signal) {
            if (sample != latest || channel != latestChannel) {
                latest = sample;
                latestChannel = channel;
                revision++;
                signal.notifyAll();
            }
        }
    }

    private void serve() {
        while (running) {
            try (LocalServerSocket listener = new LocalServerSocket("local.igquota.v5")) {
                server = listener;
                while (running) {
                    try (LocalSocket peer = listener.accept()) {
                        connection = peer;
                        if (peer.getPeerCredentials().getUid() == 0) exchange(peer);
                    } catch (IOException ignored) {
                        // The engine reopens the authenticated connection when it is available.
                    } finally {
                        connection = null;
                    }
                }
            } catch (IOException ignored) {
                if (running) SystemClock.sleep(1200);
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void exchange(LocalSocket peer) throws IOException, InterruptedException {
        peer.setSoTimeout(6500);
        DataInputStream in = new DataInputStream(peer.getInputStream());
        DataOutputStream out = new DataOutputStream(peer.getOutputStream());
        if (in.read() != 7) return;
        Boolean lastEnabled = null;
        while (running) {
            int sample, sentRevision;
            long channel;
            synchronized (signal) {
                sample = latest;
                channel = latestChannel;
                sentRevision = revision;
            }
            out.writeByte(sample);
            if (sample == Site.TELEGRAM_CHANNEL) out.writeLong(channel);
            out.flush();
            int blocked = in.read();
            if (blocked < 0 || blocked > 3) return;
            boolean enabled = in.readBoolean();
            if (lastEnabled == null || lastEnabled != enabled) {
                main.post(() -> updateTelegramEnabled(enabled));
                lastEnabled = enabled;
            }
            if (blocked == 3 && Site.countsTelegram(sample)) {
                String language = in.readUTF();
                int remaining = in.readInt();
                int quote = in.readUnsignedByte();
                main.post(() -> updateTelegramScreen(sample, channel, language, remaining, quote));
            } else if (blocked != 0 && Site.counts(sample)) {
                Appearance prefs = new Appearance(in.readUTF(), in.readUTF());
                main.post(() -> updateScreen(sample, prefs, blocked == 2));
            } else if (blocked == 0) {
                main.post(() -> screen.hide());
            } else {
                main.post(this::renewScreen);
            }
            synchronized (signal) {
                if (running && sentRevision == revision)
                    signal.wait(Site.counts(sample) || Site.countsTelegram(sample) ? 900 : 4000);
            }
        }
    }

    private void updateScreen(int sample, Appearance prefs, boolean zeroLimit) {
        if (!running || !screenAvailable()) return;
        synchronized (signal) {
            if (latest != sample) return;
        }
        if (SystemClock.uptimeMillis() < nextShow) return;
        if (!screen.visible() || overlayTarget != sample) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null || root.getPackageName() == null) return;
            String pkg = root.getPackageName().toString();
            if (sample == Site.APP && !Site.APP_PACKAGE.equals(pkg)) return;
            if (sample == Site.INSTAGRAM && (!CHROME.equals(pkg) || chromeSite(root) != Site.INSTAGRAM)) return;
            overlayTarget = sample;
        }
        if (screen.show(prefs, zeroLimit, sample == Site.INSTAGRAM)) renewScreen();
        else goHome();
    }

    private void renewScreen() {
        if (!screen.visible()) return;
        main.removeCallbacks(expireScreen);
        main.postDelayed(expireScreen, 9500);
    }

    private int telegramSample(AccessibilityNodeInfo root) {
        return telegramObserver.inspect(root, getResources().getDisplayMetrics().density, SystemClock.uptimeMillis());
    }

    private boolean telegramInForeground(AccessibilityNodeInfo root) {
        return root != null && root.getPackageName() != null
            && TelegramScreen.supported(root.getPackageName().toString());
    }

    private void updateTelegramEnabled(boolean enabled) {
        if (telegramEnabled == enabled) return;
        telegramEnabled = enabled;
        telegramObserver.forget();
        if (!enabled && Site.telegram(overlayTarget)) screen.hide();
        scheduleInspection();
    }

    private void updateTelegramScreen(int sample, long channel, String language, int remaining, int quote) {
        if (!running || !telegramEnabled || !screenAvailable() || remaining <= 0
                || SystemClock.uptimeMillis() < nextShow) return;
        synchronized (signal) {
            if (latest != sample || latestChannel != channel) return;
        }
        if (!screen.visible() || !Site.telegram(overlayTarget)) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (!telegramInForeground(root) || !Site.countsTelegram(telegramSample(root))) return;
        }
        overlayTarget = sample;
        if (screen.showTelegram(language, remaining, quote)) renewScreen();
    }

    private void backToTelegramChats() {
        if (!Site.telegram(overlayTarget)) return;
        screen.hide();
        nextShow = SystemClock.uptimeMillis() + 1800;
        leaveTelegramPage(3);
    }

    private void leaveTelegramPage(int steps) {
        if (!running || !screenAvailable()) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (steps > 0 && telegramInForeground(root) && Site.countsTelegram(telegramSample(root))
                && performGlobalAction(GLOBAL_ACTION_BACK)) {
            main.postDelayed(() -> leaveTelegramPage(steps - 1), 420);
        } else {
            scheduleInspection();
        }
    }

    private void goHome() {
        nextShow = SystemClock.uptimeMillis() + 1800;
        if (performGlobalAction(GLOBAL_ACTION_HOME)) {
            screen.hide();
            publish(Site.IDLE);
        }
    }

    private void openChromeTab() {
        if (overlayTarget != Site.INSTAGRAM) return;
        // A new local page keeps the existing tabs and needs no network request.
        Intent tab = new Intent(Intent.ACTION_VIEW, Uri.parse("about:blank"));
        tab.setPackage(CHROME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(Browser.EXTRA_CREATE_NEW_TAB, true);
        try {
            startActivity(tab);
        } catch (ActivityNotFoundException | SecurityException e) {
            screen.showChromeLaunchError();
            return;
        }
        nextShow = SystemClock.uptimeMillis() + 1500;
        screen.hide();
        forget();
        publish(Site.IDLE);
        main.removeCallbacks(inspect);
        main.postDelayed(inspect, 250);
    }
}
