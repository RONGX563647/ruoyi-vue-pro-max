package cn.iocoder.yudao.framework.cache.support;

import cn.iocoder.yudao.framework.common.util.cache.LocalCacheLoader;

import java.util.function.Supplier;

/**
 * 底层缓存框架的原始封装。
 *
 * <p>只负责把各缓存框架的 API 适配成统一的最小集合；缓存一致性（失效与并发刷新）由
 * {@link VersionedLocalCache} 统一处理，各 provider 不需要关心。</p>
 *
 * @author 芋道源码
 */
public interface RawLocalCache<K, V> extends AutoCloseable {

    /**
     * 读取缓存；未命中时调用 loader 加载并写入
     */
    V get(K key);

    /**
     * 只读取缓存，不触发加载
     */
    V getIfPresent(K key);

    void put(K key, V value);

    void invalidate(K key);

    void invalidateAll();

    @Override
    default void close() {
    }

    /**
     * 原始缓存工厂
     */
    @FunctionalInterface
    interface Factory<K, V> {

        RawLocalCache<K, V> create(LocalCacheLoader<K, V> loader);

    }

}
