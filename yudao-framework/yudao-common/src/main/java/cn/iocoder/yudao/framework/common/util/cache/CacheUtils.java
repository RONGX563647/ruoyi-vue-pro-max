package cn.iocoder.yudao.framework.common.util.cache;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCaches;

import java.time.Duration;

/**
 * Cache 工具类
 *
 * <p>底层缓存实现由 {@link LocalCacheFactory} 决定（Guava、Caffeine、JetCache 等），
 * 通过 {@code yudao.cache.local.provider} 配置切换。</p>
 *
 * @author 芋道源码
 */
public class CacheUtils {

    /**
     * 本地缓存最大缓存数量
     */
    private static final Integer CACHE_MAX_SIZE = LocalCacheOptions.MAXIMUM_SIZE_DEFAULT;

    /**
     * 构建异步刷新的 LocalCache 对象
     *
     * <p>注意：如果你的缓存和 ThreadLocal 有关系，要么自己处理 ThreadLocal 的传递，要么使用 {@link #buildCache(Duration, LocalCacheLoader)} 方法。</p>
     *
     * <p>或者简单理解：</p>
     * <ol>
     *     <li>和“人”相关的，使用 {@link #buildCache(Duration, LocalCacheLoader)} 方法</li>
     *     <li>和“全局”、“系统”相关的，使用当前缓存方法</li>
     * </ol>
     *
     * @param duration 刷新时间
     * @param loader   缓存加载器
     * @return LocalCache 对象
     */
    public static <K, V> LocalCache<K, V> buildAsyncReloadingCache(Duration duration, LocalCacheLoader<K, V> loader) {
        return LocalCaches.create(LocalCacheOptions.builder()
                .maximumSize(CACHE_MAX_SIZE)
                // 只阻塞加载线程，其他线程返回旧值（由具体实现保证异步刷新）
                .refreshAfterWrite(duration)
                .refreshMode(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE)
                .build(), loader);
    }

    /**
     * 构建同步刷新的 LocalCache 对象
     *
     * @param duration 过期时间
     * @param loader   缓存加载器
     * @return LocalCache 对象
     */
    public static <K, V> LocalCache<K, V> buildCache(Duration duration, LocalCacheLoader<K, V> loader) {
        return LocalCaches.create(LocalCacheOptions.builder()
                .maximumSize(CACHE_MAX_SIZE)
                .expireAfterWrite(duration)
                .refreshMode(LocalCacheOptions.RefreshMode.BLOCKING)
                .build(), loader);
    }

}
