package dev.sugawa.serverunneedglobalip.core.session;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/** Sessions that are established or being established, looked up by peer address. */
final class SessionRegistry {
    /** Lock that guards changes. The receive thread does not take it for lookups. */
    private final ReentrantLock lock = new ReentrantLock();

    /** Signals that the registry became empty. */
    private final Condition emptied = lock.newCondition();

    /** Sessions by peer address. */
    private final Map<InetSocketAddress, Session> sessions = new ConcurrentHashMap<>();

    /** Whether new registrations are refused. */
    private boolean closed;

    /** Registers a session. If a session with the same peer exists, keeps it and fails. */
    void add(Session session) throws IOException {
        lock.lock();
        try {
            if (closed) {
                throw new IOException("Sessions are no longer accepted");
            }
            if (sessions.putIfAbsent(session.peer(), session) != null) {
                throw new IOException("A session with the same peer already exists");
            }
        } finally {
            lock.unlock();
        }
    }

    /** Returns the session with the peer. */
    Optional<Session> find(InetSocketAddress peer) {
        return Optional.ofNullable(sessions.get(peer));
    }

    /** Removes the session. */
    void remove(Session session) {
        lock.lock();
        try {
            sessions.remove(session.peer(), session);
            if (sessions.isEmpty()) {
                emptied.signalAll();
            }
        } finally {
            lock.unlock();
        }
    }

    /** Refuses registrations from now on. */
    void close() {
        lock.lock();
        try {
            closed = true;
        } finally {
            lock.unlock();
        }
    }

    /** Returns the remaining sessions. */
    List<Session> all() {
        return new ArrayList<>(sessions.values());
    }

    /**
     * Waits until the registry is empty or the time limit passes. Keeps waiting even if
     * interrupted.
     */
    void awaitEmpty(Duration limit) {
        boolean interrupted = false;
        long deadlineNanos = System.nanoTime() + limit.toNanos();
        lock.lock();
        try {
            while (!sessions.isEmpty() && deadlineNanos - System.nanoTime() > 0) {
                try {
                    emptied.await(deadlineNanos - System.nanoTime(), TimeUnit.NANOSECONDS);
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        } finally {
            lock.unlock();
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
