package com.amazon.mvp.converter;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JPA attribute converter serializing a list of image URLs into a newline-delimited TEXT column.
 */
@Converter
public class StringListConverter implements AttributeConverter<List<String>, String> {

    private static final String DELIMITER = "\n";

    /**
     * Converts a list of strings to a newline-delimited database string.
     *
     * @param attribute list of strings
     * @return serialized string or empty string when null
     */
    @Override
    public String convertToDatabaseColumn(List<String> attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return "";
        }
        return attribute.stream()
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(DELIMITER));
    }

    /**
     * Converts a newline-delimited database string back into a list of strings.
     *
     * @param dbData database column value
     * @return immutable list of strings
     */
    @Override
    public List<String> convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(dbData.split(DELIMITER))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
