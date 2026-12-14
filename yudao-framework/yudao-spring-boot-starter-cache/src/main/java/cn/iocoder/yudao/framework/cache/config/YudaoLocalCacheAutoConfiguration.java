package cn.iocoder.yudao.framework.cache.config;

import cn.iocoder.yudao.framework.cache.core.caffeine.CaffeineLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.guava.GuavaLocalCacheFactory;
import cn.iocoder.yudao.framework.cache.core.jetcache.JetCacheLocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * 本地缓存的自动配置
 *
 * <p>通过 {@code yudao.cache.local.provider} 选择缓存实现，默认 guava。</p>
 *
 * @author 芋道源码
 */
@AutoConfiguration
@EnableConfigurationProperties(YudaoLocalCacheProperties.class)
public class YudaoLocalCacheAutoConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "yudao.cache.local", name = "provider",
            havingValue = "guava", matchIfMissing = true)
    public LocalCacheFactory guavaLocalCacheFactory() {
        return new GuavaLocalCacheFactory();
    }

    @Bean
    @ConditionalOnClass(name = "com.github.benmanes.caffeine.cache.Caffeine")
    @ConditionalOnProperty(prefix = "yudao.cache.local", name = "provider", havingValue = "caffeine")
    public LocalCacheFactory caffeineLocalCacheFactory() {
        return new CaffeineLocalCacheFactory();
    }

    @Bean
    @ConditionalOnClass(name = "com.alicp.jetcache.Cache")
    @ConditionalOnProperty(prefix = "yudao.cache.local", name = "provider", havingValue = "jetcache")
    public LocalCacheFactory jetCacheLocalCacheFactory() {
        return new JetCacheLocalCacheFactory();
    }

    @Bean
    public LocalCacheFactoryInitializer localCacheFactoryInitializer(LocalCacheFactory localCacheFactory) {
        return new LocalCacheFactoryInitializer(localCacheFactory);
    }

}
