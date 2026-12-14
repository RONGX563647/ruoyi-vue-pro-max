package cn.iocoder.yudao.framework.common.util.cache;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCaches;
import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * {@link CacheUtils} 的单元测试
 *
 * @author 芋道源码
 */
public class CacheUtilsTest {

    private final RecordingLocalCacheFactory factory = new RecordingLocalCacheFactory();

    @AfterEach
    public void tearDown() {
        LocalCaches.clearFactory();
    }

    @Test
    public void testBuildAsyncReloadingCache() {
        LocalCaches.setFactory(factory);

        LocalCache<String, String> cache = CacheUtils.buildAsyncReloadingCache(
                Duration.ofMinutes(1L), key -> "value-" + key);
        assertEquals("value-a", cache.get("a"));
        assertEquals("value-a", cache.get("a"));

        assertNotNull(factory.options);
        assertEquals(LocalCacheOptions.MAXIMUM_SIZE_DEFAULT, factory.options.getMaximumSize());
        assertEquals(Duration.ofMinutes(1L), factory.options.getRefreshAfterWrite());
        assertEquals(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE, factory.options.getRefreshMode());
    }

    @Test
    public void testBuildCache() {
        LocalCaches.setFactory(factory);

        LocalCache<String, String> cache = CacheUtils.buildCache(Duration.ofSeconds(10L), key -> "value-" + key);
        assertEquals("value-a", cache.get("a"));

        assertNotNull(factory.options);
        assertEquals(Duration.ofSeconds(10L), factory.options.getExpireAfterWrite());
        assertEquals(LocalCacheOptions.RefreshMode.BLOCKING, factory.options.getRefreshMode());
    }

    /**
     * 记录配置、基于 Map 的测试用工厂
     */
    private static class RecordingLocalCacheFactory implements LocalCacheFactory {

        private LocalCacheOptions options;

        @Override
        public String type() {
            return "test";
        }

        @Override
        public <K, V> LocalCache<K, V> create(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
            this.options = options;
            Map<K, V> map = new ConcurrentHashMap<>();
            return new LocalCache<K, V>() {

                @Override
                public V get(K key) {
                    return map.computeIfAbsent(key, k -> LocalCacheSupport.load(loader, k));
                }

                @Override
                public V getIfPresent(K key) {
                    return map.get(key);
                }

                @Override
                public void put(K key, V value) {
                    map.put(key, value);
                }

                @Override
                public void invalidate(K key) {
                    map.remove(key);
                }

                @Override
                public void invalidateAll() {
                    map.clear();
                }

            };
        }

    }

}
