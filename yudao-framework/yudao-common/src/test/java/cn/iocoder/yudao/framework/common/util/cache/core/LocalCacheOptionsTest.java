package cn.iocoder.yudao.framework.common.util.cache.core;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link LocalCacheOptions} 的单元测试
 *
 * @author 芋道源码
 */
public class LocalCacheOptionsTest {

    @Test
    public void testDefaults() {
        LocalCacheOptions options = LocalCacheOptions.defaults();
        assertEquals(LocalCacheOptions.MAXIMUM_SIZE_DEFAULT, options.getMaximumSize());
        assertEquals(LocalCacheOptions.RefreshMode.NONE, options.getRefreshMode());
    }

    @Test
    public void testStaleWhileRevalidate_requiresRefreshAfterWrite() {
        assertThrows(IllegalArgumentException.class, () -> LocalCacheOptions.builder()
                .refreshMode(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE)
                .build());
    }

    @Test
    public void testBlocking_requiresExpireAfterWrite() {
        assertThrows(IllegalArgumentException.class, () -> LocalCacheOptions.builder()
                .refreshMode(LocalCacheOptions.RefreshMode.BLOCKING)
                .build());
    }

    @Test
    public void testMaximumSize_mustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> LocalCacheOptions.builder()
                .maximumSize(0)
                .build());
    }

    @Test
    public void testStaleWhileRevalidate() {
        LocalCacheOptions options = LocalCacheOptions.builder()
                .maximumSize(10)
                .refreshAfterWrite(Duration.ofSeconds(1L))
                .refreshMode(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE)
                .build();
        assertEquals(Duration.ofSeconds(1L), options.getRefreshAfterWrite());
        assertEquals(LocalCacheOptions.RefreshMode.STALE_WHILE_REVALIDATE, options.getRefreshMode());
    }

}
