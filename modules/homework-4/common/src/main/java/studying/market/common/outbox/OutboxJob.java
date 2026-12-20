package studying.market.common.outbox;

import java.util.UUID;

/** A claimed event and its fencing token. */
public record OutboxJob(UUID eventId, String topic, String messageKey,
                        String payload, UUID lockToken) { }
