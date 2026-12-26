package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reader of a response body as a UTF-8 string. Fails when the limit is exceeded. The limit is
 * needed because servers that do not use this signaling are queried too.
 */
final class LimitedBody {
    /** Maximum length of the line with the size of a chunk. */
    private static final int MAX_SIZE_LINE_BYTES = 1024;

    /** Maximum number of bytes to read at once from a body of unknown length. */
    private static final int BUFFER_BYTES = 8 * 1024;

    /** Response, from the start of the body. */
    private final InputStream in;

    /** Maximum body size. */
    private final int maxBytes;

    /** Body received so far. */
    private final ByteArrayOutputStream received = new ByteArrayOutputStream();

    LimitedBody(InputStream in, int maxBytes) {
        this.in = in;
        this.maxBytes = maxBytes;
    }

    /** Reads a body of known length. */
    String readFixed(long length) throws IOException {
        append(length);
        return text();
    }

    /** Reads a chunked body. Ignores what follows the last chunk. */
    String readChunked() throws IOException {
        for (long size = readChunkSize(); size > 0; size = readChunkSize()) {
            append(size);
            if (!HttpLine.read(in, MAX_SIZE_LINE_BYTES).isEmpty()) {
                throw new IOException("A chunk of the response is longer than its size");
            }
        }
        return text();
    }

    /** Reads until the server closes the connection. */
    String readUntilEnd() throws IOException {
        byte[] buffer = new byte[BUFFER_BYTES];
        for (int size = in.read(buffer); size >= 0; size = in.read(buffer)) {
            requireWithinLimit(size);
            received.write(buffer, 0, size);
        }
        return text();
    }

    /** Reads the size of the next chunk. */
    private long readChunkSize() throws IOException {
        String size = HttpLine.read(in, MAX_SIZE_LINE_BYTES).split(";", 2)[0].trim();
        return parseSize(size, 16);
    }

    /** Parses a size in the given radix. */
    static long parseSize(String text, int radix) throws IOException {
        try {
            long size = Long.parseLong(text, radix);
            if (size >= 0) {
                return size;
            }
        } catch (NumberFormatException e) {
            // Reported below in the same way as a negative size
        }
        throw new IOException("The response has an invalid size");
    }

    /** Appends the given number of bytes. */
    private void append(long length) throws IOException {
        requireWithinLimit(length);
        byte[] bytes = new byte[(int) length];
        int size = 0;
        while (size < bytes.length) {
            int read = in.read(bytes, size, bytes.length - size);
            if (read < 0) {
                throw new EOFException("The response body ended early");
            }
            size += read;
        }
        received.write(bytes, 0, size);
    }

    /** Fails if the given number of additional bytes exceeds the limit. */
    private void requireWithinLimit(long length) throws IOException {
        if (length > maxBytes - received.size()) {
            throw new IOException("The response body exceeds " + maxBytes + " bytes");
        }
    }

    /** Returns the body as a string. */
    private String text() {
        return new String(received.toByteArray(), StandardCharsets.UTF_8);
    }
}
