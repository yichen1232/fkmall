package com.fangkuai.fk.ware.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.ware.entity.WareInfoEntity;
import com.fangkuai.fk.ware.vo.FareVo;

import java.util.Map;

/**
 * 仓库信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 16:03:46
 */
public interface WareInfoService extends IService<WareInfoEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 查运费，同时把收货地址带回去（订单服务建单要用地址填 receiver_* 字段）
     * 返回值必须是 FareVo{address, fare}，和 order 的 WmsFeignService#getFare 对齐
     */
    FareVo getFare(Long addrId);
}

