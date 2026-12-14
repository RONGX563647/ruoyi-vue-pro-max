package cn.iocoder.yudao.framework.cache.core.caffeine;

import cn.iocoder.yudao.framework.cache.core.AbstractLocalCacheFactoryTest;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;

/**
 * {@link CaffeineLocalCacheFactory} 的契约测试
 *
 * @author 芋道源码
 */
public class CaffeineLocalCacheFactoryTest extends AbstractLocalCacheFactoryTest {

    @Override
    protected LocalCacheFactory factory() {
        return new CaffeineLocalCacheFactory();
    }

}
