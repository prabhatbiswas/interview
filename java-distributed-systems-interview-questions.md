# Core Java Coding Questions for Distributed Systems Engineers

## Overview
This document contains coding questions designed to assess senior software development engineers for distributed, real-time, scalable systems using core Java and microservices.

## Question Categories

### 1. Concurrency and Threading

#### Question 1.1: Thread-Safe Singleton with Double-Checked Locking
**Difficulty:** Medium  
**Time:** 15-20 minutes

**Problem:**
Implement a thread-safe Singleton pattern using double-checked locking. Explain why this approach is preferred over synchronized methods in high-concurrency scenarios.

**Expected Solution:**
```java
public class ThreadSafeSingleton {
    private static volatile ThreadSafeSingleton instance;
    
    private ThreadSafeSingleton() {}
    
    public static ThreadSafeSingleton getInstance() {
        if (instance == null) {
            synchronized (ThreadSafeSingleton.class) {
                if (instance == null) {
                    instance = new ThreadSafeSingleton();
                }
            }
        }
        return instance;
    }
}
```

**Key Points to Assess:**
- Understanding of `volatile` keyword
- Knowledge of memory visibility issues
- Explanation of double-checked locking benefits
- Discussion of alternatives (enum singleton, initialization-on-demand holder)

#### Question 1.2: Producer-Consumer with BlockingQueue
**Difficulty:** Medium-Hard  
**Time:** 25-30 minutes

**Problem:**
Implement a producer-consumer pattern using `BlockingQueue` where:
- Multiple producers generate tasks
- Multiple consumers process tasks
- Implement graceful shutdown
- Add monitoring for queue size and processing rate

**Expected Solution:**
```java
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class ProducerConsumerSystem {
    private final BlockingQueue<Task> queue;
    private final ExecutorService producerPool;
    private final ExecutorService consumerPool;
    private final AtomicBoolean shutdown = new AtomicBoolean(false);
    private final AtomicLong processedCount = new AtomicLong(0);
    
    public ProducerConsumerSystem(int queueSize, int producers, int consumers) {
        this.queue = new LinkedBlockingQueue<>(queueSize);
        this.producerPool = Executors.newFixedThreadPool(producers);
        this.consumerPool = Executors.newFixedThreadPool(consumers);
    }
    
    public void start() {
        // Start consumers
        for (int i = 0; i < consumerPool.getCorePoolSize(); i++) {
            consumerPool.submit(this::consume);
        }
    }
    
    public void submitTask(Task task) throws InterruptedException {
        if (!shutdown.get()) {
            queue.put(task);
        }
    }
    
    private void consume() {
        while (!shutdown.get() || !queue.isEmpty()) {
            try {
                Task task = queue.poll(1, TimeUnit.SECONDS);
                if (task != null) {
                    task.process();
                    processedCount.incrementAndGet();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
    
    public void shutdown() throws InterruptedException {
        shutdown.set(true);
        producerPool.shutdown();
        consumerPool.shutdown();
        
        if (!producerPool.awaitTermination(30, TimeUnit.SECONDS)) {
            producerPool.shutdownNow();
        }
        if (!consumerPool.awaitTermination(30, TimeUnit.SECONDS)) {
            consumerPool.shutdownNow();
        }
    }
    
    public int getQueueSize() {
        return queue.size();
    }
    
    public long getProcessedCount() {
        return processedCount.get();
    }
}

class Task {
    private final String id;
    
    public Task(String id) {
        this.id = id;
    }
    
    public void process() {
        // Simulate processing
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
```

**Key Points to Assess:**
- Proper use of `BlockingQueue`
- Understanding of thread pool management
- Graceful shutdown implementation
- Atomic operations for thread-safe counters
- Exception handling in concurrent code

#### Question 1.3: Custom Thread Pool Implementation
**Difficulty:** Hard  
**Time:** 35-40 minutes

**Problem:**
Implement a custom thread pool that:
- Maintains a core and maximum number of threads
- Uses a work queue for pending tasks
- Implements thread keep-alive time
- Provides rejection policy for when queue is full
- Includes proper shutdown mechanism

**Key Points to Assess:**
- Deep understanding of thread lifecycle
- Queue management strategies
- Resource cleanup
- Exception handling in multi-threaded environment

### 2. Memory Management and JVM

#### Question 2.1: Memory Leak Detection and Prevention
**Difficulty:** Medium  
**Time:** 20-25 minutes

**Problem:**
Identify and fix memory leaks in the following code. Explain what causes each leak and how to prevent them.

```java
public class MemoryLeakExample {
    private static List<String> cache = new ArrayList<>();
    private Map<String, EventListener> listeners = new HashMap<>();
    
    public void addToCache(String data) {
        cache.add(data); // Leak 1: Static collection grows indefinitely
    }
    
    public void registerListener(String key, EventListener listener) {
        listeners.put(key, listener); // Leak 2: No cleanup mechanism
    }
    
    public void processFile(String filename) throws IOException {
        FileInputStream fis = new FileInputStream(filename);
        // Leak 3: Resource not closed
        byte[] buffer = new byte[1024];
        fis.read(buffer);
    }
}
```

**Expected Solution:**
```java
public class MemoryLeakFixed {
    // Use bounded cache with LRU eviction
    private static final Map<String, String> cache = 
        Collections.synchronizedMap(new LinkedHashMap<String, String>(100, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > 100;
            }
        });
    
    private final Map<String, WeakReference<EventListener>> listeners = new ConcurrentHashMap<>();
    
    public void addToCache(String key, String data) {
        cache.put(key, data);
    }
    
    public void registerListener(String key, EventListener listener) {
        listeners.put(key, new WeakReference<>(listener));
    }
    
    public void unregisterListener(String key) {
        listeners.remove(key);
    }
    
    public void processFile(String filename) throws IOException {
        try (FileInputStream fis = new FileInputStream(filename)) {
            byte[] buffer = new byte[1024];
            fis.read(buffer);
        }
    }
    
    // Cleanup method for listeners
    public void cleanupListeners() {
        listeners.entrySet().removeIf(entry -> entry.getValue().get() == null);
    }
}
```

**Key Points to Assess:**
- Understanding of memory leak causes
- Knowledge of `WeakReference` and `SoftReference`
- Proper resource management with try-with-resources
- Cache eviction strategies

#### Question 2.2: Custom Object Pool
**Difficulty:** Medium-Hard  
**Time:** 30-35 minutes

**Problem:**
Implement an object pool for expensive-to-create objects with the following requirements:
- Thread-safe operations
- Configurable pool size limits
- Object validation before reuse
- Proper cleanup on pool shutdown

**Expected Solution:**
```java
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class ObjectPool<T> {
    private final BlockingQueue<T> pool;
    private final ObjectFactory<T> factory;
    private final ObjectValidator<T> validator;
    private final int maxSize;
    private final AtomicInteger currentSize = new AtomicInteger(0);
    private volatile boolean shutdown = false;
    
    public ObjectPool(ObjectFactory<T> factory, ObjectValidator<T> validator, int maxSize) {
        this.factory = factory;
        this.validator = validator;
        this.maxSize = maxSize;
        this.pool = new LinkedBlockingQueue<>(maxSize);
    }
    
    public T borrowObject() throws InterruptedException {
        if (shutdown) {
            throw new IllegalStateException("Pool is shutdown");
        }
        
        T object = pool.poll();
        if (object == null) {
            if (currentSize.get() < maxSize) {
                object = factory.create();
                currentSize.incrementAndGet();
            } else {
                object = pool.take(); // Wait for available object
            }
        }
        
        if (!validator.isValid(object)) {
            factory.destroy(object);
            currentSize.decrementAndGet();
            return borrowObject(); // Recursive call to get valid object
        }
        
        return object;
    }
    
    public void returnObject(T object) {
        if (shutdown || object == null) {
            return;
        }
        
        if (validator.isValid(object)) {
            factory.reset(object);
            pool.offer(object);
        } else {
            factory.destroy(object);
            currentSize.decrementAndGet();
        }
    }
    
    public void shutdown() {
        shutdown = true;
        T object;
        while ((object = pool.poll()) != null) {
            factory.destroy(object);
        }
        currentSize.set(0);
    }
    
    public int getPoolSize() {
        return pool.size();
    }
    
    public int getTotalCreated() {
        return currentSize.get();
    }
}

interface ObjectFactory<T> {
    T create();
    void reset(T object);
    void destroy(T object);
}

interface ObjectValidator<T> {
    boolean isValid(T object);
}
```

**Key Points to Assess:**
- Thread-safe design patterns
- Resource lifecycle management
- Proper use of atomic operations
- Interface design for extensibility

### 3. Collections and Data Structures

#### Question 3.1: Thread-Safe LRU Cache
**Difficulty:** Medium-Hard  
**Time:** 30-35 minutes

**Problem:**
Implement a thread-safe LRU (Least Recently Used) cache with the following requirements:
- Generic key-value support
- Configurable capacity
- O(1) get and put operations
- Thread-safe for concurrent access
- Optional TTL (Time To Live) support

**Expected Solution:**
```java
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class LRUCache<K, V> {
    private final int capacity;
    private final ConcurrentHashMap<K, Node<K, V>> cache;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private Node<K, V> head;
    private Node<K, V> tail;
    
    private static class Node<K, V> {
        K key;
        V value;
        long timestamp;
        Node<K, V> prev;
        Node<K, V> next;
        
        Node(K key, V value) {
            this.key = key;
            this.value = value;
            this.timestamp = System.currentTimeMillis();
        }
    }
    
    public LRUCache(int capacity) {
        this.capacity = capacity;
        this.cache = new ConcurrentHashMap<>(capacity);
        
        // Initialize dummy head and tail
        this.head = new Node<>(null, null);
        this.tail = new Node<>(null, null);
        head.next = tail;
        tail.prev = head;
    }
    
    public V get(K key) {
        Node<K, V> node = cache.get(key);
        if (node == null) {
            return null;
        }
        
        // Move to head (most recently used)
        lock.writeLock().lock();
        try {
            moveToHead(node);
            return node.value;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    public void put(K key, V value) {
        Node<K, V> existing = cache.get(key);
        
        lock.writeLock().lock();
        try {
            if (existing != null) {
                existing.value = value;
                existing.timestamp = System.currentTimeMillis();
                moveToHead(existing);
            } else {
                Node<K, V> newNode = new Node<>(key, value);
                
                if (cache.size() >= capacity) {
                    // Remove least recently used
                    Node<K, V> tail = removeTail();
                    cache.remove(tail.key);
                }
                
                cache.put(key, newNode);
                addToHead(newNode);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    private void addToHead(Node<K, V> node) {
        node.prev = head;
        node.next = head.next;
        head.next.prev = node;
        head.next = node;
    }
    
    private void removeNode(Node<K, V> node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }
    
    private void moveToHead(Node<K, V> node) {
        removeNode(node);
        addToHead(node);
    }
    
    private Node<K, V> removeTail() {
        Node<K, V> lastNode = tail.prev;
        removeNode(lastNode);
        return lastNode;
    }
    
    public int size() {
        return cache.size();
    }
}
```

**Key Points to Assess:**
- Understanding of LRU algorithm
- Proper synchronization strategy
- Doubly-linked list manipulation
- HashMap and linked list combination

#### Question 3.2: Concurrent Counter with Bucketing
**Difficulty:** Medium  
**Time:** 20-25 minutes

**Problem:**
Implement a high-performance concurrent counter that uses bucketing to reduce contention. The counter should support increment, decrement, and sum operations.

**Expected Solution:**
```java
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

public class ConcurrentCounter {
    private final AtomicLong[] buckets;
    private final int numBuckets;
    
    public ConcurrentCounter() {
        this.numBuckets = Runtime.getRuntime().availableProcessors() * 2;
        this.buckets = new AtomicLong[numBuckets];
        for (int i = 0; i < numBuckets; i++) {
            buckets[i] = new AtomicLong(0);
        }
    }
    
    public void increment() {
        getBucket().incrementAndGet();
    }
    
    public void decrement() {
        getBucket().decrementAndGet();
    }
    
    public void add(long value) {
        getBucket().addAndGet(value);
    }
    
    public long sum() {
        long total = 0;
        for (AtomicLong bucket : buckets) {
            total += bucket.get();
        }
        return total;
    }
    
    private AtomicLong getBucket() {
        int index = ThreadLocalRandom.current().nextInt(numBuckets);
        return buckets[index];
    }
    
    public void reset() {
        for (AtomicLong bucket : buckets) {
            bucket.set(0);
        }
    }
}
```

**Key Points to Assess:**
- Understanding of contention reduction techniques
- Proper use of `ThreadLocalRandom`
- Knowledge of cache line effects
- Trade-offs between accuracy and performance

### 4. Networking and I/O

#### Question 4.1: Non-blocking HTTP Client
**Difficulty:** Hard  
**Time:** 40-45 minutes

**Problem:**
Implement a non-blocking HTTP client using NIO that can handle multiple concurrent requests efficiently. Include connection pooling and timeout handling.

**Key Points to Assess:**
- Understanding of NIO concepts
- Selector and channel management
- Connection pooling strategies
- Timeout and error handling

#### Question 4.2: Custom Serialization Protocol
**Difficulty:** Medium-Hard  
**Time:** 30-35 minutes

**Problem:**
Design and implement a custom binary serialization protocol for a distributed system that needs to serialize/deserialize objects efficiently with version compatibility.

**Expected Solution:**
```java
import java.io.*;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

public class CustomSerializer {
    private static final byte VERSION = 1;
    private static final Map<Class<?>, Byte> typeMap = new HashMap<>();
    private static final Map<Byte, Class<?>> reverseTypeMap = new HashMap<>();
    
    static {
        typeMap.put(String.class, (byte) 1);
        typeMap.put(Integer.class, (byte) 2);
        typeMap.put(Long.class, (byte) 3);
        typeMap.put(Boolean.class, (byte) 4);
        
        typeMap.forEach((k, v) -> reverseTypeMap.put(v, k));
    }
    
    public static byte[] serialize(Object obj) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        
        // Write version
        dos.writeByte(VERSION);
        
        // Write type
        Byte typeId = typeMap.get(obj.getClass());
        if (typeId == null) {
            throw new IllegalArgumentException("Unsupported type: " + obj.getClass());
        }
        dos.writeByte(typeId);
        
        // Write data
        writeObject(dos, obj);
        
        return baos.toByteArray();
    }
    
    public static Object deserialize(byte[] data) throws IOException {
        ByteArrayInputStream bais = new ByteArrayInputStream(data);
        DataInputStream dis = new DataInputStream(bais);
        
        // Read version
        byte version = dis.readByte();
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported version: " + version);
        }
        
        // Read type
        byte typeId = dis.readByte();
        Class<?> type = reverseTypeMap.get(typeId);
        if (type == null) {
            throw new IllegalArgumentException("Unknown type id: " + typeId);
        }
        
        // Read data
        return readObject(dis, type);
    }
    
    private static void writeObject(DataOutputStream dos, Object obj) throws IOException {
        if (obj instanceof String) {
            dos.writeUTF((String) obj);
        } else if (obj instanceof Integer) {
            dos.writeInt((Integer) obj);
        } else if (obj instanceof Long) {
            dos.writeLong((Long) obj);
        } else if (obj instanceof Boolean) {
            dos.writeBoolean((Boolean) obj);
        }
    }
    
    private static Object readObject(DataInputStream dis, Class<?> type) throws IOException {
        if (type == String.class) {
            return dis.readUTF();
        } else if (type == Integer.class) {
            return dis.readInt();
        } else if (type == Long.class) {
            return dis.readLong();
        } else if (type == Boolean.class) {
            return dis.readBoolean();
        }
        throw new IllegalArgumentException("Unsupported type: " + type);
    }
}
```

**Key Points to Assess:**
- Binary protocol design
- Version compatibility handling
- Efficient serialization techniques
- Error handling and validation

### 5. Design Patterns for Distributed Systems

#### Question 5.1: Circuit Breaker Pattern
**Difficulty:** Medium-Hard  
**Time:** 30-35 minutes

**Problem:**
Implement a Circuit Breaker pattern that can wrap service calls and prevent cascading failures in a distributed system.

**Expected Solution:**
```java
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

public class CircuitBreaker<T> {
    private enum State {
        CLOSED, OPEN, HALF_OPEN
    }
    
    private final int failureThreshold;
    private final Duration timeout;
    private final AtomicInteger failureCount = new AtomicInteger(0);
    private final AtomicReference<State> state = new AtomicReference<>(State.CLOSED);
    private volatile Instant lastFailureTime;
    
    public CircuitBreaker(int failureThreshold, Duration timeout) {
        this.failureThreshold = failureThreshold;
        this.timeout = timeout;
    }
    
    public T execute(Supplier<T> operation) throws Exception {
        if (state.get() == State.OPEN) {
            if (Instant.now().isAfter(lastFailureTime.plus(timeout))) {
                state.set(State.HALF_OPEN);
            } else {
                throw new CircuitBreakerOpenException("Circuit breaker is OPEN");
            }
        }
        
        try {
            T result = operation.get();
            onSuccess();
            return result;
        } catch (Exception e) {
            onFailure();
            throw e;
        }
    }
    
    private void onSuccess() {
        failureCount.set(0);
        state.set(State.CLOSED);
    }
    
    private void onFailure() {
        int failures = failureCount.incrementAndGet();
        lastFailureTime = Instant.now();
        
        if (failures >= failureThreshold) {
            state.set(State.OPEN);
        }
    }
    
    public State getState() {
        return state.get();
    }
    
    public int getFailureCount() {
        return failureCount.get();
    }
}

class CircuitBreakerOpenException extends RuntimeException {
    public CircuitBreakerOpenException(String message) {
        super(message);
    }
}
```

**Key Points to Assess:**
- Understanding of circuit breaker states
- Proper atomic operations usage
- Time-based state transitions
- Exception handling strategy

#### Question 5.2: Event Sourcing Implementation
**Difficulty:** Hard  
**Time:** 45-50 minutes

**Problem:**
Implement a basic event sourcing system that can store and replay events to rebuild aggregate state.

**Key Points to Assess:**
- Event store design
- Aggregate reconstruction
- Snapshot optimization
- Concurrency handling

### 6. Performance Optimization

#### Question 6.1: Batch Processing Optimizer
**Difficulty:** Medium  
**Time:** 25-30 minutes

**Problem:**
Implement a batch processor that automatically optimizes batch sizes based on processing time and throughput metrics.

**Expected Solution:**
```java
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class AdaptiveBatchProcessor<T> {
    private final BlockingQueue<T> inputQueue = new LinkedBlockingQueue<>();
    private final Consumer<List<T>> batchProcessor;
    private final AtomicInteger currentBatchSize = new AtomicInteger(10);
    private final int minBatchSize;
    private final int maxBatchSize;
    private volatile boolean running = true;
    
    private long totalProcessingTime = 0;
    private int batchesProcessed = 0;
    private double targetThroughput = 1000; // items per second
    
    public AdaptiveBatchProcessor(Consumer<List<T>> batchProcessor, 
                                 int minBatchSize, int maxBatchSize) {
        this.batchProcessor = batchProcessor;
        this.minBatchSize = minBatchSize;
        this.maxBatchSize = maxBatchSize;
    }
    
    public void submit(T item) {
        if (running) {
            inputQueue.offer(item);
        }
    }
    
    public void start() {
        Thread processorThread = new Thread(this::processLoop);
        processorThread.setDaemon(true);
        processorThread.start();
    }
    
    private void processLoop() {
        while (running || !inputQueue.isEmpty()) {
            try {
                List<T> batch = collectBatch();
                if (!batch.isEmpty()) {
                    processBatch(batch);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }
    
    private List<T> collectBatch() throws InterruptedException {
        List<T> batch = new ArrayList<>();
        int batchSize = currentBatchSize.get();
        
        // Wait for at least one item
        T first = inputQueue.take();
        batch.add(first);
        
        // Collect up to batchSize items
        for (int i = 1; i < batchSize; i++) {
            T item = inputQueue.poll();
            if (item == null) break;
            batch.add(item);
        }
        
        return batch;
    }
    
    private void processBatch(List<T> batch) {
        long startTime = System.nanoTime();
        
        try {
            batchProcessor.accept(batch);
        } finally {
            long processingTime = System.nanoTime() - startTime;
            updateMetrics(batch.size(), processingTime);
            optimizeBatchSize();
        }
    }
    
    private void updateMetrics(int batchSize, long processingTime) {
        totalProcessingTime += processingTime;
        batchesProcessed++;
        
        // Calculate current throughput
        double avgProcessingTime = (double) totalProcessingTime / batchesProcessed;
        double currentThroughput = (1_000_000_000.0 * batchSize) / avgProcessingTime;
        
        // Adjust batch size based on throughput
        if (currentThroughput < targetThroughput * 0.9) {
            // Increase batch size if throughput is low
            int newSize = Math.min(maxBatchSize, 
                                 (int) (currentBatchSize.get() * 1.1));
            currentBatchSize.set(newSize);
        } else if (currentThroughput > targetThroughput * 1.1) {
            // Decrease batch size if throughput is too high (might indicate resource contention)
            int newSize = Math.max(minBatchSize, 
                                 (int) (currentBatchSize.get() * 0.9));
            currentBatchSize.set(newSize);
        }
    }
    
    private void optimizeBatchSize() {
        // Additional optimization logic can be added here
        // For example, considering queue size, system load, etc.
    }
    
    public void shutdown() {
        running = false;
    }
    
    public int getCurrentBatchSize() {
        return currentBatchSize.get();
    }
    
    public double getAverageThroughput() {
        if (batchesProcessed == 0) return 0;
        double avgProcessingTime = (double) totalProcessingTime / batchesProcessed;
        return 1_000_000_000.0 / avgProcessingTime;
    }
}
```

**Key Points to Assess:**
- Adaptive algorithm design
- Performance metrics collection
- Thread-safe operations
- Resource optimization strategies

## Interview Guidelines

### Evaluation Criteria

1. **Code Quality (25%)**
   - Clean, readable code
   - Proper naming conventions
   - Appropriate comments
   - Error handling

2. **Correctness (25%)**
   - Functional requirements met
   - Edge cases handled
   - Thread safety where required

3. **Performance Awareness (20%)**
   - Understanding of time/space complexity
   - Optimization opportunities identified
   - Scalability considerations

4. **Distributed Systems Knowledge (20%)**
   - Understanding of concurrency issues
   - Network and I/O considerations
   - Fault tolerance patterns

5. **Problem-Solving Approach (10%)**
   - Systematic thinking
   - Question clarification
   - Trade-off analysis

### Recommended Question Selection

**For 1-hour interview:**
- Choose 2-3 questions from different categories
- Start with medium difficulty
- Include at least one concurrency question

**For 2-hour interview:**
- Choose 4-5 questions covering all categories
- Include one hard question
- Allow time for discussion and optimization

### Follow-up Questions

For each coding question, consider asking:
1. "How would you test this code?"
2. "What are the potential failure modes?"
3. "How would this scale to handle 10x more load?"
4. "What metrics would you monitor in production?"
5. "How would you modify this for a distributed environment?"

### Red Flags

- Not considering thread safety in concurrent scenarios
- Poor exception handling
- No consideration for resource cleanup
- Unable to explain time/space complexity
- Hardcoded values without explanation
- No validation of inputs

### Green Flags

- Asks clarifying questions
- Considers edge cases proactively
- Discusses trade-offs
- Mentions testing strategies
- Shows awareness of production concerns
- Demonstrates knowledge of Java best practices