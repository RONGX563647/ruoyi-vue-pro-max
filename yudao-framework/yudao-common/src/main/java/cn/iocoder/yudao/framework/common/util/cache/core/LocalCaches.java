package cn.iocoder.yudao.framework.common.util.cache.core;

import java.util.Iterator;
import java.util.Objects;
import java.util.ServiceLoader;

/**
 * 本地缓存的入口类。
 *
 * <p>负责两件事：</p>
 * <ol>
 *     <li>确定当前使用哪个 {@link LocalCacheFactory}：优先使用 Spring 配置注入的实现，其次通过 SPI 发现；</li>
 *     <li>创建 {@link LocalCache} 时返回懒加载代理，避免静态工具类在 Spring 容器就绪前就绑定具体实现。</li>
 * </ol>
 *
 * @author 芋道源码
 */
public final class LocalCaches {

    /**
     * 当前使用的工厂；由 yudao-spring-boot-starter-cache 在启动时注入
     */
    private static volatile LocalCacheFactory factory;

    private LocalCaches() {
    }

    /**
     * 设置当前使用的缓存工厂
     *
     * @param cacheFactory 缓存工厂
     */
    public static void setFactory(LocalCacheFactory cacheFactory) {
        factory = Objects.requireNonNull(cacheFactory, "LocalCacheFactory 不能为空");
    }

    /**
     * 清除当前使用的缓存工厂，主要用于测试
     */
    public static void clearFactory() {
        factory = null;
    }

    /**
     * 获得当前使用的缓存工厂
     *
     * <p>解析顺序：</p>
     * <ol>
     *     <li>通过 {@link #setFactory} 显式设置（Spring 启动时注入）；</li>
     *     <li>通过 {@link ServiceLoader} 在 classpath 中查找，默认取第一个实现。</li>
     * </ol>
     *
     * @return 缓存工厂
     */
    public static LocalCacheFactory getFactory() {
        LocalCacheFactory result = factory;
        if (result != null) {
            return result;
        }
        synchronized (LocalCaches.class) {
            result = factory;
            if (result != null) {
                return result;
            }
            Iterator<LocalCacheFactory> iterator = ServiceLoader.load(LocalCacheFactory.class).iterator();
            if (!iterator.hasNext()) {
                throw new IllegalStateException("未找到 LocalCacheFactory，请引入 yudao-spring-boot-starter-cache，"
                        + "或调用 LocalCaches.setFactory(...) 指定缓存实现");
            }
            result = iterator.next();
            factory = result;
            return result;
        }
    }

    /**
     * 创建本地缓存
     *
     * @param options 缓存配置
     * @param loader  缓存加载器
     * @param <K>     缓存键类型
     * @param <V>     缓存值类型
     * @return 本地缓存
     */
    public static <K, V> LocalCache<K, V> create(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
        Objects.requireNonNull(options, "options 不能为空");
        Objects.requireNonNull(loader, "loader 不能为空");
        return new LazyLocalCache<>(options, loader);
    }

    /**
     * 懒加载的本地缓存代理：第一次访问时才确定具体实现。
     *
     * <p>例如 {@code DictFrameworkUtils} 的静态缓存字段，可能在 Spring 容器启动完成前就被类加载，
     * 使用懒加载可以避免此时拿到错误的实现。</p>
     */
    private static final class LazyLocalCache<K, V> implements LocalCache<K, V> {

        private final LocalCacheOptions options;
        private final LocalCacheLoader<K, V> loader;
        private volatile LocalCache<K, V> delegate;

        private LazyLocalCache(LocalCacheOptions options, LocalCacheLoader<K, V> loader) {
            this.options = options;
            this.loader = loader;
        }

        private LocalCache<K, V> delegate() {
            LocalCache<K, V> result = delegate;
            if (result == null) {
                synchronized (this) {
                    result = delegate;
                    if (result == null) {
                        LocalCacheFactory cacheFactory = getFactory();
                        if (!cacheFactory.supports(options.getRefreshMode())) {
                            throw new IllegalStateException("缓存实现(" + cacheFactory.type() + ")不支持刷新模式："
                                    + options.getRefreshMode());
                        }
                        result = cacheFactory.create(options, loader);
                        delegate = result;
                    }
                }
            }
            return result;
        }

        @Override
        public V get(K key) {
            return delegate().get(key);
        }

        @Override
        public V getIfPresent(K key) {
            return delegate().getIfPresent(key);
        }

        @Override
        public void put(K key, V value) {
            delegate().put(key, value);
        }

        @Override
        public void invalidate(K key) {
            delegate().invalidate(key);
        }

        @Override
        public void invalidateAll() {
            delegate().invalidateAll();
        }

        @Override
        public void close() {
            LocalCache<K, V> result = delegate;
            if (result != null) {
                result.close();
            }
        }

    }

}
