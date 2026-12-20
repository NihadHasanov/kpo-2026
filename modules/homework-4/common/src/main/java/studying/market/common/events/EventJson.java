package studying.market.common.events;

import tools.jackson.databind.json.JsonMapper;

/** Separates malformed messages from recoverable processing failures. */
public final class EventJson {
    private EventJson() { }

    /** Decodes a message and validates its record constructor. */
    public static <T> T read(JsonMapper mapper, String payload, Class<T> type) {
        try {
            T event = mapper.readValue(payload, type);
            if (event == null) {
                throw new IllegalArgumentException("Null event");
            }
            return event;
        } catch (RuntimeException error) {
            throw new InvalidEventException("Invalid " + type.getSimpleName(), error);
        }
    }
}
