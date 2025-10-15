package solutions;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.ArrayList;
import java.util.List;

/**
 * Production-Ready Producer-Consumer Implementation
 * 
 * Features:
 * - Bounded buffer with backpressure handling
 * - Multiple producers and consumers
 * - Graceful shutdown mechanism
 * - Comprehensive metrics tracking
 * - Poison pill pattern for termination
 * - Error handling and recovery
 * 
 * This demonstrates understanding of:
 * - Concurrent data structures
 * - Thread lifecycle management
 * - Graceful shutdown patterns
 * - Production monitoring
 */
public class ProducerConsumerSystem<T> {
    
    private final BlockingQueue<Message<T>> queue;
    private final List<Producer<T>> producers;
    private final List<Consumer<T>> consumers;
    private final ExecutorService executorService;
    private final AtomicBoolean isShutdown;
    private final Metrics metrics;
    private final int queueCapacity;
    
    public ProducerConsumerSystem(int queueCapacity, int producerCount, 
                                   int consumerCount, MessageProcessor<T> processor) {
        this.queueCapacity = queueCapacity;
        this.queue = new LinkedBlockingQueue<>(queueCapacity);
        this.producers = new ArrayList<>(producerCount);
        this.consumers = new ArrayList<>(consumerCount);
        this.executorService = Executors.newFixedThreadPool(
            producerCount + consumerCount,
            new ThreadFactory() {
                private final AtomicLong threadCount = new AtomicLong(0);
                
                @Override
                public Thread newThread(Runnable r) {
                    Thread thread = new Thread(r);
                    thread.setName("ProducerConsumer-" + threadCount.getAndIncrement());
                    thread.setUncaughtExceptionHandler((t, e) -> {
                        System.err.println("Uncaught exception in thread " + t.getName());
                        e.printStackTrace();
                        metrics.recordError();
                    });
                    return thread;
                }
            }
        );
        this.isShutdown = new AtomicBoolean(false);
        this.metrics = new Metrics();
        
        // Initialize consumers
        for (int i = 0; i < consumerCount; i++) {
            consumers.add(new Consumer<>(i, queue, processor, metrics, isShutdown));
        }
    }
    
    /**
     * Start the system
     */
    public void start() {
        if (isShutdown.get()) {
            throw new IllegalStateException("System is already shutdown");
        }
        
        // Start all producers
        for (Producer<T> producer : producers) {
            executorService.submit(producer);
        }
        
        // Start all consumers
        for (Consumer<T> consumer : consumers) {
            executorService.submit(consumer);
        }
        
        System.out.println("ProducerConsumer system started with " + 
            producers.size() + " producers and " + 
            consumers.size() + " consumers");
    }
    
    /**
     * Register a producer with data source
     */
    public void registerProducer(MessageSource<T> source) {
        if (isShutdown.get()) {
            throw new IllegalStateException("System is shutdown");
        }
        producers.add(new Producer<>(producers.size(), queue, source, 
                                    metrics, isShutdown, queueCapacity));
    }
    
    /**
     * Graceful shutdown with timeout
     */
    public void shutdown(long timeoutSeconds) throws InterruptedException {
        if (!isShutdown.compareAndSet(false, true)) {
            return; // Already shutdown
        }
        
        System.out.println("Initiating graceful shutdown...");
        
        // Send poison pills to stop consumers
        for (int i = 0; i < consumers.size(); i++) {
            try {
                queue.put(new Message<>(null, true));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Interrupted while sending poison pill");
            }
        }
        
        // Shutdown executor and wait for completion
        executorService.shutdown();
        if (!executorService.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
            System.err.println("Executor did not terminate in time, forcing shutdown");
            List<Runnable> pending = executorService.shutdownNow();
            System.err.println("Pending tasks: " + pending.size());
        }
        
        System.out.println("Shutdown complete");
        printMetrics();
    }
    
    /**
     * Force shutdown immediately
     */
    public void shutdownNow() {
        isShutdown.set(true);
        executorService.shutdownNow();
        queue.clear();
    }
    
    /**
     * Get current queue size
     */
    public int getQueueSize() {
        return queue.size();
    }
    
    /**
     * Get system metrics
     */
    public Metrics getMetrics() {
        return metrics;
    }
    
    /**
     * Print metrics summary
     */
    public void printMetrics() {
        System.out.println("\n=== System Metrics ===");
        System.out.println("Items Produced: " + metrics.getItemsProduced());
        System.out.println("Items Consumed: " + metrics.getItemsConsumed());
        System.out.println("Items Failed: " + metrics.getItemsFailed());
        System.out.println("Items Rejected: " + metrics.getItemsRejected());
        System.out.println("Current Queue Size: " + getQueueSize());
        System.out.println("Avg Processing Time: " + 
            String.format("%.2f ms", metrics.getAverageProcessingTimeMs()));
        System.out.println("Throughput: " + 
            String.format("%.2f items/sec", metrics.getThroughput()));
        System.out.println("Error Rate: " + 
            String.format("%.2f%%", metrics.getErrorRate() * 100));
    }
    
    /**
     * Message wrapper with metadata
     */
    private static class Message<T> {
        final T data;
        final boolean isPoisonPill;
        final long timestamp;
        
        Message(T data, boolean isPoisonPill) {
            this.data = data;
            this.isPoisonPill = isPoisonPill;
            this.timestamp = System.currentTimeMillis();
        }
    }
    
    /**
     * Producer thread
     */
    private static class Producer<T> implements Runnable {
        private final int id;
        private final BlockingQueue<Message<T>> queue;
        private final MessageSource<T> source;
        private final Metrics metrics;
        private final AtomicBoolean isShutdown;
        private final int queueCapacity;
        
        Producer(int id, BlockingQueue<Message<T>> queue, MessageSource<T> source,
                Metrics metrics, AtomicBoolean isShutdown, int queueCapacity) {
            this.id = id;
            this.queue = queue;
            this.source = source;
            this.metrics = metrics;
            this.isShutdown = isShutdown;
            this.queueCapacity = queueCapacity;
        }
        
        @Override
        public void run() {
            System.out.println("Producer-" + id + " started");
            
            while (!isShutdown.get() && !Thread.currentThread().isInterrupted()) {
                try {
                    T data = source.produce();
                    if (data == null) {
                        continue; // No data available
                    }
                    
                    // Check if queue is getting full (backpressure)
                    if (queue.size() > queueCapacity * 0.9) {
                        metrics.recordBackpressure();
                        // Could implement exponential backoff here
                        Thread.sleep(100);
                    }
                    
                    boolean added = queue.offer(new Message<>(data, false), 
                                               5, TimeUnit.SECONDS);
                    if (added) {
                        metrics.recordProduced();
                    } else {
                        // Queue is full, reject the message
                        metrics.recordRejected();
                        System.err.println("Producer-" + id + 
                            " rejected message due to full queue");
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.out.println("Producer-" + id + " interrupted");
                    break;
                } catch (Exception e) {
                    System.err.println("Producer-" + id + " error: " + e.getMessage());
                    metrics.recordError();
                    // Continue processing
                }
            }
            
            System.out.println("Producer-" + id + " stopped");
        }
    }
    
    /**
     * Consumer thread
     */
    private static class Consumer<T> implements Runnable {
        private final int id;
        private final BlockingQueue<Message<T>> queue;
        private final MessageProcessor<T> processor;
        private final Metrics metrics;
        private final AtomicBoolean isShutdown;
        
        Consumer(int id, BlockingQueue<Message<T>> queue, 
                MessageProcessor<T> processor, Metrics metrics,
                AtomicBoolean isShutdown) {
            this.id = id;
            this.queue = queue;
            this.processor = processor;
            this.metrics = metrics;
            this.isShutdown = isShutdown;
        }
        
        @Override
        public void run() {
            System.out.println("Consumer-" + id + " started");
            
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Message<T> message = queue.poll(1, TimeUnit.SECONDS);
                    
                    if (message == null) {
                        // No message available, continue waiting
                        if (isShutdown.get() && queue.isEmpty()) {
                            break; // Graceful shutdown
                        }
                        continue;
                    }
                    
                    // Check for poison pill
                    if (message.isPoisonPill) {
                        System.out.println("Consumer-" + id + " received poison pill");
                        break;
                    }
                    
                    // Process message
                    long startTime = System.nanoTime();
                    try {
                        processor.process(message.data);
                        long duration = System.nanoTime() - startTime;
                        metrics.recordConsumed(duration);
                    } catch (Exception e) {
                        System.err.println("Consumer-" + id + 
                            " failed to process message: " + e.getMessage());
                        metrics.recordFailed();
                        // Could implement retry logic here
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    System.out.println("Consumer-" + id + " interrupted");
                    break;
                }
            }
            
            System.out.println("Consumer-" + id + " stopped");
        }
    }
    
    /**
     * Metrics tracking
     */
    public static class Metrics {
        private final AtomicLong itemsProduced = new AtomicLong(0);
        private final AtomicLong itemsConsumed = new AtomicLong(0);
        private final AtomicLong itemsFailed = new AtomicLong(0);
        private final AtomicLong itemsRejected = new AtomicLong(0);
        private final AtomicLong backpressureEvents = new AtomicLong(0);
        private final AtomicLong totalProcessingTimeNanos = new AtomicLong(0);
        private final AtomicLong errors = new AtomicLong(0);
        private final long startTime = System.currentTimeMillis();
        
        void recordProduced() {
            itemsProduced.incrementAndGet();
        }
        
        void recordConsumed(long durationNanos) {
            itemsConsumed.incrementAndGet();
            totalProcessingTimeNanos.addAndGet(durationNanos);
        }
        
        void recordFailed() {
            itemsFailed.incrementAndGet();
        }
        
        void recordRejected() {
            itemsRejected.incrementAndGet();
        }
        
        void recordBackpressure() {
            backpressureEvents.incrementAndGet();
        }
        
        void recordError() {
            errors.incrementAndGet();
        }
        
        public long getItemsProduced() {
            return itemsProduced.get();
        }
        
        public long getItemsConsumed() {
            return itemsConsumed.get();
        }
        
        public long getItemsFailed() {
            return itemsFailed.get();
        }
        
        public long getItemsRejected() {
            return itemsRejected.get();
        }
        
        public double getAverageProcessingTimeMs() {
            long consumed = itemsConsumed.get();
            if (consumed == 0) return 0;
            return totalProcessingTimeNanos.get() / 1_000_000.0 / consumed;
        }
        
        public double getThroughput() {
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed == 0) return 0;
            return itemsConsumed.get() * 1000.0 / elapsed;
        }
        
        public double getErrorRate() {
            long total = itemsConsumed.get() + itemsFailed.get();
            if (total == 0) return 0;
            return (double) itemsFailed.get() / total;
        }
    }
    
    /**
     * Interface for message source (producer logic)
     */
    public interface MessageSource<T> {
        T produce() throws Exception;
    }
    
    /**
     * Interface for message processor (consumer logic)
     */
    public interface MessageProcessor<T> {
        void process(T message) throws Exception;
    }
}

/**
 * USAGE EXAMPLE
 */
class ProducerConsumerExample {
    
    public static void main(String[] args) throws Exception {
        // Define message processor
        ProducerConsumerSystem.MessageProcessor<String> processor = message -> {
            // Simulate processing
            Thread.sleep(100);
            System.out.println("Processed: " + message);
        };
        
        // Create system
        ProducerConsumerSystem<String> system = new ProducerConsumerSystem<>(
            100,  // queue capacity
            3,    // producer count
            5,    // consumer count
            processor
        );
        
        // Register producers
        for (int i = 0; i < 3; i++) {
            final int producerId = i;
            system.registerProducer(() -> {
                // Simulate message generation
                Thread.sleep(50);
                return "Message-" + producerId + "-" + System.currentTimeMillis();
            });
        }
        
        // Start system
        system.start();
        
        // Let it run for a while
        Thread.sleep(10000);
        
        // Graceful shutdown
        system.shutdown(30);
    }
}

/**
 * EVALUATION CRITERIA:
 * 
 * Excellent (Senior Level):
 * - Proper use of BlockingQueue
 * - Graceful shutdown with poison pill pattern
 * - Comprehensive metrics and monitoring
 * - Backpressure handling
 * - Custom ThreadFactory with uncaught exception handler
 * - Timeout handling
 * - Thread interruption handled correctly
 * - Production-ready error handling
 * - Discusses scaling across multiple JVMs (Kafka, RabbitMQ)
 * - Mentions dead letter queue
 * 
 * Good (Mid Level):
 * - Basic producer-consumer working
 * - Uses BlockingQueue correctly
 * - Some form of shutdown
 * - Basic error handling
 * 
 * Needs Improvement:
 * - Uses wait/notify instead of concurrent utilities
 * - No graceful shutdown
 * - Doesn't handle interruption
 * - No metrics or monitoring
 * - Thread leaks
 * - No backpressure handling
 * 
 * Follow-up Discussion Points:
 * 1. How would you scale this across multiple JVMs?
 * 2. What if messages need to be persisted?
 * 3. How to handle message ordering guarantees?
 * 4. What about exactly-once processing?
 * 5. How to implement priority queue?
 * 6. Dead letter queue for failed messages?
 * 7. How to implement message retry with exponential backoff?
 * 8. Monitoring and alerting strategy?
 * 9. Compare with Kafka, RabbitMQ, ActiveMQ
 * 10. How to handle burst traffic?
 */
