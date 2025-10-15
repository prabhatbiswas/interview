# Core Java Coding Questions for Distributed Systems

## Senior Software Development Engineer Assessment

This document contains hands-on coding questions designed to assess candidates for senior roles in building distributed, real-time, scalable systems using Java and microservices.

---

## Table of Contents
1. [Concurrency & Threading](#1-concurrency--threading)
2. [Collections & Data Structures](#2-collections--data-structures)
3. [Design Patterns for Distributed Systems](#3-design-patterns-for-distributed-systems)
4. [Memory Management & Performance](#4-memory-management--performance)
5. [Microservices Patterns](#5-microservices-patterns)
6. [System Design Coding Challenges](#6-system-design-coding-challenges)

---

## 1. Concurrency & Threading

### Question 1.1: Thread-Safe Cache Implementation
**Difficulty: Medium**

Implement a thread-safe LRU (Least Recently Used) cache with the following requirements:
- `get(key)`: Return the value if key exists, otherwise return null
- `put(key, value)`: Insert or update the value. When cache reaches capacity, evict the least recently used item
- Must be thread-safe for concurrent reads and writes
- Should have O(1) time complexity for both operations

**Follow-up Questions:**
- How would you optimize for high read throughput?
- What happens if the cache needs to handle 10,000 concurrent requests?
- How would you implement cache expiration (TTL)?

---

### Question 1.2: Producer-Consumer with Bounded Buffer
**Difficulty: Medium-Hard**

Implement a producer-consumer system with the following:
- Multiple producers adding items to a bounded queue
- Multiple consumers processing items from the queue
- Graceful shutdown mechanism
- Backpressure handling when queue is full
- Metrics tracking (items processed, queue size, throughput)

**Requirements:**
- Use appropriate concurrent data structures
- Implement proper thread coordination
- Handle edge cases (interruptions, shutdown)
- Make it production-ready with proper error handling

**Follow-up:**
- How would you handle poison pills?
- How would you scale this across multiple JVMs?

---

### Question 1.3: Rate Limiter Implementation
**Difficulty: Hard**

Implement a distributed rate limiter that limits the number of requests per user:
- Token bucket or sliding window algorithm
- Support different rate limits per user tier (basic: 100/min, premium: 1000/min)
- Thread-safe for concurrent access
- Should work across multiple application instances (distributed)

**Constraints:**
- Must handle 10,000 requests per second
- Minimal latency overhead
- Consider memory efficiency

**Follow-up:**
- How would you implement this in a microservices architecture?
- What if you need to rate limit across multiple data centers?
- How would you handle Redis/cache failures?

---

### Question 1.4: ReadWriteLock Optimization
**Difficulty: Medium**

You have a system where 95% of operations are reads and 5% are writes. Implement a custom read-write lock mechanism that:
- Allows multiple concurrent readers
- Ensures exclusive access for writers
- Prevents writer starvation
- Tracks lock statistics (wait time, contention)

**Follow-up:**
- Compare your implementation with `ReentrantReadWriteLock`
- When would you use `StampedLock` instead?
- How would you detect and resolve deadlocks?

---

## 2. Collections & Data Structures

### Question 2.1: Custom ConcurrentHashMap Implementation
**Difficulty: Hard**

Implement a simplified version of `ConcurrentHashMap` with:
- Segmented locking or lock-free approach
- `put(key, value)`, `get(key)`, `remove(key)` operations
- `putIfAbsent(key, value)` atomic operation
- Handle concurrent modifications

**Follow-up:**
- Explain the memory visibility guarantees
- How does your implementation compare to Java's ConcurrentHashMap?
- What happens during rehashing?

---

### Question 2.2: Time-Series Data Structure
**Difficulty: Medium-Hard**

Design and implement a data structure for storing time-series metrics:
- `record(timestamp, value)`: Record a metric at a given timestamp
- `getAverage(startTime, endTime)`: Get average value in time range
- `getMax(startTime, endTime)`: Get maximum value in time range
- Handle out-of-order insertions
- Memory efficient (support millions of data points)

**Constraints:**
- Must be thread-safe
- Query time complexity should be O(log n) or better
- Consider data retention policies

---

### Question 2.3: Distributed ID Generator
**Difficulty: Medium**

Implement a distributed unique ID generator (similar to Twitter Snowflake):
- Generate 64-bit unique IDs
- IDs should be roughly sortable by time
- Must work across multiple instances without coordination
- Thread-safe
- Generate at least 10,000 IDs per second per instance

**Structure suggestion:**
- Timestamp (41 bits)
- Machine ID (10 bits)
- Sequence number (12 bits)

**Follow-up:**
- How do you handle clock skew?
- What if machine IDs are exhausted?
- How would you test this?

---

## 3. Design Patterns for Distributed Systems

### Question 3.1: Circuit Breaker Pattern
**Difficulty: Medium**

Implement a Circuit Breaker for external service calls:
- States: CLOSED, OPEN, HALF_OPEN
- Configurable failure threshold and timeout
- Automatic state transitions
- Metrics and monitoring hooks
- Thread-safe implementation

**Requirements:**
```java
interface CircuitBreaker {
    <T> T execute(Supplier<T> operation) throws Exception;
    CircuitBreakerState getState();
    CircuitBreakerMetrics getMetrics();
}
```

**Follow-up:**
- How would you implement bulkhead pattern alongside circuit breaker?
- How to handle partial failures?
- Integration with monitoring systems (Prometheus, Grafana)?

---

### Question 3.2: Retry Mechanism with Exponential Backoff
**Difficulty: Medium**

Implement a robust retry mechanism:
- Configurable retry attempts
- Exponential backoff with jitter
- Retry only on specific exceptions
- Circuit breaker integration
- Timeout per attempt

**Requirements:**
- Support both synchronous and asynchronous operations
- Provide callbacks for retry events
- Thread-safe and reusable

**Follow-up:**
- How would you implement idempotency checks?
- What's the difference between retry and circuit breaker?
- How to avoid retry storms in distributed systems?

---

### Question 3.3: Event Sourcing Implementation
**Difficulty: Hard**

Implement a simple event sourcing system:
- `Event` base class with timestamp and type
- `EventStore` to persist events
- `AggregateRoot` to rebuild state from events
- Snapshot mechanism for optimization
- Handle concurrent writes

**Example Domain:** Bank Account
- Events: AccountCreated, MoneyDeposited, MoneyWithdrawn
- Maintain account balance by replaying events

**Follow-up:**
- How would you handle event schema evolution?
- What about event replay performance?
- How to implement CQRS alongside event sourcing?

---

## 4. Memory Management & Performance

### Question 4.1: Memory Leak Detection
**Difficulty: Medium**

Given this code with memory leaks, identify and fix them:

```java
public class CacheManager {
    private static final Map<String, Object> cache = new HashMap<>();
    private List<EventListener> listeners = new ArrayList<>();
    
    public void addToCache(String key, Object value) {
        cache.put(key, value);
    }
    
    public void registerListener(EventListener listener) {
        listeners.add(listener);
    }
    
    public void processRequest(Request request) {
        Thread thread = new Thread(() -> {
            // Long running operation
            heavyComputation(request);
        });
        thread.start();
    }
}
```

**Tasks:**
1. Identify all memory leaks
2. Fix the issues
3. Explain the root cause of each leak
4. Suggest tools to detect such leaks in production

---

### Question 4.2: Garbage Collection Tuning
**Difficulty: Medium**

You have a Java microservice that:
- Processes 10,000 requests/second
- Each request creates ~10KB of short-lived objects
- Experiencing frequent GC pauses affecting latency

**Tasks:**
1. Explain which GC algorithm you would choose and why
2. Provide JVM flags for optimal performance
3. How would you measure and monitor GC performance?
4. Design a heap dump analysis strategy

---

### Question 4.3: Object Pool Implementation
**Difficulty: Medium**

Implement a generic object pool to reduce GC pressure:
- Thread-safe object borrowing and returning
- Lazy initialization
- Maximum pool size
- Validation of objects before reuse
- Handle leaks (objects not returned)
- Metrics (pool size, wait time, utilization)

**Follow-up:**
- When should you use object pooling?
- Compare with connection pooling (HikariCP)
- How would you test pool under high concurrency?

---

## 5. Microservices Patterns

### Question 5.1: Service Discovery Client
**Difficulty: Medium-Hard**

Implement a simple service discovery client:
- Register service instances with health check
- Discover available instances of a service
- Client-side load balancing (round-robin, random, least-connections)
- Handle instance failures
- Caching with refresh mechanism

**Requirements:**
```java
interface ServiceRegistry {
    void register(ServiceInstance instance);
    void deregister(String serviceId);
    List<ServiceInstance> discover(String serviceName);
    ServiceInstance selectInstance(String serviceName);
}
```

**Follow-up:**
- How does this compare to Eureka/Consul?
- How would you handle network partitions?
- What about service mesh vs client-side discovery?

---

### Question 5.2: Distributed Tracing Context
**Difficulty: Medium**

Implement a distributed tracing context propagation:
- Generate and propagate trace ID across services
- Span creation with parent-child relationships
- Thread-safe context storage (using ThreadLocal or Context propagation)
- Baggage items (key-value pairs) propagation
- Integration points for logging

**Follow-up:**
- How does this relate to OpenTelemetry?
- What about async operations and context propagation?
- Performance impact of tracing?

---

### Question 5.3: Saga Pattern Implementation
**Difficulty: Hard**

Implement a choreography-based saga for a distributed transaction:

**Scenario:** E-commerce order placement
1. Reserve inventory
2. Process payment
3. Create shipment

Each step can fail and needs compensation:
- Unreserve inventory
- Refund payment
- Cancel shipment

**Requirements:**
- Event-driven architecture
- Compensation logic for each step
- Idempotency
- State persistence
- Handle partial failures

**Follow-up:**
- Choreography vs Orchestration - which is better when?
- How to handle timeout scenarios?
- What about saga monitoring and debugging?

---

## 6. System Design Coding Challenges

### Question 6.1: Distributed Job Scheduler
**Difficulty: Hard**

Design and implement a distributed job scheduler:
- Schedule jobs with cron expressions
- Distributed execution (only one instance runs the job)
- Leader election mechanism
- Job persistence and recovery
- Handle node failures

**Core Components:**
- Job definition and storage
- Trigger mechanism
- Distributed lock/coordination
- Execution tracking

**Follow-up:**
- How does this compare to Quartz scheduler?
- How to handle long-running jobs?
- What about dynamic job addition/removal?

---

### Question 6.2: Real-time Metrics Aggregation
**Difficulty: Hard**

Implement a system to aggregate metrics in real-time:
- Ingest metrics from multiple sources (1M events/second)
- Aggregate by time windows (1min, 5min, 1hour)
- Support multiple aggregation functions (sum, avg, min, max, percentiles)
- Query API for aggregated data
- Handle late-arriving data

**Constraints:**
- Low latency (< 100ms for ingestion)
- Memory efficient
- Thread-safe

**Follow-up:**
- How would you scale this to multiple nodes?
- What data structures would you use?
- How to handle exactly-once semantics?

---

### Question 6.3: Distributed Cache with Consistency
**Difficulty: Hard**

Implement a distributed cache layer:
- Multiple cache nodes
- Consistent hashing for key distribution
- Replication for fault tolerance
- Write-through or write-behind strategy
- Cache invalidation across nodes
- Handle node additions/removals

**Requirements:**
- Handle network partitions
- Provide eventual or strong consistency (candidate's choice)
- Implement cache warming
- Circuit breaker for backend calls

**Follow-up:**
- CAP theorem trade-offs in your design
- How to handle hotkeys?
- What about cache stampede?

---

## 7. Additional Practical Scenarios

### Question 7.1: Bulkhead Pattern
**Difficulty: Medium**

Implement a bulkhead pattern to isolate thread pools:
- Separate thread pools for different operations
- Configurable pool sizes
- Queue management
- Rejection policies
- Metrics and monitoring

**Follow-up:**
- When to use bulkhead vs rate limiting?
- How does this relate to reactive programming?

---

### Question 7.2: Idempotent Operation Framework
**Difficulty: Medium-Hard**

Implement a framework to make operations idempotent:
- Track operation IDs
- Detect duplicate requests
- Store operation results temporarily
- Handle concurrent duplicate requests
- Cleanup mechanism for old operations

**Follow-up:**
- How long should you store idempotency keys?
- What if storage (Redis) fails?
- Database-level vs application-level idempotency?

---

### Question 7.3: Health Check System
**Difficulty: Medium**

Implement a comprehensive health check system:
- Multiple health check types (liveness, readiness)
- Dependency health checks (database, cache, external services)
- Aggregate health status
- Circuit breaker integration
- Graceful degradation

**Requirements:**
```java
interface HealthChecker {
    HealthStatus check();
    boolean isHealthy();
    Map<String, HealthStatus> getDependencyHealth();
}
```

---

## Evaluation Criteria

### Code Quality (30%)
- Clean, readable code
- Proper error handling
- Edge case handling
- Testing approach

### Technical Depth (30%)
- Understanding of concurrency
- Knowledge of Java internals
- Distributed systems concepts
- Performance considerations

### Problem Solving (20%)
- Approach to solving the problem
- Trade-off analysis
- Scalability thinking
- Alternative solutions

### Communication (20%)
- Explaining thought process
- Asking clarifying questions
- Discussing trade-offs
- Responding to follow-ups

---

## Interview Recommendations

### Time Allocation
- **1-hour interview**: Pick 1-2 questions from different categories
- **2-hour interview**: 2-3 questions with deep dive into implementation
- **Take-home assignment**: One hard question (6.1, 6.2, or 6.3) with 3-4 days deadline

### Difficulty Mix
- Start with Medium question to build confidence
- Progress to Hard question to test limits
- Include follow-ups to assess depth

### Red Flags
- Cannot explain basic concurrency concepts
- No consideration for thread safety
- Ignores error handling
- Cannot discuss trade-offs
- Never used concurrent collections
- No experience with distributed systems challenges

### Green Flags
- Asks clarifying questions about requirements
- Discusses multiple approaches
- Considers performance implications
- Mentions testing strategy
- Aware of Java memory model
- Experience with production issues
- Knowledge of monitoring and observability

---

## Additional Resources for Interviewers

1. **Warm-up Questions** (5-10 minutes):
   - Explain happens-before relationship in Java
   - Difference between `synchronized` and `ReentrantLock`
   - When to use `ConcurrentHashMap` vs `Collections.synchronizedMap`
   - Explain volatile keyword
   - What is false sharing?

2. **Architecture Questions** (if time permits):
   - Design a distributed rate limiter
   - How to handle distributed transactions?
   - Explain CAP theorem with examples
   - How to achieve exactly-once processing?
   - Design a notification service for 1M users

3. **Troubleshooting Scenarios**:
   - Service experiencing high latency spikes
   - Memory leak in production
   - Thread pool exhaustion
   - Cascading failures in microservices
   - Database connection pool exhaustion

---

## Notes for Candidates

If you're preparing for this interview:

1. **Master the Fundamentals**:
   - Java concurrency utilities (`java.util.concurrent`)
   - JVM memory model and GC
   - Collection framework internals
   - Threading and synchronization

2. **Distributed Systems Knowledge**:
   - Consistency models
   - Consensus algorithms (basic understanding)
   - Failure scenarios
   - Network partitions

3. **Practical Experience**:
   - Have you solved production issues?
   - Designed scalable systems?
   - Implemented monitoring/alerting?
   - Handled incidents?

4. **Communication**:
   - Think out loud
   - Ask questions
   - Explain trade-offs
   - Be honest about what you don't know

Good luck! 🚀
