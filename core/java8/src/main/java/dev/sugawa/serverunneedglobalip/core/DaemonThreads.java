package dev.sugawa.serverunneedglobalip.core;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Creates named daemon threads. */
public final class DaemonThreads {
    private DaemonThreads() {}

    /** Starts a thread that runs the task. */
    public static Thread start(String name, Runnable task) {
        Thread thread = create(name, task);
        thread.start();
        return thread;
    }

    /** Creates a thread without starting it. */
    public static Thread create(String name, Runnable task) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        return thread;
    }

    /** Returns a factory that gives every thread the same name. */
    public static ThreadFactory factory(String name) {
        return task -> create(name, task);
    }

    /** Returns a factory that appends a number, counted from 0, to the name of each thread. */
    public static ThreadFactory numberedFactory(String prefix) {
        AtomicInteger next = new AtomicInteger();
        return task -> create(prefix + next.getAndIncrement(), task);
    }
}
