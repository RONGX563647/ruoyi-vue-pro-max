package cn.iocoder.yudao.framework.cache.core;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheLoadException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 本地缓存工厂的契约测试。
 *
 * <p>所有缓存实现（Guava、Caffeine、JetCache）都必须通过同一组用例，保证切换实现时行为一致。</p>
 *
 * @author 芋道源码
 */
public abstract class AbstractLocalCacheFactoryTest {

    protected abstract LocalCacheFactory factory();

    private LocalCacheOptions defaultOptions() {
        return LocalCacheOptions.builder().maximumSize(100).build();
    }

    @Test
    public void testGet_loadsOnce() {
        AtomicInteger loadCount = new AtomicInteger();
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> {
            loadCount.incrementAndGet();
            return "value-" + key;
        });

        assertEquals("value-a", cache.get("a"));
        assertEquals("value-a", cache.get("a"));
        assertEquals("value-a", cache.get("a"));
        assertEquals(1, loadCount.get());
    }

    @Test
    public void testGetIfPresent_doesNotLoad() {
        AtomicInteger loadCount = new AtomicInteger();
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> {
            loadCount.incrementAndGet();
            return "value-" + key;
        });

        assertNull(cache.getIfPresent("a"));
        assertEquals(0, loadCount.get());
        assertNotNull(cache.get("a"));
        assertEquals("value-a", cache.getIfPresent("a"));
    }

    @Test
    public void testPut_andGetIfPresent() {
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> "loaded-" + key);

        cache.put("a", "put-a");
        assertEquals("put-a", cache.get("a"));
        assertEquals("put-a", cache.getIfPresent("a"));
    }

    @Test
    public void testInvalidate() {
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> "value-" + key);

        assertEquals("value-a", cache.get("a"));
        cache.invalidate("a");
        assertNull(cache.getIfPresent("a"));
    }

    @Test
    public void testInvalidateAll() {
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> "value-" + key);

        cache.get("a");
        cache.get("b");
        cache.invalidateAll();
        assertNull(cache.getIfPresent("a"));
        assertNull(cache.getIfPresent("b"));
    }

    @Test
    public void testGet_loaderException() {
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> {
            throw new IllegalStateException("boom");
        });

        LocalCacheLoadException ex = assertThrows(LocalCacheLoadException.class, () -> cache.get("a"));
        assertEquals("a", ex.getKey());
        assertTrue(ex.getCause() instanceof IllegalStateException);
    }

    @Test
    public void testGet_loaderReturnNull() {
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> null);

        LocalCacheLoadException ex = assertThrows(LocalCacheLoadException.class, () -> cache.get("a"));
        assertEquals("a", ex.getKey());
    }

    @Test
    public void testGet_concurrentLoadsOnce() throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> {
            loadCount.incrementAndGet();
            try {
                Thread.sleep(100L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return "value-" + key;
        });

        int threads = 16;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    startLatch.await();
                    return cache.get("a");
                }));
            }
            startLatch.countDown();
            for (Future<String> future : futures) {
                assertEquals("value-a", future.get(5, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }
        assertEquals(1, loadCount.get());
    }

    @Test
    public void testExpireAfterWrite() throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        LocalCache<String, String> cache = factory().create(LocalCacheOptions.builder()
                        .maximumSize(100)
                        .expireAfterWrite(Duration.ofMillis(100L))
                        .refreshMode(LocalCacheOptions.RefreshMode.BLOCKING)
                        .build(),
                key -> "value-" + loadCount.incrementAndGet());

        assertEquals("value-1", cache.get("a"));
        Thread.sleep(300L);
        assertEquals("value-2", cache.get("a"));
    }

    @Test
    public void testRefreshAfterWrite() throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        LocalCache<String, String> cache = factory().create(LocalCacheOptions.builder()
                        .maximumSize(100)
                        .refreshAfterWrite(Duration.ofMillis(100L))
                        .refreshMode(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE)
                        .build(),
                key -> "value-" + loadCount.incrementAndGet());

        assertEquals("value-1", cache.get("a"));
        // 等待后台刷新：不同实现的刷新时机不同（访问触发 / 定时触发），这里轮询容忍
        long deadline = System.currentTimeMillis() + 5_000L;
        String value = cache.get("a");
        while (!"value-2".equals(value) && System.currentTimeMillis() < deadline) {
            Thread.sleep(50L);
            value = cache.get("a");
        }
        assertEquals("value-2", value);
        // 关闭缓存，停止 JetCache 等实现的后台刷新任务，避免影响后续用例
        cache.close();
    }

    @Test
    public void testClose() {
        LocalCache<String, String> cache = factory().create(defaultOptions(), key -> "value-" + key);
        cache.get("a");
        cache.close();
    }

}
