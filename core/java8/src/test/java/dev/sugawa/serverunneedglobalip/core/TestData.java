package dev.sugawa.serverunneedglobalip.core;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;

/** Creates and reads data in tests. */
public final class TestData {
    private TestData() {}

    /** Repeats the text. */
    public static String repeat(String text, int count) {
        return String.join("", Collections.nCopies(count, text));
    }

    /** Converts hexadecimal digits to bytes. */
    public static byte[] fromHex(String hex) {
        byte[] bytes = new byte[hex.length() / 2];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        }
        return bytes;
    }

    /** Writes the text to the file in UTF-8. */
    public static void writeText(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    /** Reads the file as UTF-8. */
    public static String readText(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    /** Reads the given number of bytes, and fails if the stream ends before that. */
    public static byte[] read(InputStream in, int size) throws IOException {
        byte[] bytes = new byte[size];
        new DataInputStream(in).readFully(bytes);
        return bytes;
    }

    /** Reads until the end of the stream. */
    public static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int value = in.read(); value >= 0; value = in.read()) {
            bytes.write(value);
        }
        return bytes.toByteArray();
    }
}
