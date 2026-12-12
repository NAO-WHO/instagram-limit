package local.igquota.core;

import java.util.Locale;
import java.util.regex.Pattern;

/** Classifies UI labels for the English and Russian official Telegram clients. */
public final class TelegramScreen {
    private static final long TRANSITION_MS = 4000;
    private static final String NUMBER = "\\p{N}[\\p{N}., ]*(?:[kmbкмб]|тыс\\.?|млн\\.?|млрд\\.?)?";
    private static final Pattern SUBSCRIBERS = Pattern.compile(
        NUMBER + " *(?:subscribers?|подписчик|подписчика|подписчиков)");
    private static final Pattern COMMENTS = Pattern.compile(
        NUMBER + " *(?:comments?|комментарий|комментария|комментариев)");
    private static final Pattern MEMBERS = Pattern.compile(
        NUMBER + " *(?:members?|участник|участника|участников)(?:[, ].*)?");
    private int channel = Site.IDLE;
    private long channelSeenAt;
    private String channelTitle;
    private boolean inComments, inRecommendations;

    public static boolean supported(String pkg) {
        return "org.telegram.messenger".equals(pkg) || "org.telegram.messenger.web".equals(pkg);
    }

    public void forget() {
        channel = Site.IDLE;
        channelTitle = null;
        inComments = false;
        inRecommendations = false;
    }

    public String channelTitle() { return channelTitle; }

    public int classify(Evidence screen, long now) {
        if (screen.comments && !screen.search && (screen.threadHeader || !screen.members)) {
            inRecommendations = false;
            if (channel != Site.IDLE && (inComments || now - channelSeenAt <= TRANSITION_MS)) {
                inComments = true;
                return channel == Site.TELEGRAM_CHANNEL ? Site.TELEGRAM_COMMENTS : Site.TELEGRAM_SUBSCRIBED;
            }
            forget();
            return Site.TELEGRAM_UNKNOWN;
        }
        inComments = false;
        if (screen.search || screen.channelsTab) {
            channel = Site.IDLE;
            channelTitle = null;
            inRecommendations = screen.recommendations
                || (inRecommendations && screen.channelsTab && !screen.myChannels);
            return inRecommendations ? Site.TELEGRAM_DISCOVERY : Site.TELEGRAM_CHATS;
        }
        inRecommendations = false;
        String title = screen.ambiguousTitle ? null : screen.title;
        if (!screen.members && !screen.mute && (screen.channelJoin || (screen.subscribers && screen.join))) {
            if (title != null || channel != Site.TELEGRAM_CHANNEL) channelTitle = title;
            channel = Site.TELEGRAM_CHANNEL;
            channelSeenAt = now;
            return channel;
        }
        if (screen.subscribers && screen.mute && !screen.members && !screen.join && !screen.channelJoin) {
            channel = Site.TELEGRAM_SUBSCRIBED;
            channelTitle = title;
            channelSeenAt = now;
            return channel;
        }
        if (title != null && title.equals(channelTitle) && channel != Site.IDLE
                && !screen.members && !screen.composer && !screen.hasMembershipControl()) {
            channelSeenAt = now;
            return channel;
        }
        if (screen.members || screen.composer || screen.chatsHeader) {
            forget();
            return Site.TELEGRAM_CHATS;
        }
        if ((title != null && !title.equals(channelTitle)) || now - channelSeenAt > TRANSITION_MS) forget();
        return Site.TELEGRAM_UNKNOWN;
    }

    public static final class Evidence {
        private boolean search, channelsTab, recommendations, myChannels;
        private boolean subscribers, members, comments, threadHeader, join, channelJoin, mute;
        private boolean composer, chatsHeader;
        private String title;
        private boolean ambiguousTitle;

        public boolean discoveryContext() { return search || channelsTab; }

        private boolean hasMembershipControl() { return join || channelJoin || mute; }

        public void addHeaderDescription(CharSequence raw, boolean opensProfile) {
            if (raw == null || raw.length() > 256) return;
            String description = raw.toString();
            int newline = description.lastIndexOf('\n');
            if (newline < 1) return;
            String firstLine = normalize(description.substring(0, description.indexOf('\n')));
            String subtitle = normalize(description.substring(newline + 1));
            if (isComments(firstLine) && (opensProfile || !SUBSCRIBERS.matcher(subtitle).matches())) {
                comments = true;
                threadHeader |= opensProfile || subtitle.isEmpty();
                return;
            }
            if (!SUBSCRIBERS.matcher(subtitle).matches() && !opensProfile) return;
            // The changing subscriber count is not part of the title.
            String heading = description.substring(0, newline).trim();
            if (heading.isEmpty()) return;
            if (title == null) title = heading;
            else ambiguousTitle |= !title.equals(heading);
        }

        public void add(CharSequence raw, boolean top, boolean bottom, boolean editable,
                boolean selected, boolean actionable) {
            search |= top && editable;
            composer |= bottom && editable;
            if (raw == null || raw.length() == 0 || raw.length() > 256) return;
            String label = normalize(raw.toString());
            if (label.isEmpty()) return;
            channelsTab |= selected && any(label, "channels", "каналы");

            if (top) {
                chatsHeader |= any(label, "telegram", "chats", "чаты");
                int newline = label.lastIndexOf('\n');
                String subtitle = label.substring(newline + 1).trim();
                boolean subscriberLabel = SUBSCRIBERS.matcher(subtitle).matches();
                subscribers |= subscriberLabel;
                members |= MEMBERS.matcher(subtitle).matches();
                comments |= !subscriberLabel && isComments(newline < 0 ? label : label.substring(0, label.indexOf('\n')).trim());
            }
            if (bottom && actionable) {
                join |= any(label, "join", "подписаться", "вступить", "присоединиться", "add to news", "добавить в новости");
                channelJoin |= any(label, "join channel", "apply to join channel", "вступить в канал",
                    "подписаться на канал", "отправить заявку в канал");
                mute |= any(label, "mute", "unmute", "выкл. звук", "вкл. звук", "выключить звук",
                    "включить звук", "отключить уведомления", "включить уведомления", "added to news",
                    "added to chats", "добавлен в новости", "добавлен в чаты");
            }
            if (!actionable) {
                recommendations |= any(label, "recommended channels", "similar channels",
                    "рекомендованные каналы", "рекомендуемые каналы", "похожие каналы", "схожие каналы");
                myChannels |= any(label, "my channels", "your channels", "channels you joined",
                    "мои каналы", "ваши каналы", "каналы, на которые вы подписаны");
            }
        }

        private static String normalize(String text) {
            return text.replace('\u00a0', ' ').replace('\u202f', ' ').trim().toLowerCase(Locale.ROOT);
        }

        private static boolean isComments(String value) {
            return any(value, "comments", "комментарии") || COMMENTS.matcher(value).matches();
        }

        private static boolean any(String value, String... options) {
            for (String option : options) {
                if (option.equals(value)) return true;
            }
            return false;
        }
    }
}
