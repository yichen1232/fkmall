package com.fangkuai.fk.ware.service.impl;

import com.fangkuai.common.constant.WareConstant;
import com.fangkuai.fk.ware.entity.PurchaseDetailEntity;
import com.fangkuai.fk.ware.service.PurchaseDetailService;
import com.fangkuai.fk.ware.service.WareSkuService;
import com.fangkuai.fk.ware.vo.MergeVo;
import com.fangkuai.fk.ware.vo.PurchaseDoneVo;
import com.fangkuai.fk.ware.vo.PurchaseItemDoneVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.ware.dao.PurchaseDao;
import com.fangkuai.fk.ware.entity.PurchaseEntity;
import com.fangkuai.fk.ware.service.PurchaseService;
import org.springframework.transaction.annotation.Transactional;


@Service("purchaseService")
@RequiredArgsConstructor
public class PurchaseServiceImpl extends ServiceImpl<PurchaseDao, PurchaseEntity> implements PurchaseService {

    private final PurchaseDetailService detailService;
    private final WareSkuService wareSkuService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<PurchaseEntity> page = this.page(
                new Query<PurchaseEntity>().getPage(params),
                new QueryWrapper<PurchaseEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public PageUtils queryPageUnreceivePurchase(Map<String, Object> params) {

        IPage<PurchaseEntity> page = this.page(
                new Query<PurchaseEntity>().getPage(params),
                new QueryWrapper<PurchaseEntity>()
                        .eq("status", 0)
                        .or().eq("status", 1)
        );

        return new PageUtils(page);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void mergePurchase(MergeVo mergeVo) {
        Long purchaseId = mergeVo.getPurchaseId();
        if (purchaseId == null) {
            PurchaseEntity purchaseEntity = new PurchaseEntity();
            purchaseEntity.setStatus(WareConstant.PurchaseStatusEnum.CREATED.getCode());
            purchaseEntity.setCreateTime(new Date());
            purchaseEntity.setUpdateTime(new Date());
            this.save(purchaseEntity);
            purchaseId = purchaseEntity.getId();
        }

        PurchaseEntity purchase = this.getById(purchaseId);
        if (purchase == null) {
            throw new IllegalArgumentException("采购单不存在");
        }
        if (purchase.getStatus() != WareConstant.PurchaseStatusEnum.CREATED.getCode()
                && purchase.getStatus() != WareConstant.PurchaseStatusEnum.ASSIGNED.getCode()) {
            throw new IllegalArgumentException("采购单状态错误");
        }

        List<Long> items = mergeVo.getItems();
        detailService.listByIds(items).forEach(detail -> {
            if (detail.getStatus() != WareConstant.PurchaseDetailStatusEnum.CREATED.getCode()
                    && detail.getStatus() != WareConstant.PurchaseDetailStatusEnum.ASSIGNED.getCode()) {
                throw new IllegalArgumentException("正在采购，无法进行分配");
            }
        });
        Long finalPurchaseId = purchaseId;
        List<PurchaseDetailEntity> collect = items.stream().map(i -> {
            PurchaseDetailEntity detailEntity = new PurchaseDetailEntity();
            detailEntity.setId(i);
            detailEntity.setPurchaseId(finalPurchaseId);
            detailEntity.setStatus(WareConstant.PurchaseDetailStatusEnum.ASSIGNED.getCode());
            return detailEntity;
        }).collect(Collectors.toList());

        detailService.updateBatchById(collect);

        // 合并完把采购单的「总金额 / 仓库 / 更新时间」汇总回写。
        // 原来这里只更新了 update_time，导致采购单页面的金额和仓库永远是空的。
        refreshPurchaseSummary(purchaseId);
    }

    /**
     * 按采购单下的明细重算汇总字段
     *
     * 总金额 = Σ(采购价 × 数量)；仓库取第一条有仓库的明细
     * （一张采购单理论上只对应一个仓库，这里不强制校验）。
     */
    private void refreshPurchaseSummary(Long purchaseId) {
        List<PurchaseDetailEntity> details = detailService.listDetailByPurchaseId(purchaseId);

        BigDecimal amount = BigDecimal.ZERO;
        Long wareId = null;
        for (PurchaseDetailEntity detail : details) {
            if (detail.getSkuPrice() != null && detail.getSkuNum() != null) {
                amount = amount.add(detail.getSkuPrice().multiply(BigDecimal.valueOf(detail.getSkuNum())));
            }
            if (wareId == null && detail.getWareId() != null) {
                wareId = detail.getWareId();
            }
        }

        PurchaseEntity purchaseEntity = new PurchaseEntity();
        purchaseEntity.setId(purchaseId);
        purchaseEntity.setAmount(amount);
        purchaseEntity.setWareId(wareId);
        purchaseEntity.setUpdateTime(new Date());
        this.updateById(purchaseEntity);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void received(List<Long> ids) {
        List<PurchaseEntity> collect = ids.stream()
                .map(this::getById)
                .filter(Objects::nonNull)
                .filter(item -> item.getStatus() == WareConstant.PurchaseStatusEnum.CREATED.getCode()
                        || item.getStatus() == WareConstant.PurchaseStatusEnum.ASSIGNED.getCode())
                .map(item -> {
                    item.setStatus(WareConstant.PurchaseStatusEnum.RECEIVE.getCode());
                    item.setUpdateTime(new Date());
                    return item;
                }).collect(Collectors.toList());
        this.updateBatchById(collect);

        collect.forEach(item -> {
            List<PurchaseDetailEntity> updates = detailService.listDetailByPurchaseId(item.getId())
                    .stream().map(entity -> {
                        PurchaseDetailEntity detailEntity = new PurchaseDetailEntity();
                        detailEntity.setId(entity.getId());
                        detailEntity.setStatus(WareConstant.PurchaseDetailStatusEnum.BUYING.getCode());
                        return detailEntity;
                    }).collect(Collectors.toList());
            detailService.updateBatchById(updates);
        });
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void done(PurchaseDoneVo doneVo) {

        Long id = doneVo.getId();

        Boolean flag = true;
        List<PurchaseItemDoneVo> items = doneVo.getItems();

        List<PurchaseDetailEntity> updates = new ArrayList<>();
        for (PurchaseItemDoneVo item : items) {
            PurchaseDetailEntity detailEntity = new PurchaseDetailEntity();
            if (item.getStatus() == WareConstant.PurchaseDetailStatusEnum.HASERROR.getCode()) {
                flag = false;
                detailEntity.setStatus(item.getStatus());
            }else {
                detailEntity.setStatus(WareConstant.PurchaseDetailStatusEnum.FINISH.getCode());
                PurchaseDetailEntity entity = detailService.getById(item.getItemId());
                wareSkuService.addStock(entity.getSkuId(), entity.getWareId(),entity.getSkuNum());
            }
            detailEntity.setId(item.getItemId());
            updates.add(detailEntity);
        }

        detailService.updateBatchById(updates);

        //改变采购单状态
        PurchaseEntity purchaseEntity = new PurchaseEntity();
        purchaseEntity.setId(id);
        purchaseEntity.setUpdateTime(new Date());
        purchaseEntity.setStatus(flag ? WareConstant.PurchaseStatusEnum.FINISH.getCode() : WareConstant.PurchaseStatusEnum.HASERROR.getCode());
        this.updateById(purchaseEntity);
    }
}