package local.igquota.observer;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;
import local.igquota.core.Appearance;
import local.igquota.core.TelegramQuote;

final class BlockScreen {
    private static final int BACKGROUND = Color.rgb(12, 20, 14);
    private static final int HIGHLIGHT = Color.rgb(201, 249, 95);
    private static final int SAGE = Color.rgb(187, 205, 160);
    private static final int CREAM = Color.rgb(243, 244, 235);
    private static final int MUTED = Color.rgb(183, 194, 177);
    private static final int BUTTON_BORDER = Color.rgb(99, 115, 96);
    private final Context context;
    private final WindowManager manager;
    private final Runnable goHome;
    private final Runnable openChromeTab;
    private final Runnable backToTelegramChats;
    private ScrollView overlay;
    private TextView name, headline, emphasis, actionMessage, quoteSource, reset, chromeError;
    private Button home, newTab, telegramChats;
    private String displayedLanguage, displayedName;
    private boolean displayedZeroLimit;
    private boolean displayedInChrome;
    private boolean displayedTelegram;
    private int displayedQuote;
    private int messageWidth;

    BlockScreen(Context context, Runnable goHome, Runnable openChromeTab, Runnable backToTelegramChats) {
        this.context = context;
        this.goHome = goHome;
        this.openChromeTab = openChromeTab;
        this.backToTelegramChats = backToTelegramChats;
        manager = context.getSystemService(WindowManager.class);
    }

    boolean visible() {
        return overlay != null;
    }

    boolean show(Appearance prefs, boolean zeroLimit, boolean inChrome) {
        if (overlay == null && !attach()) return false;
        if (prefs.language.equals(displayedLanguage) && prefs.name.equals(displayedName)
                && zeroLimit == displayedZeroLimit && inChrome == displayedInChrome && !displayedTelegram) return true;
        displayedLanguage = prefs.language;
        displayedName = prefs.name;
        displayedZeroLimit = zeroLimit;
        displayedInChrome = inChrome;
        displayedTelegram = false;
        int personalized = prefs.name.isEmpty() ? View.GONE : View.VISIBLE;
        name.setVisibility(personalized);
        name.setText(prefs.displayName());
        headline.setText(prefs.headline());
        emphasis.setVisibility(personalized);
        emphasis.setText(prefs.emphasisLine());
        actionMessage.setVisibility(personalized);
        actionMessage.setText(prefs.actionLine());
        quoteSource.setVisibility(View.GONE);
        sizeMessage();
        if (zeroLimit) {
            reset.setText(prefs.russian() ? "Установлен лимит 0 минут" : "Daily limit is set to 0 minutes");
        } else {
            reset.setText(prefs.russian() ? "Сброс дневного лимита в 00:00" : "Daily limit resets at midnight");
        }
        home.setText(prefs.russian() ? "На главный экран" : "Go home");
        applyButtonStyle(home, !inChrome);
        newTab.setText(prefs.russian() ? "Новая вкладка Chrome" : "New Chrome tab");
        newTab.setVisibility(inChrome ? View.VISIBLE : View.GONE);
        telegramChats.setVisibility(View.GONE);
        chromeError.setVisibility(View.GONE);
        overlay.announceForAccessibility(prefs.dialogMessage());
        return true;
    }

    boolean showTelegram(String language, int remaining, int quoteIndex) {
        if (overlay == null && !attach()) return false;
        boolean ru = !"en".equals(language);
        if (!displayedTelegram || !language.equals(displayedLanguage) || displayedQuote != quoteIndex) {
            displayedTelegram = true;
            displayedLanguage = language;
            displayedName = null;
            displayedQuote = quoteIndex;
            name.setVisibility(View.GONE);
            emphasis.setVisibility(View.GONE);
            actionMessage.setVisibility(View.GONE);
            TelegramQuote quote = TelegramQuote.at(quoteIndex);
            headline.setText((ru ? "«" : "“") + quote.text(ru) + (ru ? "»" : "”"));
            quoteSource.setText(quote.attribution(ru));
            quoteSource.setVisibility(View.VISIBLE);
            sizeMessage();
            newTab.setVisibility(View.GONE);
            chromeError.setVisibility(View.GONE);
            telegramChats.setText(ru ? "К чатам" : "Back to chats");
            telegramChats.setVisibility(View.VISIBLE);
            home.setText(ru ? "На главный экран" : "Go home");
            applyButtonStyle(home, false);
            overlay.announceForAccessibility(headline.getText());
        }
        String time = String.format(Locale.ROOT, "%d:%02d", remaining / 60, remaining % 60);
        reset.setText(ru ? "Каналы откроются через " + time : "Channels are available again in " + time);
        return true;
    }

    private boolean attach() {
        ScrollView view = new ScrollView(context);
        view.setFillViewport(true);
        view.setBackgroundColor(BACKGROUND);
        view.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(
                android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(20), dp(28), dp(20), dp(28));
        view.addView(content);

        name = text(62, HIGHLIGHT, true);
        name.setTypeface(Typeface.create(Typeface.DEFAULT, 900, false));
        name.setLetterSpacing(-0.025f);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        content.addView(name, row(0));
        headline = text(40, CREAM, true);
        content.addView(headline, row(4));
        emphasis = text(62, HIGHLIGHT, true);
        emphasis.setTypeface(Typeface.create(Typeface.DEFAULT, 900, false));
        emphasis.setLetterSpacing(-0.04f);
        content.addView(emphasis, row(0));
        actionMessage = text(34, CREAM, true);
        content.addView(actionMessage, row(12));
        quoteSource = text(16, MUTED, false);
        quoteSource.setVisibility(View.GONE);
        content.addView(quoteSource, row(12));
        content.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int width = right - left - v.getPaddingLeft() - v.getPaddingRight();
            if (width > 0 && width != messageWidth) {
                messageWidth = width;
                sizeMessage();
            }
        });
        reset = text(16, MUTED, false);
        content.addView(reset, row(32));

        newTab = action(openChromeTab);
        applyButtonStyle(newTab, true);
        content.addView(newTab, row(16));
        telegramChats = action(backToTelegramChats);
        telegramChats.setVisibility(View.GONE);
        applyButtonStyle(telegramChats, true);
        content.addView(telegramChats, row(16));
        chromeError = text(16, CREAM, false);
        content.addView(chromeError, row(8));
        home = action(goHome);
        content.addView(home, row(12));

        WindowManager.LayoutParams layout = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE);
        try {
            manager.addView(view, layout);
        } catch (RuntimeException e) {
            return false;
        }
        overlay = view;
        return true;
    }

    void showChromeLaunchError() {
        chromeError.setText("ru".equals(displayedLanguage)
            ? "Не удалось открыть вкладку Chrome. Попробуй ещё раз."
            : "Could not open a Chrome tab. Try again.");
        chromeError.setVisibility(View.VISIBLE);
    }

    void hide() {
        if (overlay == null) return;
        try {
            manager.removeViewImmediate(overlay);
        } catch (IllegalArgumentException alreadyRemoved) {
            // Android may remove accessibility windows as it disables the service.
        }
        overlay = null;
        messageWidth = 0;
        displayedLanguage = null;
        displayedName = null;
        displayedTelegram = false;
    }

    private TextView text(int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        return view;
    }

    private void sizeMessage() {
        if (messageWidth <= 0) return;
        if (name.getVisibility() == View.VISIBLE) {
            fitLine(headline, 40);
            fitLine(emphasis, 62);
            fitLine(actionMessage, 34);
        } else {
            headline.setTextSize(40);
        }
    }

    private void fitLine(TextView view, int maxSp) {
        float target = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, maxSp,
            context.getResources().getDisplayMetrics());
        TextPaint paint = new TextPaint(view.getPaint());
        paint.setTextSize(target);
        float width = paint.measureText(view.getText().toString());
        if (width > messageWidth) target *= (messageWidth - dp(2)) / width;
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, target);
    }

    private Button action(Runnable onClick) {
        Button button = new Button(context);
        button.setAllCaps(false);
        button.setTextSize(17);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setMinHeight(dp(52));
        button.setOnClickListener(view -> onClick.run());
        return button;
    }

    private void applyButtonStyle(Button button, boolean primary) {
        button.setTextColor(primary ? BACKGROUND : CREAM);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(primary ? SAGE : BACKGROUND);
        if (!primary) shape.setStroke(dp(1), BUTTON_BORDER);
        shape.setCornerRadius(dp(8));
        button.setBackground(shape);
    }

    private LinearLayout.LayoutParams row(int gap) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(gap);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
