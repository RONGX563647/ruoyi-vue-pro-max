package cn.iocoder.yudao.framework.common.util.cache.core;

/**
 * 本地缓存的工厂接口。
 *
 * <p>每个实现对应一种缓存框架（Guava、Caffeine、JetCache 等）。
 * 业务侧通过 {@link LocalCaches#create} 创建缓存，不直接依赖具体实现。</p>
 *
 * @author 芋道源码
 */
public interface LocalCacheFactory {

    /**
     * 缓存实现的类型标识，例如 guava、caffeine、jetcache
     */
    String type();

    /**
     * 是否支持指定的刷新模式
     *
     * @param mode 刷新模式
     * @return 是否支持
     */
    default boolean supports(LocalCacheOptions.RefreshMode mode) {
        return true;
    }

    /**
     * 创建本地缓存
     *
     * @param options 缓存配置
     * @param loader  缓存加载器
     * @return 本地缓存
     */
    <K, V> LocalCache<K, V> create(LocalCacheOptions options, LocalCacheLoader<K, V> loader);

}
