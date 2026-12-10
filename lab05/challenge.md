# Challenge: our own blocking queue

Files: `BoundedBuffer.java` (synchronized, wait/notifyAll), `ConditionBuffer.java`
(ReentrantLock + two Conditions), `ProducerConsumerReportEngine.java` (Lab-04
engine, now on `BoundedBuffer`), tests `BoundedBufferTest`, `ConditionBufferTest`,
`ProducerConsumerReportEngineTest`.

The Lab-04 starter kit did not contain the producer-consumer engine, so it was
written once with `BoundedBuffer` in place of `ArrayBlockingQueue` (same
put/take signatures, same poison-pill design: one pill per consumer, in `finally`).

## Why `while` and not `if` around `wait()`?
After `wait()` returns, the condition may be false again: with `notifyAll` several
threads wake up but only one can use the free slot or the item, and the JVM may
also wake a thread spuriously. `while` re-checks the condition after every wake-up.
With `if`, a consumer could call `removeFirst()` on an empty buffer.

## Why `notifyAll` and not `notify` in the first version?
Producers and consumers wait in the same wait set of `this`. `notify()` wakes one
arbitrary thread. It may wake a producer while the buffer is full (it waits again)
and leave the consumer that was needed asleep, so every thread can end up waiting.
`notifyAll()` guarantees that a thread of the right kind wakes up.

## Why is `signal` enough in the second version?
There are two wait sets: only producers wait on `notFull`, only consumers wait on
`notEmpty`. One new item can serve exactly one consumer, so `notEmpty.signal()`
wakes one thread of the right kind; the same holds for `take` and `notFull`.

## Guards
| Class | Field | Guard | Why |
|---|---|---|---|
| BoundedBuffer | items | lock of `this` | put/take are synchronized |
| ConditionBuffer | items | `lock` (ReentrantLock) | every access between lock() and unlock() in finally |
