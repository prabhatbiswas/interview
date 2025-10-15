package solutions;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.TimeUnit;
import java.util.Map;

/**
 * Token Bucket Rate Limiter Implementation
 * 
 * This implementation uses the token bucket algorithm which allows for burst traffic
 * while maintaining an average rate limit.
 * 
 * Key Concepts:
 * - Each user has a bucket with a maximum capacity of tokens
 * - Tokens are refilled at a constant rate
 * - Each request consumes one token
 * - If no tokens available, request is rate-limited
 */
public class RateLimiter {
    
    private final Map<String, TokenBucket> buckets;
    private final long defaultRate; // tokens per second
    private final long defaultCapacity;
    
    public RateLimiter(long defaultRate, long defaultCapacity) {
        this.buckets = new ConcurrentHashMap<>();
        this.defaultRate = defaultRate;
        this.defaultCapacity = defaultCapacity;
    }
    
    /**
     * Try to acquire a permit for the given user
     * 
     * @param userId User identifier
     * @return true if request is allowed, false if rate limited
     */
    public boolean tryAcquire(String userId) {
        return tryAcquire(userId, 1);
    }
    
    /**
     * Try to acquire specified number of permits
     * 
     * @param userId User identifier
     * @param permits Number of permits to acquire
     * @return true if request is allowed, false if rate limited
     */
    public boolean tryAcquire(String userId, long permits) {
        TokenBucket bucket = buckets.computeIfAbsent(userId, 
            k -> new TokenBucket(defaultRate, defaultCapacity));
        return bucket.tryConsume(permits);
    }
    
    /**
     * Try to acquire with custom rate limits (for different user tiers)
     */
    public boolean tryAcquire(String userId, long rate, long capacity) {
        TokenBucket bucket = buckets.computeIfAbsent(userId, 
            k -> new TokenBucket(rate, capacity));
        return bucket.tryConsume(1);
    }
    
    /**
     * Get current token count for a user (for metrics/debugging)
     */
    public long getAvailableTokens(String userId) {
        TokenBucket bucket = buckets.get(userId);
        return bucket != null ? bucket.getAvailableTokens() : defaultCapacity;
    }
    
    /**
     * Clear rate limit data for a user
     */
    public void reset(String userId) {
        buckets.remove(userId);
    }
    
    /**
     * Clear all rate limit data
     */
    public void resetAll() {
        buckets.clear();
    }
    
    /**
     * Token Bucket implementation
     * Thread-safe using atomic operations
     */
    private static class TokenBucket {
        private final long capacity;
        private final long refillRate; // tokens per second
        private final AtomicLong tokens;
        private final AtomicLong lastRefillTimestamp;
        
        TokenBucket(long refillRate, long capacity) {
            this.capacity = capacity;
            this.refillRate = refillRate;
            this.tokens = new AtomicLong(capacity);
            this.lastRefillTimestamp = new AtomicLong(System.nanoTime());
        }
        
        boolean tryConsume(long tokensToConsume) {
            refill();
            
            // Try to consume tokens atomically
            long currentTokens;
            long newTokens;
            do {
                currentTokens = tokens.get();
                if (currentTokens < tokensToConsume) {
                    return false; // Not enough tokens
                }
                newTokens = currentTokens - tokensToConsume;
            } while (!tokens.compareAndSet(currentTokens, newTokens));
            
            return true;
        }
        
        private void refill() {
            long now = System.nanoTime();
            long lastRefill;
            long newTokens;
            
            do {
                lastRefill = lastRefillTimestamp.get();
                long elapsedTime = now - lastRefill;
                long tokensToAdd = (elapsedTime * refillRate) / TimeUnit.SECONDS.toNanos(1);
                
                if (tokensToAdd == 0) {
                    return; // Not enough time has passed
                }
                
                long currentTokens = tokens.get();
                newTokens = Math.min(capacity, currentTokens + tokensToAdd);
                
                // Update both tokens and timestamp atomically
                if (tokens.compareAndSet(currentTokens, newTokens)) {
                    lastRefillTimestamp.compareAndSet(lastRefill, now);
                    break;
                }
            } while (true);
        }
        
        long getAvailableTokens() {
            refill();
            return tokens.get();
        }
    }
}

/**
 * SLIDING WINDOW RATE LIMITER (Alternative Implementation)
 * More accurate but slightly more complex
 */
class SlidingWindowRateLimiter {
    
    private final Map<String, SlidingWindow> windows;
    private final long windowSizeMs;
    private final long maxRequests;
    
    public SlidingWindowRateLimiter(long windowSizeMs, long maxRequests) {
        this.windows = new ConcurrentHashMap<>();
        this.windowSizeMs = windowSizeMs;
        this.maxRequests = maxRequests;
    }
    
    public boolean tryAcquire(String userId) {
        SlidingWindow window = windows.computeIfAbsent(userId, 
            k -> new SlidingWindow(windowSizeMs, maxRequests));
        return window.allowRequest();
    }
    
    private static class SlidingWindow {
        private final long windowSizeMs;
        private final long maxRequests;
        private final Map<Long, AtomicLong> requestCounts;
        
        SlidingWindow(long windowSizeMs, long maxRequests) {
            this.windowSizeMs = windowSizeMs;
            this.maxRequests = maxRequests;
            this.requestCounts = new ConcurrentHashMap<>();
        }
        
        boolean allowRequest() {
            long now = System.currentTimeMillis();
            long windowStart = now - windowSizeMs;
            
            // Clean up old entries
            requestCounts.entrySet().removeIf(entry -> entry.getKey() < windowStart);
            
            // Count requests in current window
            long count = requestCounts.values().stream()
                .mapToLong(AtomicLong::get)
                .sum();
            
            if (count >= maxRequests) {
                return false;
            }
            
            // Record this request
            long currentSecond = now / 1000;
            requestCounts.computeIfAbsent(currentSecond, k -> new AtomicLong(0))
                .incrementAndGet();
            
            return true;
        }
    }
}

/**
 * DISTRIBUTED RATE LIMITER (Using Redis)
 * For microservices architecture
 */
interface DistributedRateLimiter {
    /**
     * Pseudo-code for Redis-based implementation:
     * 
     * KEYS[1] = rate_limit:{userId}
     * ARGV[1] = max_requests
     * ARGV[2] = window_size_seconds
     * 
     * Redis Lua Script:
     * local current = redis.call('INCR', KEYS[1])
     * if current == 1 then
     *     redis.call('EXPIRE', KEYS[1], ARGV[2])
     * end
     * if current > tonumber(ARGV[1]) then
     *     return 0
     * else
     *     return 1
     * end
     * 
     * Benefits:
     * - Atomic operations
     * - Works across multiple application instances
     * - Built-in expiration
     * - High performance
     * 
     * Considerations:
     * - Redis availability (use circuit breaker)
     * - Fallback strategy when Redis is down
     * - Network latency
     * - Cost of Redis calls
     */
    boolean tryAcquire(String userId);
}

/**
 * USAGE EXAMPLE
 */
class RateLimiterExample {
    
    public static void main(String[] args) throws InterruptedException {
        // Create rate limiter: 10 requests per second, burst capacity of 20
        RateLimiter limiter = new RateLimiter(10, 20);
        
        String userId = "user123";
        
        // Simulate burst traffic
        for (int i = 0; i < 30; i++) {
            boolean allowed = limiter.tryAcquire(userId);
            System.out.println("Request " + i + ": " + 
                (allowed ? "ALLOWED" : "RATE LIMITED"));
            
            if (!allowed) {
                // Could implement exponential backoff here
                Thread.sleep(100);
            }
        }
        
        // Wait for token refill
        Thread.sleep(2000);
        
        // Should be allowed again
        System.out.println("After waiting: " + 
            (limiter.tryAcquire(userId) ? "ALLOWED" : "RATE LIMITED"));
    }
}

/**
 * EVALUATION CRITERIA:
 * 
 * Excellent (Senior Level):
 * - Understands token bucket vs sliding window trade-offs
 * - Lock-free implementation using atomic operations
 * - Proper handling of time calculations
 * - Discusses distributed rate limiting (Redis/Hazelcast)
 * - Mentions monitoring and metrics
 * - Considers graceful degradation
 * - Talks about backpressure and circuit breakers
 * 
 * Good (Mid Level):
 * - Working rate limiter implementation
 * - Basic thread safety
 * - Token bucket algorithm implemented correctly
 * - Handles common cases
 * 
 * Needs Improvement:
 * - Race conditions in implementation
 * - Doesn't understand algorithms (token bucket, sliding window)
 * - No consideration for distributed systems
 * - Memory leaks (not cleaning old buckets)
 * 
 * Follow-up Discussion Points:
 * 1. Token bucket vs leaky bucket vs sliding window?
 * 2. How to implement distributed rate limiting?
 * 3. What if Redis goes down?
 * 4. How to handle different rate limits per user tier?
 * 5. Monitoring and alerting for rate limiting?
 * 6. How to test rate limiter?
 * 7. Rate limiting at API Gateway vs application level?
 * 8. How to handle rate limit headers (X-RateLimit-*)?
 */
