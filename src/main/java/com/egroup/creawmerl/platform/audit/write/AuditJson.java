package com.egroup.creawmerl.platform.audit.write;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.databind.node.TextNode;
import org.springframework.stereotype.Component;

/**
 * Turns an audit payload or row state into the JSON stored in {@code audit_logs}, exactly as it was:
 * nothing is redacted, because the audit log is the record of what really happened (decided 2026-11-07).
 * Who may read it is controlled by {@code AUDIT_READ}, not by hiding values.
 */
@Component
public class AuditJson {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .registerModule(new Jdk8Module())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    /**
     * {@code value} as JSON: an object as its fields, a JSON string as that JSON, any other string as a
     * JSON string.
     *
     * @return the JSON text, or {@code null} when {@code value} is {@code null}
     */
    public String toJson(final Object value) {
        if (value == null) return null;
        JsonNode tree = value instanceof String text ? parse(text) : mapper.valueToTree(value);
        return tree.toString();
    }

    private JsonNode parse(final String text) {
        try {
            JsonNode tree = mapper.readTree(text);
            return tree == null || tree.isMissingNode() ? TextNode.valueOf(text) : tree;
        } catch (JsonProcessingException e) {
            return TextNode.valueOf(text);
        }
    }
}
