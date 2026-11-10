package vn.neu.edu.social.common.realtime;

/** Pushed to /user/queue/events. The client refetches what the event points at. */
public record RealtimeEvent(String type, Long conversationId) {
    public static RealtimeEvent message(Long conversationId)      { return new RealtimeEvent("MESSAGE", conversationId); }
    public static RealtimeEvent conversation(Long conversationId) { return new RealtimeEvent("CONVERSATION", conversationId); }
    public static RealtimeEvent notification()                    { return new RealtimeEvent("NOTIFICATION", null); }
}
