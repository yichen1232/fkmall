package com.fangkuai.fk.ware.service.impl;

import com.alibaba.fastjson.TypeReference;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.ware.feign.MemberFeignService;
import com.fangkuai.fk.ware.vo.FareVo;
import com.fangkuai.fk.ware.vo.MemberAddressVo;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.ware.dao.WareInfoDao;
import com.fangkuai.fk.ware.entity.WareInfoEntity;
import com.fangkuai.fk.ware.service.WareInfoService;


@Service("wareInfoService")
@RequiredArgsConstructor
public class WareInfoServiceImpl extends ServiceImpl<WareInfoDao, WareInfoEntity> implements WareInfoService {

    private final MemberFeignService memberFeignService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        QueryWrapper<WareInfoEntity> wrapper = new QueryWrapper<WareInfoEntity>();
        String key = (String) params.get("key");
        if (StringUtils.isNotEmpty(key)) {
            wrapper.and(w -> w.eq("id", key)
                    .or().like("name", key)
                    .or().like("address", key)
                    .or().like("areacode", key));
        }

        IPage<WareInfoEntity> page = this.page(
                new Query<WareInfoEntity>().getPage(params),
                wrapper
        );

        return new PageUtils(page);
    }

    /**
     * 计算运费（顺便把收货地址一起带回去，订单服务建单时要用地址填 receiver_* 字段）
     *
     * 【两处原来不对的地方】
     * 1) 取地址的 key 用错了：会员服务的 /info/{id} 返回的是
     *      R.ok().put("memberReceiveAddress", entity)
     *    所以必须用 getData("memberReceiveAddress", ...)，
     *    用无参的 getData(...)（等于读 "data"）永远拿到 null。
     * 2) 返回值类型：订单服务 WmsFeignService#getFare 期望的是 FareVo{address, fare}，
     *    原来返回裸 BigDecimal，JSON 结构对不上（order 那边 getData(TypeReference<FareVo>) 会拿到 null）。
     *
     * 运费算法：拿手机号最后一位当运费（纯演示用）。
     */
    @Override
    public FareVo getFare(Long addrId) {
        FareVo fareVo = new FareVo();
        R r = memberFeignService.info(addrId);
        MemberAddressVo address = r.getData("memberReceiveAddress", new TypeReference<MemberAddressVo>() {});
        if (address == null) {
            return null;
        }
        String phone = address.getPhone();
        if (StringUtils.isEmpty(phone)) {
            return null;
        }
        String lastChar = phone.substring(phone.length() - 1);
        fareVo.setFare(new BigDecimal(lastChar));
        fareVo.setAddress(address);
        return fareVo;
    }
}