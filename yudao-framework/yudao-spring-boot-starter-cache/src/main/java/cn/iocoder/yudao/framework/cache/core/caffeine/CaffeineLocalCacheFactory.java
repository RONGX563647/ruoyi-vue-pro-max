package cn.iocoder.yudao.framework.cache.core.caffeine;

import cn.iocoder.yudao.framework.cache.core.support.AbstractVersionedLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.support.RawLocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheSupport;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;

import java.util.concurrent.TimeUnit;

/**
 * 基于 Caffeine 的本地缓存工厂。
 *
 * <p>注意：JDK 8 下使用 Caffeine 2.x 分支（由 Spring Boot 2.7 的依赖管理指定）。</p>
 *
 * @author 芋道源码
 */
public class CaffeineLocalCacheFactory extends AbstractVersionedLocalCacheFactory {

    @Override
    public String type() {
        return "caffeine";
    }

    @Override
    protected <K, V> RawLocalCache<K, V> createRaw(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
        Caffeine<Object, Object> builder = Caffeine.newBuilder()
                .maximumSize(options.getMaximumSize());
        if (options.getRefreshMode() == LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE) {
            builder.refreshAfterWrite(options.getRefreshAfterWrite().toMillis(), TimeUnit.MILLISECONDS);
        } else if (options.getExpireAfterWrite() != null) {
            builder.expireAfterWrite(options.getExpireAfterWrite().toMillis(), TimeUnit.MILLISECONDS);
        }
        LoadingCache<K, V> cache = builder.build(new com.github.benmanes.caffeine.cache.CacheLoader<K, V>() {

            @Override
            public V load(K key) {
                return LocalCacheSupport.load(loader, key);
            }

        });

        return new RawLocalCache<K, V>() {

            @Override
            public V get(K key) {
                try {
                    return cache.get(key);
                } catch (RuntimeException ex) {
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
