package cn.iocoder.yudao.framework.cache.core.guava;

import cn.iocoder.yudao.framework.cache.core.AbstractLocalCacheFactoryTest;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;

/**
 * {@link GuavaLocalCacheFactory} 的契约测试
 *
 * @author 芋道源码
 */
public class GuavaLocalCacheFactoryTest extends AbstractLocalCacheFactoryTest {

    @Override
    protected LocalCacheFactory factory() {
        return new GuavaLocalCacheFactory();
    }

}
