package cn.iocoder.yudao.framework.common.util.cache.core;

/**
 * 本地缓存的加载器。
 *
 * <p>约定：不允许返回 {@code null}，否则会抛出 {@link LocalCacheLoadException}。</p>
 *
 * @param <K> 缓存键类型
 * @param <V> 缓存值类型
 * @author 芋道源码
 */
@FunctionalInterface
public interface LocalCacheLoader<K, V> {

    /**
     * 加载缓存值
     *
     * @param key 缓存键
     * @return 缓存值，不允许为 null
     */
    V load(K key);

}
