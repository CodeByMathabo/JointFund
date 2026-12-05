package com.mathabo.jointfund.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.junit.jupiter.api.Test;

class FormParserTest {
    private final FormParser formParser = new FormParser();

    @Test
    void decodesStandardHtmlFormValues() {
        Map<String, String> fields = formParser.parse(
                "groupName=Saturday+Savings&penaltyType=FLAT&note=R%2010");

        assertEquals("Saturday Savings", fields.get("groupName"));
        assertEquals("FLAT", fields.get("penaltyType"));
        assertEquals("R 10", fields.get("note"));
    }

    @Test
    void rejectsDuplicateFieldNames() {
        assertThrows(IllegalArgumentException.class, () ->
                formParser.parse("amount=10&amount=20"));
    }
}
