package cn.iocoder.yudao.framework.cache.core.guava;

import cn.iocoder.yudao.framework.cache.core.support.AbstractVersionedLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.support.RawLocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheSupport;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.LoadingCache;
import com.google.common.util.concurrent.UncheckedExecutionException;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 基于 Guava 的本地缓存工厂。
 *
 * <p>Guava 是项目原本使用的缓存实现，作为默认实现保持行为不变。</p>
 *
 * @author 芋道源码
 */
public class GuavaLocalCacheFactory extends AbstractVersionedLocalCacheFactory {

    private static final AtomicInteger THREAD_SEQUENCE = new AtomicInteger(0);

    /**
     * 异步刷新线程池；守护线程，避免阻止 JVM 退出
     */
    private static final ExecutorService ASYNC_RELOAD_EXECUTOR = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "yudao-local-cache-reloader-" + THREAD_SEQUENCE.getAndIncrement());
        thread.setDaemon(true);
        return thread;
    });

    @Override
    public String type() {
        return "guava";
    }

    @Override
    protected <K, V> RawLocalCache<K, V> createRaw(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
        CacheBuilder<Object, Object> builder = CacheBuilder.newBuilder()
                .maximumSize(options.getMaximumSize());
        boolean staleWhileRevalidate = options.getRefreshMode() == LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE;
        if (staleWhileRevalidate) {
            builder.refreshAfterWrite(options.getRefreshAfterWrite());
        } else if (options.getExpireAfterWrite() != null) {
            builder.expireAfterWrite(options.getExpireAfterWrite());
        }

        com.google.common.cache.CacheLoader<K, V> guavaLoader = new com.google.common.cache.CacheLoader<K, V>() {

            @Override
            public V load(K key) {
                return LocalCacheSupport.load(loader, key);
            }

        };
        LoadingCache<K, V> cache = builder.build(staleWhileRevalidate
                // 全异步刷新：刷新线程不阻塞读线程
                ? com.google.common.cache.CacheLoader.asyncReloading(guavaLoader, ASYNC_RELOAD_EXECUTOR)
                : guavaLoader);

        return new RawLocalCache<K, V>() {

            @Override
            public V get(K key) {
                try {
                    return cache.get(key);
                } catch (ExecutionException | UncheckedExecutionException ex) {
                    throw LocalCacheSupport.wrap(key, ex);
                }
            }

            @Override
            public V getIfPresent(K key) {
                return cache.getIfPresent(key);
            }

            @Override
            public void put(K key, V value) {
                cache.put(key, value);
            }

            @Override
            public void invalidate(K key) {
                cache.invalidate(key);
            }

            @Override
            public void invalidateAll() {
                cache.invalidateAll();
            }

            @Override
            public void close() {
                cache.invalidateAll();
            }

        };
    }

}
