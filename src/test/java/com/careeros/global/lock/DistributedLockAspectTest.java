package com.careeros.global.lock;

import com.careeros.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class DistributedLockAspectTest extends BaseIntegrationTest {

    @Autowired
    private LockManager lockManager;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void lockManager_beanPresent() {
        assertThat(lockManager).isNotNull();
    }

    @Test
    void acquireLock_newKey_succeeds() {
        boolean acquired = lockManager.acquire("lock:test:new", "v1", 100L, 2000L);
        assertThat(acquired).isTrue();
        lockManager.release("lock:test:new", "v1");
    }

    @Test
    void acquireLock_alreadyHeld_returnsFalse() {
        String key = "lock:test:held";
        String value = "holder";
        lockManager.acquire(key, value, 100L, 2000L);

        try {
            boolean acquired = lockManager.acquire(key, "other", 50L, 2000L);
            assertThat(acquired).isFalse();
        } finally {
            lockManager.release(key, value);
        }
    }

    @Test
    void releaseLock_allowsReacquire() {
        String key = "lock:test:release";
        String value = "v1";
        lockManager.acquire(key, value, 100L, 2000L);
        lockManager.release(key, value);

        boolean reacquired = lockManager.acquire(key, "v2", 100L, 2000L);
        assertThat(reacquired).isTrue();
        lockManager.release(key, "v2");
    }

    @Test
    void distributedLockAspect_beanPresent() {
        assertThat(applicationContext.containsBean("distributedLockAspect")).isTrue();
    }
}
