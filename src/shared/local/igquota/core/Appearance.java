package local.igquota.core;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class Appearance {
    public final String language;
    public final String name;

    public Appearance(String language, String name) {
        this.language = "en".equals(language) ? "en" : "ru";
        this.name = name.trim();
    }

    public static Appearance decode(String language, String hex) {
        if (!hex.matches("([0-9a-f]{2}){0,160}")) return new Appearance(language, "");
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        String name = new String(bytes, StandardCharsets.UTF_8).replaceAll("[\\p{Cc}\\p{Cf}]", "");
        return new Appearance(language, name);
    }

    public boolean russian() {
        return language.equals("ru");
    }

    public String headline() {
        if (name.isEmpty()) {
            return russian() ? "Иди займись чем-нибудь полезным." : "Go do something useful.";
        }
        return russian() ? "Ты ебучий" : "You fucking";
    }

    public String displayName() {
        return name.toUpperCase(Locale.forLanguageTag(language));
    }

    public String emphasisLine() {
        return russian() ? "ДОЛБОЁБ." : "IDIOT.";
    }

    public String actionLine() {
        return russian() ? "Иди займись делом…" : "Go do something…";
    }

    public String dialogMessage() {
        if (name.isEmpty()) return headline();
        return String.join("\n", displayName(), headline(), emphasisLine(), actionLine());
    }
}
