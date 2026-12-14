package cn.iocoder.yudao.framework.cache.config;

import cn.iocoder.yudao.framework.common.util.cache.core.LocalCacheFactory;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCaches;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link YudaoLocalCacheAutoConfiguration} 的测试
 *
 * @author 芋道源码
 */
public class YudaoLocalCacheAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(YudaoLocalCacheAutoConfiguration.class));

    @AfterEach
    public void tearDown() {
        LocalCaches.clearFactory();
    }

    @Test
    public void testDefaultProvider_guava() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(LocalCacheFactory.class);
            assertThat(context.getBean(LocalCacheFactory.class).type()).isEqualTo("guava");
            assertThat(LocalCaches.getFactory().type()).isEqualTo("guava");
        });
    }

    @Test
    public void testProvider_caffeine() {
        contextRunner.withPropertyValues("yudao.cache.local.provider=caffeine").run(context -> {
            assertThat(context).hasSingleBean(LocalCacheFactory.class);
            assertThat(context.getBean(LocalCacheFactory.class).type()).isEqualTo("caffeine");
            assertThat(LocalCaches.getFactory().type()).isEqualTo("caffeine");
        });
    }

    @Test
    public void testProvider_jetcache() {
        contextRunner.withPropertyValues("yudao.cache.local.provider=jetcache").run(context -> {
            assertThat(context).hasSingleBean(LocalCacheFactory.class);
            assertThat(context.getBean(LocalCacheFactory.class).type()).isEqualTo("jetcache");
            assertThat(LocalCaches.getFactory().type()).isEqualTo("jetcache");
        });
    }

}
