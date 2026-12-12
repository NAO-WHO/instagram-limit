package local.igquota.observer;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.text.TextUtils;
import android.util.Base64;
import android.view.accessibility.AccessibilityNodeInfo;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import local.igquota.core.Site;
import local.igquota.core.TelegramScreen;

final class TelegramObserver {
    private static final int MAX_NODES = 320;
    private final TelegramScreen screen = new TelegramScreen();
    private final Mac channelMac;
    private String currentTitle;
    private long channelToken;

    TelegramObserver(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("telegram-observer", Context.MODE_PRIVATE);
        String encoded = prefs.getString("key", "");
        byte[] key = Base64.decode(encoded, Base64.NO_WRAP);
        if (key.length != 32) {
            key = new byte[32];
            new SecureRandom().nextBytes(key);
            prefs.edit().putString("key", Base64.encodeToString(key, Base64.NO_WRAP)).apply();
        }
        try {
            channelMac = Mac.getInstance("HmacSHA256");
            channelMac.init(new SecretKeySpec(key, "HmacSHA256"));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }

    int inspect(AccessibilityNodeInfo root, float density, long now) {
        Rect display = new Rect();
        root.getBoundsInScreen(display);
        int headerEnd = display.top + Math.round(96 * density);
        int tabsEnd = display.top + Math.round(150 * density);
        int footerStart = display.bottom - Math.round(120 * density);
        TelegramScreen.Evidence evidence = new TelegramScreen.Evidence();
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        ArrayDeque<AccessibilityNodeInfo> sectionLabels = new ArrayDeque<>();
        Rect bounds = new Rect();
        queue.add(root);
        int found = 1;
        while (!queue.isEmpty()) {
            AccessibilityNodeInfo node = queue.removeFirst();
            if (!node.isVisibleToUser()) continue;
            node.getBoundsInScreen(bounds);
            if (Rect.intersects(bounds, display)) {
                int center = bounds.centerY();
                boolean top = center < headerEnd;
                boolean bottom = center >= footerStart;
                boolean selectedTab = center < tabsEnd && node.isSelected();
                if (top || bottom || selectedTab) {
                    boolean actionable = node.isClickable();
                    if (!actionable && bottom) {
                        AccessibilityNodeInfo parent = node.getParent();
                        actionable = parent != null && parent.isClickable();
                    }
                    if (top || selectedTab || actionable || node.isEditable()) {
                        CharSequence label = node.getText();
                        CharSequence description = node.getContentDescription();
                        evidence.add(label, top, bottom, node.isEditable(), selectedTab, actionable);
                        if (!TextUtils.equals(label, description))
                            evidence.add(description, top, bottom, node.isEditable(), selectedTab, actionable);
                        if (top) evidence.addHeaderDescription(description, opensProfile(node, description));
                    }
                } else if (!node.isClickable()) {
                    sectionLabels.add(node);
                }
                for (int i = 0; i < node.getChildCount() && found < MAX_NODES; i++) {
                    AccessibilityNodeInfo child = node.getChild(i);
                    if (child != null) {
                        queue.addLast(child);
                        found++;
                    }
                }
            }
        }
        if (evidence.discoveryContext()) {
            for (AccessibilityNodeInfo node : sectionLabels) {
                evidence.add(node.getText(), false, false, false, false, false);
                evidence.add(node.getContentDescription(), false, false, false, false, false);
            }
        }
        int sample = screen.classify(evidence, now);
        String title = sample == Site.TELEGRAM_CHANNEL ? screen.channelTitle() : null;
        if (!TextUtils.equals(title, currentTitle)) {
            currentTitle = title;
            channelToken = title == null ? 0 : ByteBuffer.wrap(
                channelMac.doFinal(title.getBytes(StandardCharsets.UTF_8))).getLong();
            if (title != null && channelToken == 0) channelToken = 1;
        }
        return sample;
    }

    private static boolean opensProfile(AccessibilityNodeInfo node, CharSequence description) {
        if (!node.isClickable() || description == null || TextUtils.indexOf(description, '\n') < 0) return false;
        for (AccessibilityNodeInfo.AccessibilityAction action : node.getActionList()) {
            if (action.getId() == AccessibilityNodeInfo.ACTION_CLICK
                    && (TextUtils.equals(action.getLabel(), "Open profile")
                    || TextUtils.equals(action.getLabel(), "Открыть профиль"))) return true;
        }
        return false;
    }

    long channelToken() { return channelToken; }

    void forget() {
        screen.forget();
        currentTitle = null;
        channelToken = 0;
    }
}
