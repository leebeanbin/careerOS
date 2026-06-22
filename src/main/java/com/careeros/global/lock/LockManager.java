package com.careeros.global.lock;

public interface LockManager {
    boolean acquire(String key, String value, long waitTimeMs, long leaseTimeMs);
    void release(String key, String value);
}
