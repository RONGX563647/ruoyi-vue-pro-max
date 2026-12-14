package cn.iocoder.yudao.framework.cache.core.jetcache;

import cn.iocoder.yudao.framework.cache.core.support.AbstractVersionedLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.support.RawLocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheSupport;
import com.alicp.jetcache.Cache;
import com.alicp.jetcache.embedded.CaffeineCacheBuilder;
import com.alicp.jetcache.embedded.EmbeddedCacheBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 基于 JetCache 的本地缓存工厂。
 *
 * <p>说明：</p>
 * <ul>
 *     <li>使用 JetCache 的 embedded 缓存，并以 Caffeine 作为底层存储（{@link CaffeineCacheBuilder}），不依赖 Redis；</li>
 *     <li>{@link LocalCacheOptions.RefreshMode#STALE_WHILE_REVALIDATE} 由本类基于定时任务实现，
 *     不使用 JetCache 的 {@code RefreshPolicy}：JetCache 的刷新任务在 {@code invalidate(key)} 后不会被移除，
 *     会继续把值写回缓存，无法满足“失效后不复活”的一致性要求；</li>
 *     <li>{@code invalidateAll} 通过重建缓存实例实现：JetCache 的 Cache 接口没有 invalidateAll 方法，
 *     重建可以一并清理旧缓存的任务与数据。</li>
 * </ul>
 *
 * @author 芋道源码
 */
public class JetCacheLocalCacheFactory extends AbstractVersionedLocalCacheFactory {

    @Override
    public String type() {
        return "jetcache";
    }

    @Override
    protected <K, V> RawLocalCache<K, V> createRaw(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
        return new JetCacheRawLocalCache<>(options, loader);
    }

    private static <K, V> Cache<K, V> buildCache(LocalCacheOptions options) {
        EmbeddedCacheBuilder<?> builder = CaffeineCacheBuilder.createCaffeineCacheBuilder()
                .limit(options.getMaximumSize())
                .cacheNullValue(false)
                .cachePenetrateProtect(true);
        if (options.getExpireAfterWrite() != null) {
            builder.expireAfterWrite(options.getExpireAfterWrite().toMillis(), TimeUnit.MILLISECONDS);
        }
        return builder.buildCache();
    }

    private static final class JetCacheRawLocalCache<K, V> implements RawLocalCache<K, V> {

        private static final Logger log = LoggerFactory.getLogger(JetCacheRawLocalCache.class);

        private static final ScheduledExecutorService REFRESH_SCHEDULER = Executors.newScheduledThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "yudao-jetcache-refresher");
            thread.setDaemon(true);
            return thread;
        });

        private final LocalCacheOptions options;
        private final LocalCacheLoader<K, V> loader;
        private final boolean staleWhileRevalidate;
        private final long refreshMillis;
        private final AtomicReference<Cache<K, V>> cacheReference;
        private final Map<K, ScheduledFuture<?>> refreshTasks = new ConcurrentHashMap<>();
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private JetCacheRawLocalCache(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
            this.options = options;
            this.loader = loader;
            this.staleWhileRevalidate = options.getRefreshMode() == LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE;
            this.refreshMillis = staleWhileRevalidate ? options.getRefreshAfterWrite().toMillis() : -1L;
            this.cacheReference = new AtomicReference<>(buildCache(options));
        }

        @Override
        public V get(K key) {
            V value;
            try {
                value = cacheReference.get().computeIfAbsent(key, k -> LocalCacheSupport.load(loader, k));
            } catch (RuntimeException ex) {
                throw LocalCacheSupport.wrap(key, ex);
            }
            scheduleRefresh(key);
            return value;
        }

        @Override
        public V getIfPresent(K key) {
            return cacheReference.get().GET(key).getValue();
        }

        @Override
        public void put(K key, V value) {
            cacheReference.get().put(key, value);
            scheduleRefresh(key);
        }

        @Override
        public void invalidate(K key) {
            cancelRefresh(key);
            cacheReference.get().remove(key);
        }

        @Override
        public void invalidateAll() {
            cancelAllRefresh();
            Cache<K, V> oldCache = cacheReference.getAndSet(buildCache(options));
            if (oldCache != null) {
                oldCache.close();
            }
        }

        @Override
        public void close() {
            closed.set(true);
            cancelAllRefresh();
            cacheReference.get().close();
        }

        private void scheduleRefresh(K key) {
            if (!staleWhileRevalidate || closed.get()) {
                return;
            }
            refreshTasks.compute(key, (k, existing) -> {
                if (existing != null && !existing.isDone() && !existing.isCancelled()) {
                    return existing;
                }
                return REFRESH_SCHEDULER.schedule(() -> refresh(key), refreshMillis, TimeUnit.MILLISECONDS);
            });
        }

        private void refresh(K key) {
            refreshTasks.remove(key);
            Cache<K, V> cache = cacheReference.get();
            // 已失效的 key 不再刷新
            if (cache.GET(key).getValue() == null) {
                return;
            }
            try {
                // loader 内部会在加载开始时快照版本号；加载期间若发生失效，写回的值会被版本校验过滤
                V newValue = loader.load(key);
                // 加载期间 key 被失效（或缓存实例被重建）时，不再写回
                if (!closed.get() && cacheReference.get() == cache && cache.GET(key).getValue() != null) {
                    cache.put(key, newValue);
                }
            } catch (Throwable ex) {
                log.warn("[refresh][key({}) 刷新失败，保留旧值]", key, ex);
            }
            if (!closed.get() && cacheReference.get() == cache && cache.GET(key).getValue() != null) {
                scheduleRefresh(key);
            }
        }

        private void cancelRefresh(K key) {
            ScheduledFuture<?> future = refreshTasks.remove(key);
            if (future != null) {
                future.cancel(false);
            }
        }

        private void cancelAllRefresh() {
            for (K key : refreshTasks.keySet()) {
                cancelRefresh(key);
            }
            refreshTasks.clear();
        }

    }

}
