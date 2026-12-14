package cn.iocoder.yudao.framework.cache.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 本地缓存的配置项
 *
 * @author 芋道源码
 */
@ConfigurationProperties(prefix = "yudao.cache.local")
public class YudaoLocalCacheProperties {

    /**
     * 缓存实现类型：guava、caffeine、jetcache
     */
    private String provider = "guava";

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

}
