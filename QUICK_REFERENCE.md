# Quick Reference Guide for Interviewers

## 5-Minute Warm-Up Questions

These questions help assess baseline knowledge before diving into coding challenges.

### Concurrency Fundamentals

**Q: Explain the difference between `synchronized` and `ReentrantLock`**
- Expected: Reentrant lock offers more flexibility (try-lock, timed lock, interruptible lock), fairness policies, ability to check if locked
- Red flag: Cannot explain basic differences

**Q: What is the `volatile` keyword and when would you use it?**
- Expected: Visibility guarantee, prevents instruction reordering, use for flags/status variables
- Follow-up: Why not use volatile for counters? (Not atomic, need AtomicInteger)

**Q: What is happens-before relationship in Java?**
- Expected: Memory visibility guarantee, ordering constraints
- Examples: volatile writes, lock releases, thread start/join

**Q: Explain the difference between `Runnable` and `Callable`**
- Expected: Callable can return value and throw checked exceptions
- Follow-up: How to handle exceptions in Runnable?

**Q: What is false sharing and how do you prevent it?**
- Expected: CPU cache line contention, use `@Contended` or padding
- This is advanced - good indicator of deep knowledge

---

## Common Data Structure Questions (10 minutes each)

### HashMap vs ConcurrentHashMap

**Q: How does ConcurrentHashMap achieve thread-safety?**
- Expected (Java 8+): Lock striping, CAS operations, synchronized segments
- Follow-up: What's the complexity of put/get?
- Follow-up: What happens during resize?

**Q: When would you use `Collections.synchronizedMap()` vs `ConcurrentHashMap`?**
- Expected: ConcurrentHashMap is almost always better for concurrent access
- Follow-up: Compound operations need external synchronization

### BlockingQueue Variants

**Q: Differences between `LinkedBlockingQueue`, `ArrayBlockingQueue`, and `SynchronousQueue`**
- LinkedBlockingQueue: Optionally bounded, linked nodes, two locks
- ArrayBlockingQueue: Fixed size, single lock, better for fixed capacity
- SynchronousQueue: No capacity, direct handoff, good for thread coordination

---

## Quick Coding Challenges (15-20 minutes)

### 1. Thread-Safe Singleton
```
Implement a thread-safe singleton pattern
- Compare different approaches (double-checked locking, enum, static holder)
```

**Expected approaches:**
- Double-checked locking with volatile
- Enum singleton (best)
- Static inner class (initialization-on-demand holder)

---

### 2. Even-Odd Printer
```
Two threads: one prints even numbers, one prints odd numbers
Print in sequence: 1, 2, 3, 4, 5... up to N
```

**Looking for:**
- Proper synchronization (wait/notify or Lock/Condition)
- No busy waiting
- Correct termination

---

### 3. Deadlock Detection
```java
// Given this code, identify and fix the deadlock

public class BankAccount {
    private int balance;
    
    public synchronized void transfer(BankAccount to, int amount) {
        this.balance -= amount;
        synchronized(to) {
            to.balance += amount;
        }
    }
}
```

**Expected fix:**
- Lock ordering based on object hash or ID
- Use tryLock with timeout
- Single lock for all accounts

---

### 4. Implement CountDownLatch
```
Implement your own version of CountDownLatch
- countDown() method
- await() method
- Thread-safe
```

**Looking for:**
- Use of wait/notify or Lock/Condition
- Proper synchronization
- Count reaching zero handling

---

## Red Flag Scenarios

### Memory Leak Detection

**Show this code:**
```java
public class Cache {
    private static Map<String, byte[]> cache = new HashMap<>();
    
    public void addToCache(String key, byte[] data) {
        cache.put(key, data);
    }
}
```

**Q: What's wrong with this code?**
- Static cache never cleared
- No size limit
- No eviction policy
- Suggest: Use WeakHashMap, Guava Cache, or implement LRU

---

### Thread Pool Misuse

**Show this code:**
```java
ExecutorService executor = Executors.newCachedThreadPool();
for (int i = 0; i < 1_000_000; i++) {
    executor.submit(() -> {
        // some work
    });
}
```

**Q: What could go wrong?**
- CachedThreadPool can create unlimited threads
- OutOfMemoryError
- Better: Fixed thread pool with bounded queue
- Discuss rejection policies

---

## Distributed Systems Quick Checks

### CAP Theorem
**Q: Explain CAP theorem with real examples**
- Consistency, Availability, Partition tolerance
- Examples: Cassandra (AP), MongoDB (CP), PostgreSQL (CA)

### Eventual Consistency
**Q: What is eventual consistency? When is it acceptable?**
- Read your own writes problem
- Use cases: Social media feeds, view counts
- Not acceptable: Financial transactions, inventory

### Split Brain Problem
**Q: What is split brain and how do you prevent it?**
- Network partition causes multiple leaders
- Solution: Quorum, odd number of nodes, witness node

---

## Code Review Exercise (5-10 minutes)

Show poorly written code and ask candidate to review:

```java
public class UserService {
    private List<User> users = new ArrayList<>();
    
    public void addUser(User user) {
        users.add(user);
    }
    
    public User getUser(int index) {
        return users.get(index);
    }
    
    public void processUsers() {
        for (User user : users) {
            // Long running operation
            sendEmail(user);
        }
    }
}
```

**Issues to identify:**
1. Not thread-safe
2. No null checks
3. Potential ConcurrentModificationException
4. Blocking operation in loop
5. No error handling
6. Should use concurrent collection
7. Email sending should be async

---

## Microservices Pattern Questions

### Service Communication
**Q: REST vs gRPC vs Message Queue - when to use each?**
- REST: Simple, stateless, human-readable
- gRPC: High performance, streaming, strong typing
- Message Queue: Async, decoupling, fault tolerance

### Distributed Tracing
**Q: How would you trace a request across multiple services?**
- Trace ID propagation
- Correlation IDs in logs
- OpenTelemetry/Zipkin
- Log aggregation (ELK)

---

## Performance Troubleshooting

### High Latency
**Q: Your API is slow. How do you debug?**
1. Check metrics (latency percentiles, error rates)
2. Analyze thread dumps
3. Profile CPU/memory usage
4. Check database query performance
5. Network latency between services
6. Cache hit rates

### Memory Leak
**Q: How do you detect and fix memory leaks in production?**
1. Monitor heap usage over time
2. Analyze heap dumps
3. Look for growing collections
4. Check for thread leaks
5. Static references
6. Tools: VisualVM, JProfiler, MAT

### Thread Pool Exhaustion
**Q: All threads blocked, service not responding. What do you do?**
1. Thread dump analysis
2. Check database connections
3. External service timeouts
4. Deadlock detection
5. Increase pool size (temporary)
6. Add circuit breakers

---

## Testing Knowledge

**Q: How do you test concurrent code?**
- Unit tests with controlled threading
- Stress tests with many threads
- Property-based testing
- Tools: jcstress, Thread Weaver
- Deterministic execution testing

**Q: How do you test distributed systems?**
- Integration tests
- Chaos engineering
- Network partition simulation
- Service failure scenarios
- Eventual consistency testing

---

## Quick Assessment Matrix

Use this to rate candidates during interview:

| Area | Weak (1-2) | Average (3-4) | Strong (5-6) | Expert (7-8) |
|------|------------|---------------|--------------|--------------|
| **Concurrency** | Basic threading | Uses concurrent utils | Lock-free algos | Deep JMM knowledge |
| **Collections** | Knows basics | Uses concurrent collections | Understands internals | Can implement custom |
| **Distributed Systems** | Theoretical | Basic patterns | Production exp | Architecture design |
| **Problem Solving** | Needs guidance | Can solve with hints | Independent | Multiple approaches |
| **Code Quality** | Works but messy | Readable | Production-ready | Exemplary |
| **Communication** | Unclear | Adequate | Clear | Excellent |

**Scoring:**
- 35+: Exceptional (top 5%)
- 28-34: Strong senior
- 21-27: Solid senior
- 14-20: Mid-level
- <14: More junior

---

## Interview Flow Template

### Opening (5 min)
1. Brief introduction
2. Explain interview format
3. Set expectations (thinking out loud, asking questions)

### Warm-up (5-10 min)
- 2-3 fundamental questions
- Gauge baseline knowledge

### Main Coding Challenge (30-40 min)
- Present problem
- Allow clarification questions
- Guide when stuck
- Discuss optimizations

### Follow-ups (10-15 min)
- How to scale?
- How to monitor?
- Trade-offs discussion
- Alternative approaches

### Candidate Questions (5 min)
- Answer their questions
- Discuss team/technology

### Closing (2 min)
- Next steps
- Thank them

---

## Common Mistakes to Avoid as Interviewer

❌ **Don't:**
- Ask trick questions
- Interrupt candidate while thinking
- Focus only on perfect solution
- Ignore communication skills
- Make it adversarial
- Test obscure knowledge

✅ **Do:**
- Create comfortable environment
- Give hints when stuck
- Value thought process over perfect code
- Assess problem-solving approach
- Make it collaborative
- Test practical knowledge

---

## Calibration Notes

**Strong Signal (Hire):**
- Correct approach with minor guidance
- Asks good clarifying questions
- Considers edge cases
- Clean, readable code
- Can discuss trade-offs
- Has relevant experience

**Weak Signal (No Hire):**
- Needs excessive guidance
- Cannot explain basic concepts
- Ignores edge cases
- Messy, buggy code
- Cannot discuss alternatives
- Limited relevant experience

**Borderline:**
- Schedule another interview
- Try different question type
- Get second opinion

---

## Quick Links to Full Questions

**Easy Warm-up:**
- Thread-Safe Singleton
- Blocking Queue Implementation
- Reader-Writer Lock

**Medium (30-40 min):**
- [LRU Cache](CODING_QUESTIONS.md#question-11-thread-safe-cache-implementation)
- [Rate Limiter](CODING_QUESTIONS.md#question-13-rate-limiter-implementation)
- [Producer-Consumer](CODING_QUESTIONS.md#question-12-producer-consumer-with-bounded-buffer)

**Hard (45-60 min):**
- [Circuit Breaker](CODING_QUESTIONS.md#question-31-circuit-breaker-pattern)
- [Distributed Cache](CODING_QUESTIONS.md#question-63-distributed-cache-with-consistency)
- [Job Scheduler](CODING_QUESTIONS.md#question-61-distributed-job-scheduler)

---

## Post-Interview

### Feedback Template
```
Candidate: [Name]
Position: Senior SDE
Date: [Date]

Technical Skills: [Score/8]
- Concurrency: [Score]
- Data Structures: [Score]
- System Design: [Score]

Problem Solving: [Score/8]
Communication: [Score/8]

Strengths:
- [List 2-3 strengths]

Areas for Improvement:
- [List 2-3 areas]

Questions Asked:
- [Question 1]
- [Question 2]

Decision: [ ] Strong Hire [ ] Hire [ ] No Hire [ ] Strong No Hire

Notes:
[Additional comments]
```

---

**Remember:** The goal is to find talented engineers who can contribute to your team, not to stump candidates with gotcha questions. Make it a learning experience for both parties!
