package cn.iocoder.yudao.framework.cache.core.jetcache;

import cn.iocoder.yudao.framework.cache.core.AbstractLocalCacheFactoryTest;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;

/**
 * {@link JetCacheLocalCacheFactory} 的契约测试
 *
 * @author 芋道源码
 */
public class JetCacheLocalCacheFactoryTest extends AbstractLocalCacheFactoryTest {

    @Override
    protected LocalCacheFactory factory() {
        return new JetCacheLocalCacheFactory();
    }

}
