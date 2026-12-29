package in.laksh.jarvis;

/** Immutable, typed result. Parsing never performs an action. */
public final class Command {
    public enum Kind {
        CALL, WHATSAPP, SMS, YOUTUBE, MAPS, WEB_SEARCH, LAUNCH_APP,
        ALARM, TIMER, SETTINGS, FLASHLIGHT, VOLUME, CAMERA, CALENDAR,
        NOTE, NOTES, TIME, DATE, ASK_AI, MEMORY_ADD, MEMORY_VIEW, MEMORY_FIND, NEXT_PLAN, CANCEL_PLAN, BRIEFING, VISUAL, ADVANCED, HELP, UNKNOWN, CONFIRM, CANCEL
    }
    public final Kind kind;
    public final String target;
    public final String body;
    public final int value;
    public final int minute;
    public Command(Kind kind, String target, String body, int value, int minute) {
        this.kind = kind; this.target = target; this.body = body; this.value = value; this.minute = minute;
    }
    static Command of(Kind k) { return new Command(k, "", "", -1, -1); }
    static Command target(Kind k, String target) { return new Command(k, target.trim(), "", -1, -1); }
    static Command message(Kind k, String target, String body) { return new Command(k, target.trim(), body.trim(), -1, -1); }
    static Command numeric(Kind k, int value, int minute, String body) { return new Command(k, "", body.trim(), value, minute); }
}
