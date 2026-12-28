package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reader of one HTTP/1.1 response. */
final class ResponseReader {
    /** Maximum total size of the status lines and the headers. */
    static final int MAX_HEAD_BYTES = 64 * 1024;

    /** Format of the status line. */
    private static final Pattern STATUS_LINE = Pattern.compile("HTTP/1\\.\\d (\\d{3})(?: .*)?");

    /** Response. */
    private final InputStream in;

    /** Number of bytes that the status lines and the headers may still use. */
    private int remainingHeadBytes = MAX_HEAD_BYTES;

    ResponseReader(InputStream in) {
        this.in = new BufferedInputStream(in);
    }

    /** Reads the response to the end. Skips the interim responses before it. */
    HttpTransport.Reply read() throws IOException {
        int status;
        Map<String, String> headers;
        do {
            status = readStatus();
            headers = readHeaders();
        } while (status < 200);
        return new HttpTransport.Reply(status, readBody(status, headers));
    }

    /** Reads the status line. */
    private int readStatus() throws IOException {
        Matcher matcher = STATUS_LINE.matcher(readHeadLine());
        if (!matcher.matches()) {
            throw new IOException("The response has an invalid status line");
        }
        return Integer.parseInt(matcher.group(1));
    }

    /** Reads the headers. The names are in lower case, and the first value of each is used. */
    private Map<String, String> readHeaders() throws IOException {
        Map<String, String> headers = new HashMap<>();
        for (String line = readHeadLine(); !line.isEmpty(); line = readHeadLine()) {
            int colon = line.indexOf(':');
            if (colon <= 0) {
                throw new IOException("The response has an invalid header");
            }
            String name = line.substring(0, colon).toLowerCase(Locale.ROOT);
            headers.putIfAbsent(name, line.substring(colon + 1).trim());
        }
        return headers;
    }

    /** Reads one line before the body. */
    private String readHeadLine() throws IOException {
        String line = HttpLine.read(in, remainingHeadBytes);
        remainingHeadBytes = Math.max(0, remainingHeadBytes - line.length() - "\r\n".length());
        return line;
    }

    /** Reads the body in the form that the status and the headers specify. */
    private String readBody(int status, Map<String, String> headers) throws IOException {
        if (status == 204 || status == 304) {
            return "";
        }
        LimitedBody body = new LimitedBody(in, HttpTransport.MAX_BODY_BYTES);
        if ("chunked".equalsIgnoreCase(headers.get("transfer-encoding"))) {
            return body.readChunked();
        }
        String length = headers.get("content-length");
        return length == null
                ? body.readUntilEnd()
                : body.readFixed(LimitedBody.parseSize(length, 10));
    }
}
