package cn.iocoder.yudao.framework.cache.core;

import cn.iocoder.yudao.framework.cache.core.caffeine.CaffeineLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.guava.GuavaLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.jetcache.JetCacheLocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 本地缓存的可靠性测试：刷新期间旧值可读、刷新失败不污染缓存、失效与刷新并发时不复活旧值、
 * 高并发读写下的线程安全与最终一致性。
 *
 * @author 芋道源码
 */
public class LocalCacheReliabilityTest {

    private static final Duration REFRESH_INTERVAL = Duration.ofMillis(100L);

    static Stream<Arguments> factories() {
        return Stream.of(
                Arguments.of("guava", new GuavaLocalCacheFactory()),
                Arguments.of("caffeine", new CaffeineLocalCacheFactory()),
                Arguments.of("jetcache", new JetCacheLocalCacheFactory()));
    }

    private static LocalCacheOptions refreshOptions() {
        return LocalCacheOptions.builder()
                .maximumSize(100)
                .refreshAfterWrite(REFRESH_INTERVAL)
                .refreshMode(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE)
                .build();
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                fail("等待超时");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            fail("等待被中断");
        }
    }

    /**
     * 可靠性场景一：后台刷新很慢时，读请求应立刻拿到旧值（不阻塞），刷新完成后收敛到新值。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testRefresh_servesStaleWhileSlowReload(String name, LocalCacheFactory factory) throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        CountDownLatch reloadStarted = new CountDownLatch(1);
        CountDownLatch allowReloadFinish = new CountDownLatch(1);
        LocalCache<String, String> cache = factory.create(refreshOptions(), key -> {
            int call = loadCount.incrementAndGet();
            if (call == 1) {
                return "v1";
            }
            if (call == 2) {
                reloadStarted.countDown();
                await(allowReloadFinish);
                return "v2";
            }
            return "v" + call;
        });
        try {
            assertEquals("v1", cache.get("a"));

            // 等待刷新开始：Guava/Caffeine 是访问触发，JetCache 是后台定时触发，因此这里轮询 get
            long deadline = System.currentTimeMillis() + 5_000L;
            while (loadCount.get() < 2 && System.currentTimeMillis() < deadline) {
                cache.get("a");
                Thread.sleep(20L);
            }
            await(reloadStarted);

            // 刷新被阻塞期间：读请求必须快速返回旧值
            long start = System.nanoTime();
            assertEquals("v1", cache.get("a"));
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            assertTrue(elapsedMs < 200L, name + " 刷新期间读取被阻塞，耗时 " + elapsedMs + "ms");

            // 放行刷新，最终收敛到新值
            allowReloadFinish.countDown();
            deadline = System.currentTimeMillis() + 5_000L;
            String value = cache.get("a");
            while (!"v2".equals(value) && System.currentTimeMillis() < deadline) {
                Thread.sleep(20L);
                value = cache.get("a");
            }
            assertEquals("v2", value);
        } finally {
            allowReloadFinish.countDown();
            cache.close();
        }
    }

    /**
     * 可靠性场景二：一次刷新失败不能让缓存被清空或抛异常，旧值继续可用，后续刷新成功后恢复。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testRefreshFailure_keepsOldValueAndRecovers(String name, LocalCacheFactory factory) throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        CountDownLatch failureHappened = new CountDownLatch(1);
        LocalCache<String, String> cache = factory.create(refreshOptions(), key -> {
            int call = loadCount.incrementAndGet();
            if (call == 1) {
                return "v1";
            }
            if (call == 2) {
                failureHappened.countDown();
                throw new IllegalStateException("simulated reload failure");
            }
            return "v" + call;
        });
        try {
            assertEquals("v1", cache.get("a"));

            // 触发第一次刷新并等待失败发生
            long deadline = System.currentTimeMillis() + 5_000L;
            while (loadCount.get() < 2 && System.currentTimeMillis() < deadline) {
                cache.get("a");
                Thread.sleep(20L);
            }
            await(failureHappened);
            Thread.sleep(50L);

            // 刷新失败后：旧值仍然可读，不抛异常
            assertEquals("v1", cache.get("a"));

            // 后续刷新成功：最终得到新值
            deadline = System.currentTimeMillis() + 5_000L;
            String value = cache.get("a");
            while (loadCount.get() < 3 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20L);
                value = cache.get("a");
            }
            assertTrue(loadCount.get() >= 3, name + " 刷新失败后没有继续重试刷新");
            value = cache.get("a");
            deadline = System.currentTimeMillis() + 5_000L;
            while ("v1".equals(value) && System.currentTimeMillis() < deadline) {
                Thread.sleep(20L);
                value = cache.get("a");
            }
            assertTrue(value.startsWith("v") && !"v1".equals(value) && !"v2".equals(value),
                    name + " 刷新恢复后的值不符合预期：" + value);
        } finally {
            cache.close();
        }
    }

    /**
     * 可靠性场景三：刷新进行中执行 invalidateAll，刷新完成后旧值不能“复活”。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testInvalidateAllDuringRefresh_doesNotResurrectOldValue(String name, LocalCacheFactory factory) throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        CountDownLatch reloadStarted = new CountDownLatch(1);
        CountDownLatch allowReloadFinish = new CountDownLatch(1);
        LocalCache<String, String> cache = factory.create(refreshOptions(), key -> {
            int call = loadCount.incrementAndGet();
            if (call == 1) {
                return "v1";
            }
            if (call == 2) {
                reloadStarted.countDown();
                await(allowReloadFinish);
                return "v2";
            }
            return "v" + call;
        });
        try {
            assertEquals("v1", cache.get("a"));

            long deadline = System.currentTimeMillis() + 5_000L;
            while (loadCount.get() < 2 && System.currentTimeMillis() < deadline) {
                cache.get("a");
                Thread.sleep(20L);
            }
            await(reloadStarted);

            // 刷新还在进行时清空缓存
            cache.invalidateAll();
            allowReloadFinish.countDown();
            Thread.sleep(300L);

            // 旧刷新结果不能写回
            assertNull(cache.getIfPresent("a"), name + " 刷新中的旧值在 invalidateAll 后复活的");

            // 重新访问时按新值加载，且 key 不失效
            String value = cache.get("a");
            assertNotNull(value);
            assertTrue(value.startsWith("v") && !"v1".equals(value),
                    name + " invalidateAll 后重新加载的值不符合预期：" + value);
        } finally {
            allowReloadFinish.countDown();
            cache.close();
        }
    }

    /**
     * 可靠性场景三（补充）：刷新进行中执行 invalidate(key)，刷新完成后旧值不能“复活”。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testInvalidateDuringRefresh_doesNotResurrectOldValue(String name, LocalCacheFactory factory) throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        CountDownLatch reloadStarted = new CountDownLatch(1);
        CountDownLatch allowReloadFinish = new CountDownLatch(1);
        LocalCache<String, String> cache = factory.create(refreshOptions(), key -> {
            int call = loadCount.incrementAndGet();
            if (call == 1) {
                return "v1";
            }
            if (call == 2) {
                reloadStarted.countDown();
                await(allowReloadFinish);
                return "v2";
            }
            return "v" + call;
        });
        try {
            assertEquals("v1", cache.get("a"));

            long deadline = System.currentTimeMillis() + 5_000L;
            while (loadCount.get() < 2 && System.currentTimeMillis() < deadline) {
                cache.get("a");
                Thread.sleep(20L);
            }
            await(reloadStarted);

            // 刷新还在进行时失效单个 key
            cache.invalidate("a");
            allowReloadFinish.countDown();
            Thread.sleep(300L);

            // 旧刷新结果不能写回
            assertNull(cache.getIfPresent("a"), name + " 刷新中的旧值在 invalidate 后复活的");

            // 重新访问时按新值加载，且 key 不失效
            String value = cache.get("a");
            assertNotNull(value);
            assertTrue(value.startsWith("v") && !"v1".equals(value),
                    name + " invalidate 后重新加载的值不符合预期：" + value);
        } finally {
            allowReloadFinish.countDown();
            cache.close();
        }
    }

    /**
     * 可靠性场景四：刷新期间清空不影响其它 key 的缓存。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testKeyIsolation(String name, LocalCacheFactory factory) {
        LocalCache<String, String> cache = factory.create(LocalCacheOptions.builder()
                .maximumSize(100)
                .refreshAfterWrite(REFRESH_INTERVAL)
                .refreshMode(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE)
                .build(), key -> "loaded-" + key);
        try {
            assertEquals("loaded-a", cache.get("a"));
            assertEquals("loaded-b", cache.get("b"));

            cache.put("a", "manual-a");
            assertEquals("manual-a", cache.getIfPresent("a"));
            assertEquals("loaded-b", cache.getIfPresent("b"));

            cache.invalidate("a");
            assertNull(cache.getIfPresent("a"));
            assertEquals("loaded-b", cache.getIfPresent("b"));

            // invalidateAll 只影响自己创建的这个缓存实例，不影响别的实例
            LocalCache<String, String> other = factory.create(LocalCacheOptions.defaults(), key -> "other-" + key);
            try {
                assertEquals("other-a", other.get("a"));
                cache.invalidateAll();
                assertNull(cache.getIfPresent("b"));
                assertEquals("other-a", other.getIfPresent("a"));
            } finally {
                other.close();
            }
        } finally {
            cache.close();
        }
    }

    /**
     * 可靠性场景五：跨线程可见性——put、invalidate 之后，其它线程立即能读到最新状态（读己之写 / 失效可见）。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testVisibility_putAndInvalidateAcrossThreads(String name, LocalCacheFactory factory) throws Exception {
        LocalCache<String, String> cache = factory.create(LocalCacheOptions.builder()
                .maximumSize(100)
                .build(), key -> "loaded-" + key);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            assertEquals("loaded-a", cache.get("a"));

            // 线程 A 写入
            CountDownLatch putDone = new CountDownLatch(1);
            Future<?> writer = executor.submit(() -> {
                cache.put("a", "manual-a");
                putDone.countDown();
            });
            writer.get(5, TimeUnit.SECONDS);
            assertTrue(putDone.await(5, TimeUnit.SECONDS));

            // 线程 B 读取，必须看到写入的新值
            Future<String> reader = executor.submit(() -> cache.get("a"));
            assertEquals("manual-a", reader.get(5, TimeUnit.SECONDS));

            // 线程 B 失效，其它线程后续读取必须看到失效结果
            Future<?> invalidator = executor.submit(() -> cache.invalidate("a"));
            invalidator.get(5, TimeUnit.SECONDS);
            assertNull(cache.getIfPresent("a"));
            assertEquals("loaded-a", cache.get("a"));
        } finally {
            executor.shutdownNow();
            cache.close();
        }
    }

    /**
     * 可靠性场景六：高并发下混合 get / put / invalidate / invalidateAll，不能抛异常或返回非法值，
     * 最终 invalidateAll 后能重新加载到正确值。
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("factories")
    public void testConcurrentReadWriteInvalidate_consistency(String name, LocalCacheFactory factory) throws Exception {
        LocalCacheLoader<Integer, String> loader = key -> "loaded-" + key;
        LocalCache<Integer, String> cache = factory.create(LocalCacheOptions.builder()
                .maximumSize(100)
                .build(), loader);
        int threads = 8;
        int opsPerThread = 20_000;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int t = 0; t < threads; t++) {
                final int threadIndex = t;
                futures.add(executor.submit(() -> {
                    startLatch.await();
                    ThreadLocalRandom random = ThreadLocalRandom.current();
                    for (int i = 0; i < opsPerThread; i++) {
                        int key = random.nextInt(16);
                        int op = random.nextInt(100);
                        if (op < 70) {
                            String value = cache.get(key);
                            assertNotNull(value, name + " get 返回了 null");
                            assertTrue(value.startsWith("loaded-") || value.startsWith("put-"),
                                    name + " 读到了非法值：" + value);
                        } else if (op < 88) {
                            cache.put(key, "put-" + threadIndex + "-" + i);
                        } else if (op < 98) {
                            cache.invalidate(key);
                        } else {
                            cache.invalidateAll();
                        }
                    }
                    return null;
                }));
            }
            startLatch.countDown();
            for (Future<?> future : futures) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        // 最终一致性：invalidateAll 后重新加载到 loader 的最新值
        cache.invalidateAll();
        for (int key = 0; key < 16; key++) {
            assertEquals("loaded-" + key, cache.get(key));
            assertNull(cache.getIfPresent(-1));
        }
        cache.close();
    }

}
