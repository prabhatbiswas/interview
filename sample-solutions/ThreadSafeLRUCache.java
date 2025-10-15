package solutions;

import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.HashMap;
import java.util.Map;

/**
 * Thread-Safe LRU Cache Implementation
 * 
 * Key Points to Look For:
 * 1. Proper synchronization mechanism
 * 2. O(1) complexity for get and put operations
 * 3. Correct LRU eviction logic
 * 4. Thread safety with ReadWriteLock for better read performance
 */
public class ThreadSafeLRUCache<K, V> {
    
    private final int capacity;
    private final Map<K, Node<K, V>> cache;
    private final DoublyLinkedList<K, V> lruList;
    private final ReadWriteLock lock;
    
    public ThreadSafeLRUCache(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive");
        }
        this.capacity = capacity;
        this.cache = new HashMap<>(capacity);
        this.lruList = new DoublyLinkedList<>();
        this.lock = new ReentrantReadWriteLock();
    }
    
    /**
     * Get value from cache
     * Uses read lock for concurrent reads
     * Upgrades to write lock only when updating LRU order
     */
    public V get(K key) {
        lock.readLock().lock();
        try {
            Node<K, V> node = cache.get(key);
            if (node == null) {
                return null;
            }
            
            // Need to upgrade to write lock to update LRU order
            lock.readLock().unlock();
            lock.writeLock().lock();
            try {
                // Double check after acquiring write lock
                node = cache.get(key);
                if (node != null) {
                    lruList.moveToFront(node);
                    return node.value;
                }
                // Downgrade back to read lock
                lock.readLock().lock();
                return null;
            } finally {
                lock.writeLock().unlock();
            }
        } finally {
            // Only unlock if we still hold it
            try {
                lock.readLock().unlock();
            } catch (IllegalMonitorStateException e) {
                // Already unlocked
            }
        }
    }
    
    /**
     * Put key-value pair into cache
     * Evicts LRU item if at capacity
     */
    public void put(K key, V value) {
        lock.writeLock().lock();
        try {
            Node<K, V> existingNode = cache.get(key);
            
            if (existingNode != null) {
                // Update existing node
                existingNode.value = value;
                lruList.moveToFront(existingNode);
            } else {
                // Add new node
                if (cache.size() >= capacity) {
                    // Evict LRU item
                    Node<K, V> lruNode = lruList.removeLast();
                    if (lruNode != null) {
                        cache.remove(lruNode.key);
                    }
                }
                
                Node<K, V> newNode = new Node<>(key, value);
                lruList.addToFront(newNode);
                cache.put(key, newNode);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Remove key from cache
     */
    public void remove(K key) {
        lock.writeLock().lock();
        try {
            Node<K, V> node = cache.remove(key);
            if (node != null) {
                lruList.remove(node);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Get current cache size
     */
    public int size() {
        lock.readLock().lock();
        try {
            return cache.size();
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Clear all entries
     */
    public void clear() {
        lock.writeLock().lock();
        try {
            cache.clear();
            lruList.clear();
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    // Node class for doubly linked list
    private static class Node<K, V> {
        K key;
        V value;
        Node<K, V> prev;
        Node<K, V> next;
        
        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }
    
    // Doubly linked list to maintain LRU order
    private static class DoublyLinkedList<K, V> {
        private Node<K, V> head;
        private Node<K, V> tail;
        
        DoublyLinkedList() {
            // Dummy head and tail nodes
            head = new Node<>(null, null);
            tail = new Node<>(null, null);
            head.next = tail;
            tail.prev = head;
        }
        
        void addToFront(Node<K, V> node) {
            node.next = head.next;
            node.prev = head;
            head.next.prev = node;
            head.next = node;
        }
        
        void remove(Node<K, V> node) {
            node.prev.next = node.next;
            node.next.prev = node.prev;
        }
        
        void moveToFront(Node<K, V> node) {
            remove(node);
            addToFront(node);
        }
        
        Node<K, V> removeLast() {
            if (tail.prev == head) {
                return null;
            }
            Node<K, V> last = tail.prev;
            remove(last);
            return last;
        }
        
        void clear() {
            head.next = tail;
            tail.prev = head;
        }
    }
}

/**
 * ALTERNATIVE IMPLEMENTATION: Using ConcurrentHashMap + Lock-free approach
 * 
 * This is more complex but offers better concurrency
 * Good candidates might mention this as an optimization
 */
class ConcurrentLRUCache<K, V> {
    // This would use ConcurrentHashMap + ConcurrentLinkedDeque
    // with careful handling of concurrent modifications
    // Implementation left as exercise
}

/**
 * EVALUATION CRITERIA:
 * 
 * Excellent (Senior Level):
 * - Uses ReadWriteLock for optimizing read-heavy workloads
 * - Proper lock upgrade/downgrade
 * - O(1) complexity maintained
 * - Handles edge cases (null checks, capacity validation)
 * - Clean, maintainable code
 * - Can discuss alternative implementations (lock-free, ConcurrentHashMap)
 * 
 * Good (Mid Level):
 * - Uses synchronized or ReentrantLock correctly
 * - Basic LRU implementation works
 * - O(1) complexity
 * - Some edge case handling
 * 
 * Needs Improvement:
 * - No proper synchronization
 * - Wrong complexity (O(n) for operations)
 * - Race conditions present
 * - Doesn't handle edge cases
 * 
 * Follow-up Discussion Points:
 * 1. How to optimize for read-heavy workloads? (ReadWriteLock, or lock-free)
 * 2. How to add TTL support? (Timer wheel, scheduled cleanup)
 * 3. How to implement cache statistics? (hit rate, eviction count)
 * 4. How to handle cache warming? (pre-populate on startup)
 * 5. Distributed cache considerations? (Redis, Hazelcast)
 */
