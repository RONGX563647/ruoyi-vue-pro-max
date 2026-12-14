package cn.iocoder.yudao.framework.cache.core;

import cn.iocoder.yudao.framework.cache.core.caffeine.CaffeineLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.guava.GuavaLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.jetcache.JetCacheLocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 本地缓存的性能对比测试。
 *
 * <p>不是严格的 JMH 基准，只用于横向对比各实现的「缓存命中」读性能，结果仅作参考。
 * 工作负载：预热后对固定 1000 个 key 做随机读取。</p>
 *
 * @author 芋道源码
 */
public class LocalCachePerformanceTest {

    private static final int KEY_COUNT = 1000;
    private static final int WARMUP_OPS = 200_000;
    private static final int MEASURE_OPS = 1_000_000;
    private static final int THREADS = 8;

    /**
     * 防止 JIT 优化掉读操作
     */
    private static volatile long blackhole;

    @Test
    public void testGetThroughput() throws Exception {
        List<LocalCacheFactory> factories = Arrays.asList(
                new GuavaLocalCacheFactory(),
                new CaffeineLocalCacheFactory(),
                new JetCacheLocalCacheFactory());

        System.out.println();
        System.out.println("================ LocalCache get() 性能对比 ================");
        System.out.printf("%-12s %18s %18s%n", "provider", "single-thread(ops/s)", "8-thread(ops/s)");
        for (LocalCacheFactory factory : factories) {
            LocalCache<Integer, String> cache = createCache(factory);
            singleThreadBenchmark(factory.type(), cache);
            multiThreadBenchmark(factory.type(), cache);
            cache.close();
        }
        System.out.println("==========================================================");
        System.out.println();
    }

    private static LocalCache<Integer, String> createCache(LocalCacheFactory factory) {
        LocalCache<Integer, String> cache = factory.create(LocalCacheOptions.builder()
                        .maximumSize(KEY_COUNT)
                        .expireAfterWrite(Duration.ofMinutes(10L))
                        .refreshMode(LocalCacheOptions.RefreshMode.BLOCKING)
                        .build(),
                key -> "value-" + key);
        for (int i = 0; i < KEY_COUNT; i++) {
            cache.get(i);
        }
        return cache;
    }

    private static void singleThreadBenchmark(String provider, LocalCache<Integer, String> cache) {
        long sum = 0;
        for (int i = 0; i < WARMUP_OPS; i++) {
            sum += cache.get(i % KEY_COUNT).length();
        }
        long start = System.nanoTime();
        for (int i = 0; i < MEASURE_OPS; i++) {
            sum += cache.get(i % KEY_COUNT).length();
        }
        long elapsed = System.nanoTime() - start;
        blackhole += sum;
        System.out.printf("%-12s %18s %18s%n", provider,
                String.format("%,d", MEASURE_OPS * 1_000_000_000L / elapsed), "-");
    }

    private static void multiThreadBenchmark(String provider, LocalCache<Integer, String> cache) throws Exception {
        int opsPerThread = MEASURE_OPS / THREADS;
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicLong totalSum = new AtomicLong();
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int t = 0; t < THREADS; t++) {
                futures.add(executor.submit(() -> {
                    startLatch.await();
                    long sum = 0;
                    for (int i = 0; i < opsPerThread; i++) {
                        sum += cache.get(i % KEY_COUNT).length();
                    }
                    totalSum.addAndGet(sum);
                    return null;
                }));
            }
            long start = System.nanoTime();
            startLatch.countDown();
            for (Future<?> future : futures) {
                future.get(60, TimeUnit.SECONDS);
            }
            long elapsed = System.nanoTime() - start;
            blackhole += totalSum.get();
            System.out.printf("%-12s %18s %18s%n", provider, "-",
                    String.format("%,d", MEASURE_OPS * 1_000_000_000L / elapsed));
        } finally {
            executor.shutdownNow();
        }
    }

}
