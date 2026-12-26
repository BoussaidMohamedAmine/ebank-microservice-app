package ma.ebank.app.reportingservice.kafka;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

/** Lecture tolérante d'une date ISO-8601 dans un événement (null si absente). */
final class Instants {

    private Instants() {
    }

    static Instant parse(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        if (node.isNumber()) return Instant.ofEpochMilli((long) (node.asDouble() * 1000));
        String value = node.asString();
        return value == null || value.isBlank() ? null : Instant.parse(value);
    }
}
