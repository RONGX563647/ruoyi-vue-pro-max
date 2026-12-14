package cn.iocoder.yudao.framework.cache.core.support;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheLoader;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheOptions;
import cn.iocoder.yudao.framework.common.util.cache.support.LocalCacheSupport;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 带版本一致性校验的本地缓存包装。
 *
 * <p>解决的问题：在异步刷新 / 加载进行中执行 {@code invalidate(key)} 或 {@code invalidateAll()} 时，
 * Guava、Caffeine、JetCache 等框架可能仍会把刷新结果写回缓存，导致已失效的旧值“复活”。</p>
 *
 * <p>实现方式：</p>
 * <ol>
 *     <li>加载开始时快照当前的全局版本号与该 key 的版本号，随值一起存入底层缓存；</li>
 *     <li>{@code invalidate(key)} 更新该 key 的版本号，{@code invalidateAll()} 自增全局版本号；</li>
 *     <li>读取时校验值包装内的版本号，不一致则视为未命中：{@code get} 重新加载，{@code getIfPresent} 返回 null。</li>
 * </ol>
 *
 * <p>注意：{@code keyGenerations} 会为被单 key 失效过的 key 保留版本记录，项目内的本地缓存 key 规模有限
 * （租户、字典类型、配置编号等）；{@link #invalidateAll()} 会清空该映射。</p>
 *
 * @param <K> 缓存键类型
 * @param <V> 缓存值类型
 * @author 芋道源码
 */
final class VersionedLocalCache<K, V> implements LocalCache<K, V> {

    /**
     * 并发失效同一 key 时，最多重试的加载次数；超过后直接加载（不写缓存），保证不抛异常、不死循环
     */
    private static final int MAX_LOAD_ATTEMPTS = 16;

    private final LocalCacheLoader<K, V> loader;
    private final RawLocalCache<K, ValueHolder<V>> rawCache;
    private final AtomicLong generationSequence = new AtomicLong(0L);
    private final AtomicLong globalGeneration = new AtomicLong(0L);
    private final ConcurrentHashMap<K, Long> keyGenerations = new ConcurrentHashMap<>();

    VersionedLocalCache(LocalCacheLoader<K, V> loader,
                        RawLocalCache.Factory<K, ValueHolder<V>> rawCacheFactory) {
        this.loader = loader;
        this.rawCache = rawCacheFactory.create(this::loadHolder);
    }

    @Override
    public V get(K key) {
        for (int attempt = 0; attempt < MAX_LOAD_ATTEMPTS; attempt++) {
            ValueHolder<V> holder = rawCache.get(key);
            if (isValid(key, holder)) {
                return holder.getValue();
            }
            // 加载 / 刷新开始后 key 被失效过：丢弃这个值，重新加载
            rawCache.invalidate(key);
        }
        // 极端场景（持续失效同一 key）：绕开缓存直接加载，保证不抛异常、不死循环
        return LocalCacheSupport.load(loader, key);
    }

    @Override
    public V getIfPresent(K key) {
        ValueHolder<V> holder = rawCache.getIfPresent(key);
        if (holder == null) {
            return null;
        }
        if (isValid(key, holder)) {
            return holder.getValue();
        }
        rawCache.invalidate(key);
        return null;
    }

    @Override
    public void put(K key, V value) {
        rawCache.put(key, new ValueHolder<>(globalGeneration.get(), getKeyGeneration(key), value));
    }

    @Override
    public void invalidate(K key) {
        keyGenerations.put(key, generationSequence.incrementAndGet());
        rawCache.invalidate(key);
    }

    @Override
    public void invalidateAll() {
        globalGeneration.set(generationSequence.incrementAndGet());
        keyGenerations.clear();
        rawCache.invalidateAll();
    }

    @Override
    public void close() {
        rawCache.close();
    }

    private ValueHolder<V> loadHolder(K key) {
        // 先快照版本号，再执行加载：加载期间发生的失效会让快照失效，从而在读取时被过滤
        long globalSnapshot = globalGeneration.get();
        long keySnapshot = getKeyGeneration(key);
        V value = LocalCacheSupport.load(loader, key);
        return new ValueHolder<>(globalSnapshot, keySnapshot, value);
    }

    private boolean isValid(K key, ValueHolder<V> holder) {
        if (holder == null) {
            return false;
        }
        return holder.globalGeneration == globalGeneration.get()
                && holder.keyGeneration == getKeyGeneration(key);
    }

    private long getKeyGeneration(K key) {
        Long generation = keyGenerations.get(key);
        return generation != null ? generation : 0L;
    }

    /**
     * 供 {@link AbstractVersionedLocalCacheFactory} 使用
     */
    @FunctionalInterface
    interface RawCacheFactory<K, V> {

        RawLocalCache<K, V> create(LocalCacheLoader<K, V> loader);

    }

}
