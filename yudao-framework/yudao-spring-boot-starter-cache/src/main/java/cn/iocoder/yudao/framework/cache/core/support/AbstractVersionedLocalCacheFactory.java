package cn.iocoder.yudao.framework.cache.core.support;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;

/**
 * 带版本一致性校验的本地缓存工厂基类。
 *
 * <p>各缓存实现只需要提供 {@link RawLocalCache} 的适配，失效与并发刷新的一致性由基类统一保证。</p>
 *
 * @author 芋道源码
 */
public abstract class AbstractVersionedLocalCacheFactory implements LocalCacheFactory {

    /**
     * 创建底层缓存适配
     *
     * @param options 缓存配置
     * @param loader  加载器（已经过版本包装）
     */
    protected abstract <K, V> RawLocalCache<K, V> createRaw(LocalCacheOptions options,
                                                            LocalCacheLoader<K, V> loader);

    @Override
    public <K, V> LocalCache<K, V> create(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
        return new VersionedLocalCache<>(loader,
                rawLoader -> createRaw(options, rawLoader));
    }

}
