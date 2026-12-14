package cn.iocoder.yudao.framework.cache.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 本地缓存配置
 *
 * @author 芋道源码
 */
@ConfigurationProperties(prefix = "yudao.cache.local")
@Data
public class YudaoLocalCacheProperties {

    /**
     * 缓存实现类型默认值
     */
    private static final String PROVIDER_DEFAULT = "guava";

    /**
     * 缓存实现类型：guava、caffeine、jetcache
     */
    private String provider = PROVIDER_DEFAULT;

}
