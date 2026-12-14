package cn.iocoder.yudao.framework.cache.core.support;

/**
 * 带版本号的缓存值包装。
 *
 * <p>版本号由 {@link VersionedLocalCache} 在加载开始时快照，用于过滤「失效后仍在进行中的加载 / 刷新」写回的旧值。</p>
 *
 * @param <V> 缓存值类型
 * @author 芋道源码
 */
public final class ValueHolder<V> {

    /**
     * 加载开始时的全局版本号；invalidateAll 时会自增
     */
    final long globalGeneration;

    /**
     * 加载开始时该 key 的版本号；invalidate(key) 时会更新
     */
    final long keyGeneration;

    /**
     * 真实缓存值
     */
    final V value;

    ValueHolder(long globalGeneration, long keyGeneration, V value) {
        this.globalGeneration = globalGeneration;
        this.keyGeneration = keyGeneration;
        this.value = value;
    }

    public V getValue() {
        return value;
    }

}
