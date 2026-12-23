package com.documind.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class MaskingPatternLayoutTest {

    @ParameterizedTest
    @CsvSource({
        "user asha.k+hr@mail.example.com failed, user [email] failed",
        "duplicate 'a@b.co', duplicate '[email]'",
        "call +91 98765 43210 now, call [phone] now",
        "phone:9876543210., phone:[phone].",
        "98765 43210, [phone]",
        "(022) 2345-6789, [phone]",
        "555-123-4567, [phone]",
    })
    void mask_personalData_isReplaced(String text, String expected) {
        assertThat(MaskingPatternLayout.mask(text)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "2026-12-23T17:12:48.162+05:30  WARN [12345678-1234-1234-1234-123456789012] 8708 --- [main]",
        "GET /api/documents/0a1b2c3d-1111-2222-3333-444455556666 -> 200 in 1234 ms",
        "10485760 bytes from 192.168.100.200:54321",
    })
    void mask_technicalValues_stayReadable(String text) {
        assertThat(MaskingPatternLayout.mask(text)).isEqualTo(text);
    }

    @Test
    void applicationLog_masksMessagesAndStackTraces(CapturedOutput output) {
        LoggerFactory.getLogger("test").warn(
                "Marker for asha@example.com", new IllegalStateException("Call 9876543210"));

        assertThat(output).contains("Marker for [email]", "Call [phone]")
                .doesNotContain("asha@example.com", "9876543210");
    }
}
