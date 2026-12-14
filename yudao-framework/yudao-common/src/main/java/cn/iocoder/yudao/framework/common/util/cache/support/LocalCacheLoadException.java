package cn.iocoder.yudao.framework.common.util.cache.support;

/**
 * 本地缓存加载异常。
 *
 * <p>将不同缓存框架在加载失败时抛出的受检异常、包装异常，统一成一个非受检异常，
 * 避免业务代码感知具体缓存实现。</p>
 *
 * @author 芋道源码
 */
public class LocalCacheLoadException extends RuntimeException {

    /**
     * 加载失败的缓存键
     */
    private final Object key;

    public LocalCacheLoadException(Object key, Throwable cause) {
        super("本地缓存加载失败，key：" + key, cause);
        this.key = key;
    }

    public Object getKey() {
        return key;
    }

}
