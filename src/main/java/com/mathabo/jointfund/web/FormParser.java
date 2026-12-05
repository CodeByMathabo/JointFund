package com.mathabo.jointfund.web;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FormParser {
    private static final int MAX_FORM_BYTES = 8192;

    public Map<String, String> parse(InputStream input) throws IOException {
        byte[] content = input.readNBytes(MAX_FORM_BYTES + 1);
        if (content.length > MAX_FORM_BYTES) {
            throw new IllegalArgumentException("The form submission is too large.");
        }

        return parse(new String(content, StandardCharsets.UTF_8));
    }

    public Map<String, String> parse(String encodedForm) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (encodedForm == null || encodedForm.isEmpty()) {
            return fields;
        }

        for (String pair : encodedForm.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }

            int separator = pair.indexOf('=');
            String name = decode(separator < 0 ? pair : pair.substring(0, separator));
            String value = decode(separator < 0 ? "" : pair.substring(separator + 1));
            if (name.isBlank()) {
                throw new IllegalArgumentException("Form field names cannot be empty.");
            }
            if (fields.containsKey(name)) {
                throw new IllegalArgumentException("A form field was submitted more than once.");
            }

            fields.put(name, value);
        }

        return fields;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
