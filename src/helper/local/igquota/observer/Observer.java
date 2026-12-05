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
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import local.igquota.core.Appearance;
import local.igquota.core.Site;

public final class Observer extends AccessibilityService {
    private static final String CHROME = "com.android.chrome";
    private final Handler main = new Handler(android.os.Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Object signal = new Object();
    private volatile boolean running;
    private volatile LocalServerSocket server;
    private volatile LocalSocket connection;
    private int latest = Site.IDLE, revision;
    private int window = -1, last = Site.UNKNOWN;
    private long nextShow;
    private BlockScreen screen;
    private String homePackage = "";
    private int overlayTarget;

    private final Runnable inspect = this::inspectWindow;
    private final Runnable expireScreen = () -> screen.hide();
    private final BroadcastReceiver display = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                main.removeCallbacks(inspect);
                forget();
                publish(Site.IDLE);
                screen.hide();
            } else {
                scheduleInspection();
            }
        }
    };

    @Override protected void onServiceConnected() {
        if (!running) {
            screen = new BlockScreen(this, this::goHome, this::openChromeTab);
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
        if (!running || main.hasCallbacks(inspect)) return;
        main.postDelayed(inspect, 55);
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
        if (!running || !screenAvailable()) {
            forget();
            publish(Site.IDLE);
            return;
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        String pkg = root == null || root.getPackageName() == null ? "" : root.getPackageName().toString();
        if (CHROME.equals(pkg)) {
            int sample = chromeSite(root);
            if (sample == Site.IDLE && screen.visible()) screen.hide();
            publish(sample);
            main.postDelayed(inspect, sample == Site.INSTAGRAM ? 850 : 1300);
            return;
        }
        if (getPackageName().equals(pkg) && screen.visible()) return;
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
        synchronized (signal) {
            if (sample != latest) {
                latest = sample;
                revision++;
                signal.notifyAll();
            }
        }
    }

    private void serve() {
        while (running) {
            try (LocalServerSocket listener = new LocalServerSocket("local.igquota.v2")) {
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
        if (in.read() != 7) return;
        while (running) {
            int sample, sentRevision;
            synchronized (signal) {
                sample = latest;
                sentRevision = revision;
            }
            peer.getOutputStream().write(sample);
            int blocked = in.read();
            if (blocked < 0 || blocked > 2) return;
            if (blocked != 0 && Site.counts(sample)) {
                Appearance prefs = new Appearance(in.readUTF(), in.readUTF());
                main.post(() -> updateScreen(sample, prefs, blocked == 2));
            } else if (blocked == 0) {
                main.post(() -> screen.hide());
            } else {
                main.post(this::renewScreen);
            }
            synchronized (signal) {
                if (running && sentRevision == revision) signal.wait(Site.counts(sample) ? 900 : 4000);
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
