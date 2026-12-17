package com.fangkuai.fk.product.dao;

import com.fangkuai.fk.product.entity.SpuInfoEntity;
import com.fangkuai.fk.product.vo.SkuFreeShippingVo;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * spu信息
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
@Mapper
public interface SpuInfoDao extends BaseMapper<SpuInfoEntity> {

    /**
     * 按 SKU 批量查包邮状态
     *
     * <p>包邮已经下放到 SKU 级（``pms_sku_info.free_shipping``），下单时「整单是否全包邮」只看这一列；
     * ``pms_spu_info.free_shipping`` 只保留成商品级默认值（发布商品 / SPU 列表开关时同步下来）。
     *
     * <p>用 IFNULL 兜底：老数据 free_shipping 可能是 NULL，按不包邮处理。
     */
    @Select("<script>"
            + "SELECT sku_id AS skuId, IFNULL(free_shipping, 0) AS freeShipping"
            + "  FROM pms_sku_info"
            + " WHERE sku_id IN <foreach collection='skuIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<SkuFreeShippingVo> selectSkuFreeShipping(@Param("skuIds") List<Long> skuIds);
}
