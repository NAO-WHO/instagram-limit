package local.igquota.core;

/** Short renderings from Stoic texts, rotated at the start of each break. */
public enum TelegramQuote {
    WAIT(Work.ENCHIRIDION, "§34", "Пусть это подождёт. Дай себе немного времени.",
        "Let the thing wait for you, and allow yourself a certain delay."),
    COMPOSURE(Work.ENCHIRIDION, "§20", "Выиграй немного времени, и тебе будет легче владеть собой.",
        "If you once gain time and respite, you will more easily command yourself."),
    CONTROL(Work.ENCHIRIDION, "§1", "Одно в нашей власти, другое — нет.",
        "Some things are in our control and others not."),
    INTENTION(Work.ENCHIRIDION, "§4", "Прежде чем начать дело, вспомни, в чём оно состоит.",
        "Before you begin an action, recall what the action involves."),
    RESOURCE(Work.ENCHIRIDION, "§10", "Спроси себя, какая способность поможет тебе в этой ситуации.",
        "Ask yourself what ability can help you use this situation well."),
    RULE(Work.ENCHIRIDION, "§51", "Пусть то, что ты считаешь лучшим, станет для тебя правилом.",
        "Let what you judge best become a rule for your life."),
    PRESENT_TASK(Work.MEDITATIONS, "2.5", "Сосредоточься на деле, которое сейчас перед тобой.",
        "Give your attention to the task in front of you."),
    RETREAT(Work.MEDITATIONS, "4.3", "Ты можешь в любой момент обратиться к себе.",
        "You can turn inward whenever you choose."),
    NECESSITY(Work.MEDITATIONS, "4.24", "Спроси себя о каждом деле, необходимо ли оно.",
        "Ask yourself whether each action is necessary."),
    OBSTACLE(Work.MEDITATIONS, "5.20", "Разум умеет обратить помеху в помощь.",
        "The mind can turn an obstacle into help."),
    TIME(Work.LETTERS, "1.1", "Верни себе своё время и береги его.",
        "Take back your time and guard it."),
    ACTION(Work.LETTERS, "20.2", "Пусть твоя жизнь согласуется с твоими словами.",
        "Let your life agree with your words.");

    private static final TelegramQuote[] ORDER = values();
    private final Work work;
    private final String location;
    private final String russian;
    private final String english;

    TelegramQuote(Work work, String location, String russian, String english) {
        this.work = work;
        this.location = location;
        this.russian = russian;
        this.english = english;
    }

    public static TelegramQuote at(int index) {
        return index >= 0 && index < ORDER.length ? ORDER[index] : ORDER[0];
    }

    public static int nextIndex(int current) {
        return current >= 0 && current < ORDER.length - 1 ? current + 1 : 0;
    }

    public String text(boolean russian) {
        return russian ? this.russian : english;
    }

    public String attribution(boolean russian) {
        return (russian ? work.russian : work.english) + ", " + location;
    }

    private enum Work {
        ENCHIRIDION("Эпиктет · Энхиридион", "Epictetus · Enchiridion"),
        MEDITATIONS("Марк Аврелий · Размышления", "Marcus Aurelius · Meditations"),
        LETTERS("Сенека · Письма к Луцилию", "Seneca · Letters to Lucilius");

        private final String russian;
        private final String english;

        Work(String russian, String english) {
            this.russian = russian;
            this.english = english;
        }
    }
}
