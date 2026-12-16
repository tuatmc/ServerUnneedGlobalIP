package dev.sugawa.serverunneedglobalip.core.server;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 開いたものを, 開いた順と逆に閉じる. */
final class OpenResources implements Closeable {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenResources.class);

    /** 開いているもの. 先頭が最後に開いたもの. */
    private final Deque<Closeable> resources = new ArrayDeque<>();

    /** 閉じ始めたか. */
    private boolean closed;

    /** 加える. 既に閉じ始めていれば, 渡されたものをすぐ閉じて失敗する. */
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

    /** 閉じ始めたか. */
    synchronized boolean isClosed() {
        return closed;
    }

    /** すべて閉じる. 2回目以降は何もしない. */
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

    /** 1つの失敗で残りの処理を止めない. */
    private static void closeSafely(Closeable resource) {
        try {
            resource.close();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Failed to close a resource", e);
        }
    }
}
