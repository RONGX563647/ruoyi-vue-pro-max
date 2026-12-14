package cn.iocoder.yudao.framework.common.util.cache.core;

/**
 * 本地缓存抽象接口。
 *
 * <p>该接口只描述业务侧需要的缓存能力，不暴露任何具体缓存框架的类型（Guava、Caffeine、JetCache 等），
 * 从而让底层缓存实现可以按配置切换。具体实现由 {@link LocalCacheFactory} 创建。</p>
 *
 * <p>语义约定：</p>
 * <ul>
 *     <li>{@link #get(Object)} 在缓存未命中时同步调用 loader 加载，并写入缓存；</li>
 *     <li>loader 不允许返回 {@code null}，返回 {@code null} 或抛出异常时统一抛出 {@link LocalCacheLoadException}；</li>
 *     <li>{@link #getIfPresent(Object)} 只读取缓存，不触发加载；</li>
 *     <li>不同的刷新模式（{@link LocalCacheOptions.RefreshMode}）由 {@link LocalCacheFactory#supports} 声明。</li>
 * </ul>
 *
 * @param <K> 缓存键类型
 * @param <V> 缓存值类型
 * @author 芋道源码
 */
public interface LocalCache<K, V> extends AutoCloseable {

    /**
     * 获得缓存值；未命中时调用 loader 加载并写入缓存
     *
     * @param key 缓存键
     * @return 缓存值，非 null
     */
    V get(K key);

    /**
     * 获得缓存值；未命中时返回 null，不触发加载
     *
     * @param key 缓存键
     * @return 缓存值，可能为 null
     */
    V getIfPresent(K key);

    /**
     * 写入缓存
     *
     * @param key   缓存键
     * @param value 缓存值
     */
    void put(K key, V value);

    /**
     * 失效单个缓存
     *
     * @param key 缓存键
     */
    void invalidate(K key);

    /**
     * 失效全部缓存
     */
    void invalidateAll();

    @Override
    default void close() {
        // 默认无需释放资源
    }

}
