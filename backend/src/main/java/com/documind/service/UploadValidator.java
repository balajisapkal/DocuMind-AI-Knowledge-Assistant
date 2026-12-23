package com.documind.service;

import com.documind.exception.ApiException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Accepts PDF and TXT files, judged by name and content. The type the browser claims is ignored.
 * The size limit is enforced earlier, by spring.servlet.multipart.
 */
@Component
public class UploadValidator {

    private static final int MAX_FILENAME_LENGTH = 255;
    private static final int SAMPLE_BYTES = 8192;
    private static final String PDF_MARKER = "%PDF-";

    public record ValidUpload(String filename, String contentType) {
    }

    public ValidUpload validate(MultipartFile file) {
        String filename = cleanFilename(file.getOriginalFilename());
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "The file is empty.");
        }
        byte[] start = readStart(file);
        String lowerCase = filename.toLowerCase(Locale.ROOT);
        if (lowerCase.endsWith(".pdf") && isPdf(start)) {
            return new ValidUpload(filename, MediaType.APPLICATION_PDF_VALUE);
        }
        if (lowerCase.endsWith(".txt") && isText(start)) {
            return new ValidUpload(filename, MediaType.TEXT_PLAIN_VALUE);
        }
        throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE",
                "Only PDF and TXT files are supported.");
    }

    /** Drops any folder and control characters. Shortens from the front, to keep the extension. */
    private static String cleanFilename(String original) {
        String name = original == null ? "" : original;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        name = name.replaceAll("\\p{Cntrl}", "").strip();
        if (name.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MISSING_FILENAME", "The file has no name.");
        }
        return name.length() <= MAX_FILENAME_LENGTH ? name : name.substring(name.length() - MAX_FILENAME_LENGTH);
    }

    private static byte[] readStart(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return input.readNBytes(SAMPLE_BYTES);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Like common PDF readers, allows some bytes before the marker. */
    private static boolean isPdf(byte[] start) {
        return new String(start, 0, Math.min(start.length, 1024), StandardCharsets.ISO_8859_1).contains(PDF_MARKER);
    }

    /** Text has no zero bytes, except in UTF-16, which starts with a byte order mark. */
    private static boolean isText(byte[] start) {
        if (start.length >= 2) {
            int mark = (start[0] & 0xFF) << 8 | start[1] & 0xFF;
            if (mark == 0xFFFE || mark == 0xFEFF) {
                return true;
            }
        }
        for (byte b : start) {
            if (b == 0) {
                return false;
            }
        }
        return true;
    }
}
