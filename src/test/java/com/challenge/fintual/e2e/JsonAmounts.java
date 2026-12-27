package com.challenge.fintual.e2e;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks on amounts as written in the raw JSON body, so the number of decimals is verified too: the parsed
 * JSON would turn {@code 1000.00} into {@code 1000.0} (SC-005).
 */
public final class JsonAmounts {

    private JsonAmounts() {
    }

    /** The body has {@code "field": expected} with exactly the digits of {@code expected}. */
    public static void assertAmount(ApiClient.Response response, String field, String expected) {
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*" + Pattern.quote(expected)
                + "(?![0-9.])");
        assertThat(pattern.matcher(response.body()).find())
                .as("%s is %s in %s", field, expected, response.body())
                .isTrue();
    }
}
