package dev.sugawa.serverunneedglobalip.core.session;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/** 確立中と確立済みのセッション. 相手のアドレスで引く. */
final class SessionRegistry {
    /** 変更を守るロック. 受信スレッドの検索では取らない. */
    private final ReentrantLock lock = new ReentrantLock();

    /** 空になったことを伝える. */
    private final Condition emptied = lock.newCondition();

    /** 相手のアドレスごとのセッション. */
    private final Map<InetSocketAddress, Session> sessions = new ConcurrentHashMap<>();

    /** 新しい登録を断るか. */
    private boolean closed;

    /** 登録する. 同じ相手のセッションがあれば, それを残して失敗する. */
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

    /** 相手のセッション. */
    Optional<Session> find(InetSocketAddress peer) {
        return Optional.ofNullable(sessions.get(peer));
    }

    /** 登録を消す. */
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

    /** 以後の登録を断る. */
    void close() {
        lock.lock();
        try {
            closed = true;
        } finally {
            lock.unlock();
        }
    }

    /** 残っているセッション. */
    List<Session> all() {
        return List.copyOf(sessions.values());
    }

    /** 空になるか上限を過ぎるまで待つ. interruptされても待ち続ける. */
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
