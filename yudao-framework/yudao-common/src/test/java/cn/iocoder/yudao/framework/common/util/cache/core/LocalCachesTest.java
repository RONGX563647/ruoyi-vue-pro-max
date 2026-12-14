package cn.iocoder.yudao.framework.common.util.cache.core;

import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LocalCaches} 的单元测试
 *
 * @author 芋道源码
 */
public class LocalCachesTest {

    @AfterEach
    public void tearDown() {
        LocalCaches.clearFactory();
    }

    @Test
    public void testGetFactory_noProvider() {
        LocalCaches.clearFactory();
        assertThrows(IllegalStateException.class, LocalCaches::getFactory);
    }

    @Test
    public void testLazyCreate() {
        LocalCaches.setFactory(new LocalCacheFactory() {

            @Override
            public String type() {
                return "lazy-test";
            }

            @Override
            public <K, V> LocalCache<K, V> create(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
                return new SimpleLocalCache<>(loader);
            }

        });

        LocalCache<String, String> cache = LocalCaches.create(LocalCacheOptions.defaults(), key -> "value-" + key);
        // 创建时还未加载，第一次 get 才真正创建并加载
        assertEquals("value-a", cache.get("a"));
        assertTrue(cache.getIfPresent("a") != null);
    }

    private static class SimpleLocalCache<K, V> implements LocalCache<K, V> {

        private final java.util.Map<K, V> map = new java.util.concurrent.ConcurrentHashMap<>();
        private final LocalCacheLoader<K, V> loader;

        private SimpleLocalCache(LocalCacheLoader<K, V> loader) {
            this.loader = loader;
        }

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

    }

}
