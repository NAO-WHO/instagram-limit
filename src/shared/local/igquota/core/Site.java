package local.igquota.core;
import java.net.URI;
import java.util.Locale;

public final class Site {
    public static final int IDLE=0, INSTAGRAM=1, UNKNOWN=2, APP=3;
    public static final String APP_PACKAGE = "com.instagram.android";

    public static boolean counts(int sample) {
        return sample == INSTAGRAM || sample == APP;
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
