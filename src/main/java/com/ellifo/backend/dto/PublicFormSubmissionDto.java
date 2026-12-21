package com.ellifo.backend.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Public forms are tenant configurable, so their fields are intentionally dynamic. */
public class PublicFormSubmissionDto {
    private final Map<String, Object> fields = new LinkedHashMap<>();

    @JsonAnySetter
    public void addField(String name, Object value) {
        fields.put(name, value);
    }

    public Map<String, Object> fields() {
        return new LinkedHashMap<>(fields);
    }
}
