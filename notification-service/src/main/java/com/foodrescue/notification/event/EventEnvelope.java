package com.foodrescue.notification.event;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;

public record EventEnvelope(UUID eventId, String type, Instant occurredAt, JsonNode payload) {
}
