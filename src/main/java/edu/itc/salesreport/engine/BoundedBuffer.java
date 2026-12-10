package edu.itc.salesreport.engine;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A small blocking queue built with wait/notifyAll (Lab-05 challenge).
 * Guard: "items" is only used while holding the lock of "this".
 */
public final class BoundedBuffer<T> {
    private final Deque<T> items = new ArrayDeque<>();
    private final int capacity;

    public BoundedBuffer(int capacity) {
        this.capacity = capacity;
    }

    public synchronized void put(T item) throws InterruptedException {
        while (items.size() == capacity) {   // while, not if
            wait();
        }
        items.addLast(item);
        notifyAll();
    }

    public synchronized T take() throws InterruptedException {
        while (items.isEmpty()) {            // while, not if
            wait();
        }
        T item = items.removeFirst();
        notifyAll();
        return item;
    }
}
