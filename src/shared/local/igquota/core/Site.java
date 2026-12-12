package local.igquota.core;
import java.net.URI;
import java.util.Locale;

public final class Site {
    public static final int IDLE=0, INSTAGRAM=1, UNKNOWN=2, APP=3;
    public static final int TELEGRAM_CHATS=4, TELEGRAM_DISCOVERY=5, TELEGRAM_CHANNEL=6,
        TELEGRAM_COMMENTS=7, TELEGRAM_SUBSCRIBED=8, TELEGRAM_UNKNOWN=9;
    public static final int MAX_SAMPLE = TELEGRAM_UNKNOWN;
    public static final String APP_PACKAGE = "com.instagram.android";

    public static boolean counts(int sample) {
        return sample == INSTAGRAM || sample == APP;
    }

    public static boolean telegram(int sample) {
        return sample >= TELEGRAM_CHATS && sample <= TELEGRAM_UNKNOWN;
    }

    public static boolean countsTelegram(int sample) {
        return sample == TELEGRAM_DISCOVERY || sample == TELEGRAM_CHANNEL || sample == TELEGRAM_COMMENTS;
    }

    public static String telegramLabel(int sample) {
        switch (sample) {
            case TELEGRAM_CHATS: return "chats";
            case TELEGRAM_DISCOVERY: return "discovery";
            case TELEGRAM_CHANNEL: return "unsubscribed";
            case TELEGRAM_COMMENTS: return "comments";
            case TELEGRAM_SUBSCRIBED: return "subscribed";
            case TELEGRAM_UNKNOWN: return "unknown";
            default: return "idle";
        }
    }
    public static int classify(String text) {
        if (text == null) return UNKNOWN;
        String s=text.trim();
        if (s.isEmpty() || s.indexOf(' ')>=0) return UNKNOWN;
        try {
            if (s.startsWith("chrome:") || s.startsWith("chrome-native:") || s.startsWith("about:")) return IDLE;
            URI uri=new URI(s.contains("://") ? s : "https://"+s);
            if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return UNKNOWN;
            String h=uri.getHost();
            if (h==null || uri.getRawUserInfo()!=null) return UNKNOWN;
            h=h.toLowerCase(Locale.ROOT);
            if(h.endsWith(".")) h=h.substring(0,h.length()-1);
            return h.equals("instagram.com") || h.endsWith(".instagram.com") ? INSTAGRAM : IDLE;
        } catch (Exception e) {return UNKNOWN;}
    }
}
