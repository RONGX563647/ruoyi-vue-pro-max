package cn.iocoder.yudao.framework.dict.core;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.iocoder.yudao.framework.common.biz.system.dict.DictDataCommonApi;
import cn.iocoder.yudao.framework.common.util.cache.CacheUtils;
import cn.iocoder.yudao.framework.common.util.cache.core.LocalCache;
import cn.iocoder.yudao.framework.common.biz.system.dict.dto.DictDataRespDTO;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.util.List;

import static cn.iocoder.yudao.framework.common.util.collection.CollectionUtils.convertList;

/**
 * 字典工具类
 *
 * @author 芋道源码
 */
@Slf4j
public class DictFrameworkUtils {

    private static DictDataCommonApi dictDataApi;

    /**
     * 针对 dictType 的字段数据缓存
     *
     * <p>使用懒加载的 Holder：缓存实现可能在 Spring 容器就绪后才确定，避免静态字段过早初始化。</p>
     */
    private static final class DictDataCacheHolder {

        private static final LocalCache<String, List<DictDataRespDTO>> GET_DICT_DATA_CACHE =
                CacheUtils.buildAsyncReloadingCache(Duration.ofMinutes(1L), // 过期时间 1 分钟
                        dictType -> dictDataApi.getDictDataList(dictType));

    }

    public static void init(DictDataCommonApi dictDataApi) {
        DictFrameworkUtils.dictDataApi = dictDataApi;
        log.info("[init][初始化 DictFrameworkUtils 成功]");
    }

    public static void clearCache() {
        DictDataCacheHolder.GET_DICT_DATA_CACHE.invalidateAll();
    }

    public static String parseDictDataLabel(String dictType, Integer value) {
        if (value == null) {
            return null;
        }
        return parseDictDataLabel(dictType, String.valueOf(value));
    }

    public static String parseDictDataLabel(String dictType, String value) {
        List<DictDataRespDTO> dictDatas = DictDataCacheHolder.GET_DICT_DATA_CACHE.get(dictType);
        DictDataRespDTO dictData = CollUtil.findOne(dictDatas, data -> ObjUtil.equals(data.getValue(), value));
        return dictData != null ? dictData.getLabel(): null;
    }

    public static List<String> getDictDataLabelList(String dictType) {
        List<DictDataRespDTO> dictDatas = DictDataCacheHolder.GET_DICT_DATA_CACHE.get(dictType);
        return convertList(dictDatas, DictDataRespDTO::getLabel);
    }

    public static String parseDictDataValue(String dictType, String label) {
        List<DictDataRespDTO> dictDatas = DictDataCacheHolder.GET_DICT_DATA_CACHE.get(dictType);
        DictDataRespDTO dictData = CollUtil.findOne(dictDatas, data -> ObjUtil.equals(data.getLabel(), label));
        return dictData!= null ? dictData.getValue(): null;
    }

    public static List<String> getDictDataValueList(String dictType) {
        List<DictDataRespDTO> dictDatas = DictDataCacheHolder.GET_DICT_DATA_CACHE.get(dictType);
        return convertList(dictDatas, DictDataRespDTO::getValue);
    }
}
