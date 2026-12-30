package com.github.kd_gaming1.skyblockenhancements.io;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Packs JSON into a text that players can send each other: a prefix that says what it is for, a version, and the
 * compressed JSON. Codes come from other players, so their size is limited.
 */
public final class ShareCode {

    private static final String VERSION = "v1:";

    public enum Problem {
        /** Only when looking for a code in a text. */
        NO_CODE,
        UNREADABLE,
        NEWER_VERSION,
        TOO_LARGE
    }

    public static final class ShareCodeException extends Exception {

        private final Problem problem;

        private ShareCodeException(Problem problem) {
            super(problem.name());
            this.problem = problem;
        }

        public Problem problem() {
            return problem;
        }
    }

    private ShareCode() {}

    public static String pack(String prefix, String json) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(bytes)) {
            gzip.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e); // Cannot happen in memory.
        }
        return prefix + VERSION + Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    /** The JSON in the first code in a text, such as a whole chat message. {@code text} can be null. */
    public static String unpackFirst(String prefix, String text, int maxLength) throws ShareCodeException {
        // Without a version or content it is still found, to say that it is broken.
        Matcher matcher = Pattern.compile(Pattern.quote(prefix) + "(?:v\\d++:)?+[A-Za-z0-9+/]*+={0,2}")
                .matcher(text != null ? text : "");
        if (!matcher.find()) {
            throw new ShareCodeException(Problem.NO_CODE);
        }
        return unpack(prefix, matcher.group(), maxLength);
    }

    /** The JSON in a code, which may have line breaks in it. {@code maxLength} is for the code and for the JSON. */
    public static String unpack(String prefix, String code, int maxLength) throws ShareCodeException {
        if (code.length() > maxLength) {
            throw new ShareCodeException(Problem.TOO_LARGE);
        }
        if (!code.startsWith(prefix)) {
            throw new ShareCodeException(Problem.UNREADABLE);
        }
        String versioned = code.substring(prefix.length());
        if (!versioned.startsWith(VERSION)) {
            throw new ShareCodeException(
                    versioned.matches("(?s)v\\d+:.*") ? Problem.NEWER_VERSION : Problem.UNREADABLE);
        }
        byte[] json;
        try {
            byte[] packed = Base64.getDecoder().decode(versioned.substring(VERSION.length()).replaceAll("\\s", ""));
            try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
                json = gzip.readNBytes(maxLength + 1);
            }
        } catch (IOException | IllegalArgumentException e) {
            throw new ShareCodeException(Problem.UNREADABLE);
        }
        if (json.length > maxLength) {
            throw new ShareCodeException(Problem.TOO_LARGE);
        }
        return new String(json, StandardCharsets.UTF_8);
    }
}
