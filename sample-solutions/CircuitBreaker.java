package solutions;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Circuit Breaker Pattern Implementation
 * 
 * Prevents cascading failures in distributed systems by failing fast
 * when a service is experiencing issues.
 * 
 * States:
 * - CLOSED: Normal operation, requests pass through
 * - OPEN: Service is down, requests fail immediately
 * - HALF_OPEN: Testing if service recovered, limited requests allowed
 * 
 * State Transitions:
 * CLOSED -> OPEN: When failure threshold exceeded
 * OPEN -> HALF_OPEN: After timeout period
 * HALF_OPEN -> CLOSED: When success threshold met
 * HALF_OPEN -> OPEN: When failure occurs
 */
public class CircuitBreaker {
    
    private final String name;
    private final int failureThreshold;
    private final int successThreshold;
    private final Duration timeout;
    private final AtomicReference<State> state;
    private final AtomicInteger failureCount;
    private final AtomicInteger successCount;
    private final AtomicLong lastFailureTime;
    private final CircuitBreakerMetrics metrics;
    
    public CircuitBreaker(String name, CircuitBreakerConfig config) {
        this.name = name;
        this.failureThreshold = config.failureThreshold;
        this.successThreshold = config.successThreshold;
        this.timeout = config.timeout;
        this.state = new AtomicReference<>(State.CLOSED);
        this.failureCount = new AtomicInteger(0);
        this.successCount = new AtomicInteger(0);
        this.lastFailureTime = new AtomicLong(0);
        this.metrics = new CircuitBreakerMetrics();
    }
    
    /**
     * Execute operation with circuit breaker protection
     * 
     * @param operation The operation to execute
     * @return Result of the operation
     * @throws Exception if operation fails or circuit is open
     */
    public <T> T execute(Supplier<T> operation) throws Exception {
        // Check if we should allow this request
        if (!canExecute()) {
            metrics.recordRejection();
            throw new CircuitBreakerOpenException(
                "Circuit breaker is OPEN for: " + name);
        }
        
        long startTime = System.nanoTime();
        try {
            T result = operation.get();
            onSuccess(System.nanoTime() - startTime);
            return result;
        } catch (Exception e) {
            onFailure(System.nanoTime() - startTime);
            throw e;
        }
    }
    
    /**
     * Execute operation with fallback
     */
    public <T> T executeWithFallback(Supplier<T> operation, Supplier<T> fallback) {
        try {
            return execute(operation);
        } catch (Exception e) {
            metrics.recordFallback();
            return fallback.get();
        }
    }
    
    /**
     * Check if request can be executed based on current state
     */
    private boolean canExecute() {
        State currentState = state.get();
        
        switch (currentState) {
            case CLOSED:
                return true;
                
            case OPEN:
                // Check if timeout has elapsed
                if (hasTimeoutElapsed()) {
                    // Attempt to transition to HALF_OPEN
                    if (state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                        resetCounts();
                        metrics.recordStateChange(State.HALF_OPEN);
                        return true;
                    }
                }
                return false;
                
            case HALF_OPEN:
                // Allow limited requests in HALF_OPEN state
                // Only one request at a time for simplicity
                return successCount.get() < successThreshold;
                
            default:
                return false;
        }
    }
    
    /**
     * Handle successful operation
     */
    private void onSuccess(long durationNanos) {
        metrics.recordSuccess(durationNanos);
        
        State currentState = state.get();
        if (currentState == State.HALF_OPEN) {
            int successes = successCount.incrementAndGet();
            if (successes >= successThreshold) {
                // Transition to CLOSED
                if (state.compareAndSet(State.HALF_OPEN, State.CLOSED)) {
                    resetCounts();
                    metrics.recordStateChange(State.CLOSED);
                }
            }
        } else if (currentState == State.CLOSED) {
            // Reset failure count on successful request
            failureCount.set(0);
        }
    }
    
    /**
     * Handle failed operation
     */
    private void onFailure(long durationNanos) {
        metrics.recordFailure(durationNanos);
        lastFailureTime.set(System.currentTimeMillis());
        
        State currentState = state.get();
        if (currentState == State.HALF_OPEN) {
            // Any failure in HALF_OPEN goes back to OPEN
            if (state.compareAndSet(State.HALF_OPEN, State.OPEN)) {
                metrics.recordStateChange(State.OPEN);
            }
        } else if (currentState == State.CLOSED) {
            int failures = failureCount.incrementAndGet();
            if (failures >= failureThreshold) {
                // Transition to OPEN
                if (state.compareAndSet(State.CLOSED, State.OPEN)) {
                    metrics.recordStateChange(State.OPEN);
                }
            }
        }
    }
    
    /**
     * Check if timeout period has elapsed since last failure
     */
    private boolean hasTimeoutElapsed() {
        long lastFailure = lastFailureTime.get();
        if (lastFailure == 0) {
            return false;
        }
        long elapsed = System.currentTimeMillis() - lastFailure;
        return elapsed >= timeout.toMillis();
    }
    
    /**
     * Reset counters
     */
    private void resetCounts() {
        failureCount.set(0);
        successCount.set(0);
    }
    
    /**
     * Get current state
     */
    public State getState() {
        return state.get();
    }
    
    /**
     * Get metrics
     */
    public CircuitBreakerMetrics getMetrics() {
        return metrics;
    }
    
    /**
     * Force open the circuit (for testing or manual intervention)
     */
    public void forceOpen() {
        state.set(State.OPEN);
        metrics.recordStateChange(State.OPEN);
    }
    
    /**
     * Reset circuit breaker
     */
    public void reset() {
        state.set(State.CLOSED);
        resetCounts();
        lastFailureTime.set(0);
        metrics.reset();
    }
    
    /**
     * Circuit Breaker States
     */
    public enum State {
        CLOSED,     // Normal operation
        OPEN,       // Failing fast
        HALF_OPEN   // Testing recovery
    }
    
    /**
     * Configuration class
     */
    public static class CircuitBreakerConfig {
        private int failureThreshold = 5;
        private int successThreshold = 2;
        private Duration timeout = Duration.ofSeconds(60);
        
        public CircuitBreakerConfig failureThreshold(int threshold) {
            this.failureThreshold = threshold;
            return this;
        }
        
        public CircuitBreakerConfig successThreshold(int threshold) {
            this.successThreshold = threshold;
            return this;
        }
        
        public CircuitBreakerConfig timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }
    }
    
    /**
     * Metrics tracking
     */
    public static class CircuitBreakerMetrics {
        private final AtomicLong successCount = new AtomicLong(0);
        private final AtomicLong failureCount = new AtomicLong(0);
        private final AtomicLong rejectionCount = new AtomicLong(0);
        private final AtomicLong fallbackCount = new AtomicLong(0);
        private final AtomicLong totalDurationNanos = new AtomicLong(0);
        
        void recordSuccess(long durationNanos) {
            successCount.incrementAndGet();
            totalDurationNanos.addAndGet(durationNanos);
        }
        
        void recordFailure(long durationNanos) {
            failureCount.incrementAndGet();
            totalDurationNanos.addAndGet(durationNanos);
        }
        
        void recordRejection() {
            rejectionCount.incrementAndGet();
        }
        
        void recordFallback() {
            fallbackCount.incrementAndGet();
        }
        
        void recordStateChange(State newState) {
            // Could integrate with monitoring system here
            System.out.println("Circuit breaker state changed to: " + newState);
        }
        
        public long getSuccessCount() {
            return successCount.get();
        }
        
        public long getFailureCount() {
            return failureCount.get();
        }
        
        public long getRejectionCount() {
            return rejectionCount.get();
        }
        
        public long getFallbackCount() {
            return fallbackCount.get();
        }
        
        public double getAverageDurationMs() {
            long total = successCount.get() + failureCount.get();
            if (total == 0) return 0;
            return totalDurationNanos.get() / 1_000_000.0 / total;
        }
        
        public double getErrorRate() {
            long total = successCount.get() + failureCount.get();
            if (total == 0) return 0;
            return (double) failureCount.get() / total;
        }
        
        void reset() {
            successCount.set(0);
            failureCount.set(0);
            rejectionCount.set(0);
            fallbackCount.set(0);
            totalDurationNanos.set(0);
        }
    }
    
    /**
     * Custom exception for open circuit
     */
    public static class CircuitBreakerOpenException extends RuntimeException {
        public CircuitBreakerOpenException(String message) {
            super(message);
        }
    }
}

/**
 * USAGE EXAMPLE
 */
class CircuitBreakerExample {
    
    public static void main(String[] args) throws Exception {
        // Create circuit breaker
        CircuitBreaker circuitBreaker = new CircuitBreaker(
            "payment-service",
            new CircuitBreaker.CircuitBreakerConfig()
                .failureThreshold(3)
                .successThreshold(2)
                .timeout(Duration.ofSeconds(5))
        );
        
        // Simulate service calls
        for (int i = 0; i < 10; i++) {
            try {
                String result = circuitBreaker.execute(() -> {
                    // Simulate flaky service
                    if (Math.random() < 0.7) {
                        throw new RuntimeException("Service unavailable");
                    }
                    return "Success";
                });
                System.out.println("Request " + i + ": " + result);
            } catch (Exception e) {
                System.out.println("Request " + i + ": " + e.getMessage());
            }
            
            System.out.println("State: " + circuitBreaker.getState());
            Thread.sleep(1000);
        }
        
        // Print metrics
        CircuitBreaker.CircuitBreakerMetrics metrics = circuitBreaker.getMetrics();
        System.out.println("\n=== Metrics ===");
        System.out.println("Success: " + metrics.getSuccessCount());
        System.out.println("Failures: " + metrics.getFailureCount());
        System.out.println("Rejections: " + metrics.getRejectionCount());
        System.out.println("Error Rate: " + metrics.getErrorRate());
    }
}

/**
 * ADVANCED: Circuit Breaker Registry for managing multiple circuit breakers
 */
class CircuitBreakerRegistry {
    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();
    private final CircuitBreaker.CircuitBreakerConfig defaultConfig;
    
    public CircuitBreakerRegistry(CircuitBreaker.CircuitBreakerConfig defaultConfig) {
        this.defaultConfig = defaultConfig;
    }
    
    public CircuitBreaker getOrCreate(String name) {
        return breakers.computeIfAbsent(name, 
            key -> new CircuitBreaker(key, defaultConfig));
    }
    
    public CircuitBreaker getOrCreate(String name, CircuitBreaker.CircuitBreakerConfig config) {
        return breakers.computeIfAbsent(name, 
            key -> new CircuitBreaker(key, config));
    }
    
    public Map<String, CircuitBreaker.State> getAllStates() {
        Map<String, CircuitBreaker.State> states = new HashMap<>();
        breakers.forEach((name, breaker) -> states.put(name, breaker.getState()));
        return states;
    }
}

/**
 * EVALUATION CRITERIA:
 * 
 * Excellent (Senior Level):
 * - Correct state machine implementation
 * - Thread-safe using atomic operations
 * - Proper metrics and monitoring
 * - Configurable thresholds and timeouts
 * - Discusses integration with monitoring (Prometheus, Grafana)
 * - Mentions bulkhead pattern for resource isolation
 * - Talks about half-open state testing strategy
 * - Can explain retry vs circuit breaker differences
 * 
 * Good (Mid Level):
 * - Basic circuit breaker working
 * - State transitions correct
 * - Thread-safe implementation
 * - Some metrics tracking
 * 
 * Needs Improvement:
 * - Race conditions in state transitions
 * - Doesn't understand state machine
 * - No metrics or monitoring
 * - Missing half-open state
 * - Not thread-safe
 * 
 * Follow-up Discussion Points:
 * 1. Circuit breaker vs retry mechanism?
 * 2. How to integrate with service mesh (Istio)?
 * 3. How to monitor circuit breaker in production?
 * 4. What about bulkhead pattern?
 * 5. How to test circuit breaker behavior?
 * 6. Graceful degradation strategies?
 * 7. How to handle partial failures?
 * 8. Circuit breaker at which layer? (API Gateway, Service, Client?)
 */
