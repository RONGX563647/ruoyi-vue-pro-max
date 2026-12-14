package cn.iocoder.yudao.framework.common.util.cache.core;

import java.time.Duration;
import java.util.Objects;

/**
 * 本地缓存的配置项。
 *
 * <p>只描述与具体缓存框架无关的通用语义，具体框架负责把配置映射到自身 API。</p>
 *
 * @author 芋道源码
 */
public final class LocalCacheOptions {

    /**
     * 默认最大缓存数量
     */
    public static final int MAXIMUM_SIZE_DEFAULT = 10_000;

    /**
     * 缓存刷新模式
     */
    public enum RefreshMode {

        /**
         * 不刷新：只依赖过期或无过期
         */
        NONE,
        /**
         * 阻塞刷新：缓存过期后，由触发加载的线程同步加载，其它线程返回旧值（如果框架支持）
         */
        BLOCKING,
        /**
         * 异步刷新：缓存到期后，由后台线程异步重新加载，读线程返回旧值
         */
        STALE_WHILE_REVALIDATE

    }

    private final int maximumSize;
    private final Duration expireAfterWrite;
    private final Duration refreshAfterWrite;
    private final RefreshMode refreshMode;

    private LocalCacheOptions(Builder builder) {
        this.maximumSize = builder.maximumSize;
        this.expireAfterWrite = builder.expireAfterWrite;
        this.refreshAfterWrite = builder.refreshAfterWrite;
        this.refreshMode = builder.refreshMode;
        validate();
    }

    private void validate() {
        if (maximumSize <= 0) {
            throw new IllegalArgumentException("maximumSize 必须大于 0");
        }
        if (expireAfterWrite != null && expireAfterWrite.isNegative()) {
            throw new IllegalArgumentException("expireAfterWrite 不能为负数");
        }
        if (refreshAfterWrite != null && refreshAfterWrite.isNegative()) {
            throw new IllegalArgumentException("refreshAfterWrite 不能为负数");
        }
        if (refreshMode == RefreshMode.STALE_WHILE_REVALIDATE && refreshAfterWrite == null) {
            throw new IllegalArgumentException("STALE_WHILE_REVALIDATE 模式必须配置 refreshAfterWrite");
        }
        if (refreshMode == RefreshMode.BLOCKING && expireAfterWrite == null) {
            throw new IllegalArgumentException("BLOCKING 模式必须配置 expireAfterWrite");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static LocalCacheOptions defaults() {
        return builder().build();
    }

    public int getMaximumSize() {
        return maximumSize;
    }

    public Duration getExpireAfterWrite() {
        return expireAfterWrite;
    }

    public Duration getRefreshAfterWrite() {
        return refreshAfterWrite;
    }

    public RefreshMode getRefreshMode() {
        return refreshMode;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LocalCacheOptions)) {
            return false;
        }
        LocalCacheOptions that = (LocalCacheOptions) o;
        return maximumSize == that.maximumSize
                && Objects.equals(expireAfterWrite, that.expireAfterWrite)
                && Objects.equals(refreshAfterWrite, that.refreshAfterWrite)
                && refreshMode == that.refreshMode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(maximumSize, expireAfterWrite, refreshAfterWrite, refreshMode);
    }

    @Override
    public String toString() {
        return "LocalCacheOptions{" +
                "maximumSize=" + maximumSize +
                ", expireAfterWrite=" + expireAfterWrite +
                ", refreshAfterWrite=" + refreshAfterWrite +
                ", refreshMode=" + refreshMode +
                '}';
    }

    public static final class Builder {

        private int maximumSize = MAXIMUM_SIZE_DEFAULT;
        private Duration expireAfterWrite;
        private Duration refreshAfterWrite;
        private RefreshMode refreshMode = RefreshMode.NONE;

        private Builder() {
        }

        public Builder maximumSize(int maximumSize) {
            this.maximumSize = maximumSize;
            return this;
        }

        public Builder expireAfterWrite(Duration expireAfterWrite) {
            this.expireAfterWrite = expireAfterWrite;
            return this;
        }

        public Builder refreshAfterWrite(Duration refreshAfterWrite) {
            this.refreshAfterWrite = refreshAfterWrite;
            return this;
        }

        public Builder refreshMode(RefreshMode refreshMode) {
            this.refreshMode = Objects.requireNonNull(refreshMode, "refreshMode 不能为空");
            return this;
        }

        public LocalCacheOptions build() {
            return new LocalCacheOptions(this);
        }

    }

}
