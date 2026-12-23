package com.documind.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.documind.exception.ApiException;
import com.documind.service.UploadValidator.ValidUpload;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;

class UploadValidatorTest {

    private final UploadValidator validator = new UploadValidator();

    @Test
    void validate_pdf_isAcceptedWhateverTypeTheBrowserClaims() {
        assertThat(validate("Policy.PDF", "%PDF-1.7 content"))
                .isEqualTo(new ValidUpload("Policy.PDF", "application/pdf"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"UTF-8", "UTF-16", "windows-1252"})
    void validate_text_isAcceptedInCommonEncodings(String charset) {
        byte[] content = "Café".getBytes(Charset.forName(charset));

        assertThat(validate("notes.txt", content).contentType()).isEqualTo("text/plain");
    }

    @ParameterizedTest
    @CsvSource({
            "renamed.pdf, just text",
            "report.docx, text",
            "report.pdf.exe, %PDF-1.7",
            "noextension, text"
    })
    void validate_otherType_is415(String filename, String content) {
        assertFailure(filename, content.getBytes(StandardCharsets.UTF_8), 415, "UNSUPPORTED_FILE_TYPE");
    }

    @Test
    void validate_binaryNamedTxt_is415() {
        assertFailure("image.txt", new byte[] {'P', 'N', 'G', 0, 1}, 415, "UNSUPPORTED_FILE_TYPE");
    }

    @Test
    void validate_emptyFile_is400() {
        assertFailure("empty.txt", new byte[0], 400, "EMPTY_FILE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "folder/"})
    void validate_missingName_is400(String filename) {
        assertFailure(filename, new byte[] {'a'}, 400, "MISSING_FILENAME");
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../etc/notes.txt", "C:\\temp\\notes.txt", "no\ntes.txt"})
    void validate_unsafeName_isCleaned(String filename) {
        assertThat(validate(filename, "text").filename()).isEqualTo("notes.txt");
    }

    @Test
    void validate_longName_isShortenedButKeepsItsExtension() {
        assertThat(validate("a".repeat(300) + ".txt", "text").filename()).hasSize(255).endsWith("a.txt");
    }

    private ValidUpload validate(String filename, String content) {
        return validate(filename, content.getBytes(StandardCharsets.UTF_8));
    }

    private ValidUpload validate(String filename, byte[] content) {
        return validator.validate(new MockMultipartFile("file", filename, "application/x-anything", content));
    }

    private void assertFailure(String filename, byte[] content, int status, String code) {
        assertThatThrownBy(() -> validate(filename, content)).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus().value()).isEqualTo(status);
            assertThat(ex.getCode()).isEqualTo(code);
        });
    }
}
