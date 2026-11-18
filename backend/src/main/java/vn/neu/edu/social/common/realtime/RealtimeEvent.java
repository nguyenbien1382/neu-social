package vn.neu.edu.social.common.realtime;

/**
 * Pushed to /user/queue/events. The client refetches what the event points at, except TYPING, which
 * it shows for a few seconds ("An đang nhập..."). accountId / name are only set for TYPING.
 */
public record RealtimeEvent(String type, Long conversationId, Long accountId, String name) {
    public static RealtimeEvent message(Long conversationId)      { return new RealtimeEvent("MESSAGE", conversationId, null, null); }
    public static RealtimeEvent conversation(Long conversationId) { return new RealtimeEvent("CONVERSATION", conversationId, null, null); }
    public static RealtimeEvent notification()                    { return new RealtimeEvent("NOTIFICATION", null, null, null); }
    /** Someone read the conversation: refresh its "Đã xem" marks. */
    public static RealtimeEvent read(Long conversationId)         { return new RealtimeEvent("READ", conversationId, null, null); }
    public static RealtimeEvent typing(Long conversationId, Long accountId, String name) {
        return new RealtimeEvent("TYPING", conversationId, accountId, name);
    }
}
