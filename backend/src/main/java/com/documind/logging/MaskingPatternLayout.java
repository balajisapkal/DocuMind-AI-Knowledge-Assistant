package com.documind.logging;

import ch.qos.logback.classic.PatternLayout;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.regex.Pattern;

/**
 * Masks email addresses and phone numbers in finished log lines, stack traces included.
 * Keep the patterns in step with rag-service/app/core/masking.py.
 */
public class MaskingPatternLayout extends PatternLayout {

    private static final Pattern EMAIL = Pattern.compile("[\\w.%+-]{1,64}@[\\w-]{1,63}(?:\\.[\\w-]{1,63})+");

    // The surrounding checks keep IDs, dates and IP addresses readable.
    private static final Pattern PHONE = Pattern.compile("(?<![\\w.-])(?:"
            + "\\+\\d[\\d ().-]{6,16}\\d"
            + "|\\d{5}[ -]\\d{5}"
            + "|\\(?\\d{3,5}\\)?[ .-]?\\d{3,4}[ .-]?\\d{3,4}"
            + ")(?![\\w-]|\\.\\d)");

    @Override
    public String doLayout(ILoggingEvent event) {
        return mask(super.doLayout(event));
    }

    static String mask(String text) {
        return PHONE.matcher(EMAIL.matcher(text).replaceAll("[email]")).replaceAll("[phone]");
    }
}
