package cn.iocoder.yudao.framework.common.util.cache.support;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;

/**
 * 本地缓存的内部支撑方法，供各个 {@link LocalCacheFactory} 实现复用。
 *
 * @author 芋道源码
 */
public final class LocalCacheSupport {

    /**
     * 异常包装的最大解包层数，避免异常链异常导致死循环
     */
    private static final int MAX_UNWRAP_DEPTH = 8;

    private LocalCacheSupport() {
    }

    /**
     * 执行加载器，并统一空值与异常的行为
     *
     * @param loader 加载器
     * @param key    缓存键
     * @param <K>    缓存键类型
     * @param <V>    缓存值类型
     * @return 加载结果，非 null
     */
    public static <K, V> V load(LocalCacheLoader<K, V> loader, K key) {
        V value;
        try {
            value = loader.load(key);
        } catch (LocalCacheLoadException ex) {
            throw ex;
        } catch (Throwable ex) {
            throw new LocalCacheLoadException(key, ex);
        }
        if (value == null) {
            throw new LocalCacheLoadException(key, new NullPointerException("LocalCacheLoader 不允许返回 null"));
        }
        return value;
    }

    /**
     * 将缓存框架抛出的异常统一转换为 {@link LocalCacheLoadException}。
     *
     * <p>不同框架会使用不同的包装异常（Guava 的 UncheckedExecutionException、JetCache 的 CacheInvokeException 等），
     * 这里沿异常链查找已经转换好的 {@link LocalCacheLoadException}，找不到则重新包装。</p>
     *
     * @param key   缓存键
     * @param cause 原始异常
     * @return 本地缓存加载异常
     */
    public static LocalCacheLoadException wrap(Object key, Throwable cause) {
        Throwable current = cause;
        for (int i = 0; i < MAX_UNWRAP_DEPTH && current != null; i++) {
            if (current instanceof LocalCacheLoadException) {
                return (LocalCacheLoadException) current;
            }
            current = current.getCause();
        }
        return new LocalCacheLoadException(key, cause);
    }

}
