package dev.sugawa.serverunneedglobalip.core.server;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Closes opened resources in the reverse order of opening. */
final class OpenResources implements Closeable {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(OpenResources.class);

    /** Open resources. The first one is the last one opened. */
    private final Deque<Closeable> resources = new ArrayDeque<>();

    /** Whether closing has started. */
    private boolean closed;

    /**
     * Adds a resource. If closing has already started, closes the given resource immediately and
     * fails.
     */
    <T extends Closeable> T add(T resource) throws IOException {
        synchronized (this) {
            if (!closed) {
                resources.push(resource);
                return resource;
            }
        }
        closeSafely(resource);
        throw new IOException("Already closed");
    }

    /** Returns whether closing has started. */
    synchronized boolean isClosed() {
        return closed;
    }

    /** Closes all resources. Later calls do nothing. */
    @Override
    public void close() {
        Deque<Closeable> remaining;
        synchronized (this) {
            closed = true;
            remaining = new ArrayDeque<>(resources);
            resources.clear();
        }
        remaining.forEach(OpenResources::closeSafely);
    }

    /** Closes a resource without letting its failure stop the rest. */
    private static void closeSafely(Closeable resource) {
        try {
            resource.close();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Failed to close a resource", e);
        }
    }
}
