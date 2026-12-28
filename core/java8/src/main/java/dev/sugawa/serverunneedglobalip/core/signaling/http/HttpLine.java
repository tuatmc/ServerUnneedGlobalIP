package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;

/** Reader of one line of an HTTP response. */
final class HttpLine {
    private HttpLine() {}

    /** Reads up to the line feed and returns the line without its end. Every byte is one char. */
    static String read(InputStream in, int maxBytes) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int value = in.read(); value != '\n'; value = in.read()) {
            if (value < 0) {
                throw new EOFException("The response ended early");
            }
            if (line.length() == maxBytes) {
                throw new IOException("The response has a line that is too long");
            }
            line.append((char) value);
        }
        int end = line.length() - 1;
        return end >= 0 && line.charAt(end) == '\r' ? line.substring(0, end) : line.toString();
    }
}
