import java.util.EnumSet;
import local.igquota.core.ChannelQuota;
import local.igquota.core.Site;
import local.igquota.core.TelegramQuote;
import local.igquota.core.TelegramScreen;
import local.igquota.core.TelegramScreen.Evidence;

public final class TelegramTest {
    public static void main(String[] args) {
        testSession();
        testScreens();
        testQuotes();
        System.out.println("Telegram checks passed: channel visits, swipe, comments, cooldown, reboot, reset, RU/EN screens and quote rotation.");
    }

    private static void testQuotes() {
        check(TelegramQuote.at(0) == TelegramQuote.WAIT && TelegramQuote.at(1) == TelegramQuote.COMPOSURE
            && TelegramQuote.at(2) == TelegramQuote.CONTROL, "Stored quote indices from 0.4.1 keep their meanings");
        EnumSet<TelegramQuote> seen = EnumSet.noneOf(TelegramQuote.class);
        int index = -1;
        for (TelegramQuote ignored : TelegramQuote.values()) {
            index = TelegramQuote.nextIndex(index);
            TelegramQuote quote = TelegramQuote.at(index);
            check(seen.add(quote), "Each quote appears once per cycle");
            check(!quote.text(true).isEmpty() && !quote.text(false).isEmpty(), "Each quote has both translations");
        }
        check(seen.size() == 12 && TelegramQuote.nextIndex(index) == 0, "Full 12-quote rotation wraps");
        check(TelegramQuote.NECESSITY.attribution(true).equals("Марк Аврелий · Размышления, 4.24"),
            "Marcus Aurelius attribution");
        check(TelegramQuote.TIME.attribution(false).equals("Seneca · Letters to Lucilius, 1.1"),
            "Seneca attribution");
    }

    private static void testSession() {
        int limit = ChannelQuota.DEFAULT_LIMIT;
        check(limit == 2, "Default is two channels");
        ChannelQuota quota = new ChannelQuota(0, 0, 0, false, 0);
        quota.observe(0, Site.TELEGRAM_DISCOVERY, 0, limit);
        quota.observe(1000, Site.TELEGRAM_CHANNEL, 0, limit);
        check(quota.visits() == 0, "Search and unidentified channels do not consume visits");

        quota.observe(2000, Site.TELEGRAM_CHANNEL, 11, limit);
        quota.observe(301_000, Site.TELEGRAM_CHANNEL, 11, limit);
        quota.observe(302_000, Site.TELEGRAM_COMMENTS, 0, limit);
        quota.observe(303_000, Site.TELEGRAM_CHANNEL, 11, limit);
        check(quota.visits() == 1 && !quota.locked(), "Long read and comments are one visit");
        quota.observe(304_000, Site.TELEGRAM_CHANNEL, 22, limit);
        check(quota.visits() == 2 && !quota.locked(), "A swipe's new channel is allowed as the second visit");
        quota.observe(305_000, Site.TELEGRAM_SUBSCRIBED, 99, limit);
        quota.observe(306_000, Site.TELEGRAM_CHATS, 0, limit);
        quota.observe(307_000, Site.TELEGRAM_UNKNOWN, 0, limit);
        quota.observe(308_000, Site.TELEGRAM_CHANNEL, 22, limit);
        check(quota.visits() == 2 && !quota.locked(), "Other screens and a repeat of the latest channel do not spend a visit");
        quota.observe(360_000, Site.TELEGRAM_CHANNEL, 33, limit);
        check(quota.locked() && quota.visits() == 2 && quota.remainingSeconds(360_000) == 900,
            "The third channel stays outside the visit count and starts the 15 minute cooldown");
        long deadline = quota.deadline();
        quota.observe(720_000, Site.TELEGRAM_CHANNEL, 44, limit);
        check(quota.deadline() == deadline && quota.remainingSeconds(720_000) == 540, "Retry cannot extend cooldown");

        long savedWall = 12_000_000;
        long restored = ChannelQuota.restoreDeadline(2000, savedWall + 30_000, "boot2", "boot1",
            deadline, savedWall + 540_000);
        ChannelQuota reboot = new ChannelQuota(quota.visits(), quota.lastChannel(), restored, true, 2000);
        check(reboot.remainingSeconds(2000) == 510, "Reboot preserves remaining cooldown");
        reboot.reset();
        check(!reboot.locked() && reboot.deadline() == 0 && reboot.visits() == 0, "Manual reset clears a cooldown");
        reboot.observe(3000, Site.TELEGRAM_CHANNEL, 11, 1);
        check(reboot.visits() == 1 && !reboot.locked(), "A session starts again after reset");
        reboot.observe(4000, Site.TELEGRAM_CHANNEL, 22, 1);
        check(reboot.locked(), "A live limit of one blocks the second channel");
        check(ChannelQuota.restoreDeadline(8000, savedWall, "same", "same", 123_000, 0) == 123_000,
            "Same-boot restart keeps monotonic deadline");

        quota.observe(deadline, Site.TELEGRAM_CHANNEL, 33, limit);
        check(!quota.locked() && quota.visits() == 1, "A new session can start at expiry");
        ChannelQuota partial = new ChannelQuota(quota.visits(), quota.lastChannel(), quota.deadline(), false, deadline + 1000);
        partial.observe(deadline + 1001, Site.TELEGRAM_CHANNEL, 33, limit);
        check(partial.visits() == 1, "Restart in the same channel does not charge it again");
        partial.observe(deadline + 1002, Site.TELEGRAM_CHANNEL, 44, 3);
        partial.observe(deadline + 1003, Site.TELEGRAM_CHANNEL, 33, 3);
        check(partial.visits() == 3 && !partial.locked(), "Returning after a different channel is a new visit");
        partial.observe(deadline + 1003 + ChannelQuota.BREAK_MS, Site.IDLE, 0, limit);
        check(partial.visits() == 0, "Fifteen minutes away resets a partial session");
        ChannelQuota migrated = new ChannelQuota(0, 0, deadline, false, 0);
        check(migrated.deadline() == 0 && !migrated.locked(), "State without a visits counter starts a new session");
    }

    private static void testScreens() {
        TelegramScreen tracker = new TelegramScreen();
        Evidence discovery = new Evidence();
        discovery.add(null, true, false, true, false, true);
        discovery.add("Recommended Channels", false, false, false, false, false);
        expect(tracker, discovery, 0, Site.TELEGRAM_DISCOVERY);
        Evidence scrolled = new Evidence();
        scrolled.add("Channels", false, false, false, true, true);
        expect(tracker, scrolled, 1000, Site.TELEGRAM_DISCOVERY);
        Evidence ownList = new Evidence();
        ownList.add("Channels", false, false, false, true, true);
        ownList.add("Channels you joined", false, false, false, false, false);
        expect(tracker, ownList, 2000, Site.TELEGRAM_CHATS);

        Evidence group = new Evidence();
        group.add("Test group\n1 234 members", true, false, false, false, true);
        group.add("Join", false, true, false, false, true);
        expect(tracker, group, 3000, Site.TELEGRAM_CHATS);

        Evidence unsubscribed = channel("Тестовый канал\n12,4 тыс. подписчиков", "Подписаться");
        expect(tracker, unsubscribed, 4000, Site.TELEGRAM_CHANNEL);
        check("Тестовый канал".equals(tracker.channelTitle()), "The header provides a stable title without subscriber count");
        Evidence comments = new Evidence();
        comments.add("23 комментария\n", true, false, false, false, true);
        comments.addHeaderDescription("23 комментария\n", false);
        expect(tracker, comments, 5500, Site.TELEGRAM_COMMENTS);
        expect(tracker, comments, 95_000, Site.TELEGRAM_COMMENTS);
        expect(tracker, channel("Тестовый канал\n12,5 тыс. подписчиков", "Подписаться"), 95_100, Site.TELEGRAM_CHANNEL);
        check("Тестовый канал".equals(tracker.channelTitle()), "A subtitle change does not change the channel title");
        expect(tracker, channel("Следующий канал\n1 234 подписчика", "Подписаться"), 95_400, Site.TELEGRAM_CHANNEL);
        check("Следующий канал".equals(tracker.channelTitle()), "A swipe changes the title without changing the screen type");
        expect(tracker, new Evidence(), 95_700, Site.TELEGRAM_UNKNOWN);
        expect(tracker, comments, 95_900, Site.TELEGRAM_COMMENTS);

        Evidence subscribed = new Evidence();
        subscribed.add("Joined channel\n12.3K subscribers", true, false, false, false, true);
        subscribed.add("Added to Chats", false, true, false, false, true);
        expect(tracker, subscribed, 96_000, Site.TELEGRAM_SUBSCRIBED);
        expect(tracker, comments, 97_000, Site.TELEGRAM_SUBSCRIBED);
        tracker.forget();
        expect(tracker, comments, 98_000, Site.TELEGRAM_UNKNOWN);
        expect(tracker, unsubscribed, 100_000, Site.TELEGRAM_CHANNEL);
        expect(tracker, channel("Other channel\n85 subscribers", ""), 100_500, Site.TELEGRAM_UNKNOWN);
        expect(tracker, comments, 100_600, Site.TELEGRAM_UNKNOWN);
        expect(tracker, unsubscribed, 100_700, Site.TELEGRAM_CHANNEL);
        expect(tracker, group, 101_000, Site.TELEGRAM_CHATS);
        expect(tracker, comments, 102_000, Site.TELEGRAM_UNKNOWN);
        check(!Site.countsTelegram(Site.TELEGRAM_SUBSCRIBED) && !Site.countsTelegram(Site.TELEGRAM_UNKNOWN)
            && !Site.countsTelegram(Site.TELEGRAM_CHATS) && !Site.counts(Site.TELEGRAM_DISCOVERY),
            "Telegram screens do not spend the Instagram quota");
    }

    private static Evidence channel(String header, String footer) {
        Evidence screen = new Evidence();
        screen.add(header, true, false, false, false, true);
        screen.addHeaderDescription(header, false);
        screen.add(footer, false, true, false, false, true);
        return screen;
    }

    private static void expect(TelegramScreen tracker, Evidence screen, long now, int expected) {
        int actual = tracker.classify(screen, now);
        check(actual == expected, "Expected " + Site.telegramLabel(expected) + ", got " + Site.telegramLabel(actual));
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
