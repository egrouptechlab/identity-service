package com.egroup.creawmerl.shared.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;

/**
 * JSON helpers over one shared Jackson {@link ObjectMapper}. Reading never throws: a failure is
 * logged and returned as an empty {@link Optional}.
 */
@Slf4j
@UtilityClass
public class JsonUtils {

    private final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    /**
     * Parses {@code json} into {@code dtoClass}. Empty when the text is blank, is the empty object
     * {@code {}} (treated as no payload) or can't be parsed.
     */
    public <T> Optional<T> fromJson(final String json, final Class<T> dtoClass) {
        if (json == null || json.isBlank()) {
            return Optional.empty();
        }

        try {
            if (json.trim().equals("{}")) {
                return Optional.empty();
            }
            return Optional.ofNullable(OBJECT_MAPPER.readValue(json, dtoClass));
        } catch (JsonProcessingException | IllegalArgumentException e) {
            log.error("[JSON][fromJson] failed: targetType={}, payloadLength={}",
                    dtoClass.getSimpleName(),
                    json.length(),
                    e);
            return Optional.empty();
        }
    }

    /**
     * Serializes {@code object} to JSON.
     *
     * @throws IllegalStateException when the object can't be serialized: a bug, never stored as {@code {}}
     */
    public String toJson(final Object object) {
        try {
            return OBJECT_MAPPER.writeValueAsString(object);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize " + (object == null ? "null" : object.getClass().getSimpleName()), e);
        }
    }

}
