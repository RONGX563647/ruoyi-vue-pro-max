package cn.iocoder.yudao.framework.cache.config;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCaches;
import org.springframework.beans.factory.InitializingBean;

/**
 * 将 Spring 选中的 {@link LocalCacheFactory} 注入到 {@link LocalCaches} 中
 *
 * @author 芋道源码
 */
public class LocalCacheFactoryInitializer implements InitializingBean {

    private final LocalCacheFactory factory;

    public LocalCacheFactoryInitializer(LocalCacheFactory factory) {
        this.factory = factory;
    }

    @Override
    public void afterPropertiesSet() {
        LocalCaches.setFactory(factory);
    }

}
