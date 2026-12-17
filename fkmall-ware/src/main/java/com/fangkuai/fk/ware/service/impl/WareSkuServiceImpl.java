package com.fangkuai.fk.ware.service.impl;


import com.alibaba.cloud.commons.lang.StringUtils;
import com.alibaba.fastjson.TypeReference;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.exception.NoStockException;
import com.fangkuai.common.to.OrderTo;
import com.fangkuai.common.to.SkuHasStockVo;
import com.fangkuai.common.to.mq.StockDetailTo;
import com.fangkuai.common.to.mq.StockLockedTo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.ware.dao.WareSkuDao;
import com.fangkuai.fk.ware.entity.WareOrderTaskDetailEntity;
import com.fangkuai.fk.ware.entity.WareOrderTaskEntity;
import com.fangkuai.fk.ware.entity.WareSkuEntity;
import com.fangkuai.fk.ware.feign.OrderFeignService;
import com.fangkuai.fk.ware.feign.ProductFeignService;
import com.fangkuai.fk.ware.service.WareOrderTaskDetailService;
import com.fangkuai.fk.ware.service.WareOrderTaskService;
import com.fangkuai.fk.ware.service.WareSkuService;
import com.fangkuai.fk.ware.vo.OrderItemVo;
import com.fangkuai.fk.ware.vo.OrderVo;
import com.fangkuai.fk.ware.vo.WareSkuLockVo;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
/*
 * 【这里不能挂 @RabbitListener】
 * 原来类上有个 @RabbitListener(queues = "stock.release.stock.queue")，同时
 * listener/StockReleaseListener 也监听了同一个队列 —— 两个消费者抢同一个队列，
 * 而且本类里那个"处理解锁"的方法没有 @RabbitHandler（Spring 要求类级监听必须配 @RabbitHandler），
 * 结果消息被本类抢走却找不到处理方法 -> 直接报错/重回队列，
 * StockReleaseListener 反而收不到消息，库存解锁时好时坏。
 *
 * 真正的消费入口统一放在 listener/StockReleaseListener（它按消息类型分
 * StockLockedTo / OrderTo 两个 @RabbitHandler），本类只负责业务实现（unlockStock）。
 */
@Service("wareSkuService")
@RequiredArgsConstructor
public class WareSkuServiceImpl extends ServiceImpl<WareSkuDao, WareSkuEntity> implements WareSkuService {

    private final ProductFeignService productFeignService;
    private final WareSkuDao wareSkuDao;
    private final RabbitTemplate rabbitTemplate;
    private final WareOrderTaskService orderTaskService;
    private final WareOrderTaskDetailService orderTaskDetailService;
    private final OrderFeignService orderFeignService;


    private void unLockStock(Long skuId, Long wareId, Integer num,Long taskDetailId){
        wareSkuDao.unLockStock(skuId, wareId, num);
        //更新工单
        WareOrderTaskDetailEntity entity = new WareOrderTaskDetailEntity();
        entity.setId(taskDetailId);
        entity.setLockStatus(2);
        orderTaskDetailService.updateById(entity);
    }



    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        QueryWrapper<WareSkuEntity> wrapper = new QueryWrapper<>();
        String skuId = (String) params.get("skuId");
        if (StringUtils.isNotEmpty(skuId)) {
            wrapper.eq("sku_id", skuId);
        }

        String wareId = (String) params.get("wareId");
        if (StringUtils.isNotEmpty(wareId)) {
            wrapper.eq("ware_id", wareId);
        }

        IPage<WareSkuEntity> page = this.page(
                new Query<WareSkuEntity>().getPage(params),
                wrapper
        );

        return new PageUtils(page);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void addStock(Long skuId, Long wareId, Integer skuNum) {
        List<WareSkuEntity> entityList = baseMapper.selectList(
                new QueryWrapper<WareSkuEntity>().eq("sku_id", skuId).eq("ware_id", wareId));
        if (entityList == null || entityList.isEmpty()) {
            WareSkuEntity entity = new WareSkuEntity();
            entity.setSkuId(skuId);
            entity.setWareId(wareId);
            entity.setStock(skuNum);
            entity.setStockLocked(0);
            entity.setSkuName(remoteSkuName(skuId));
            baseMapper.insert(entity);
        } else {
            baseMapper.addStock(skuId, wareId, skuNum);
        }
    }

    private String remoteSkuName(Long skuId) {
        try {
            R info = productFeignService.info(skuId);
            if (info.getCode() != null && info.getCode() == 0) {
                Map<String, Object> data = (Map<String, Object>) info.get("skuInfo");
                if (data != null && data.get("skuName") != null) {
                    return String.valueOf(data.get("skuName"));
                }
            }
        } catch (Exception e) {
            log.warn("远程查询 sku 名称失败，skuId={}", skuId, e);
        }
        return null;
    }

    @Override
    public List<SkuHasStockVo> getSkuHasStock(List<Long> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            return Collections.emptyList();
        }

        // 一次查出这批 SKU 在所有仓库的库存记录，再在内存里按 skuId 汇总
        // （原实现是循环里每个 SKU 查一次库，N+1；而且 getSkuStock 那个 XML 写的是 sku_id in #{skuId}，本身就是错的）
        List<WareSkuEntity> wareSkus = baseMapper.selectList(
                new QueryWrapper<WareSkuEntity>().in("sku_id", skuIds));

        Map<Long, Long> stockMap = wareSkus.stream()
                .collect(Collectors.groupingBy(WareSkuEntity::getSkuId,
                        Collectors.summingLong(wareSku -> {
                            int stock = wareSku.getStock() == null ? 0 : wareSku.getStock();
                            int locked = wareSku.getStockLocked() == null ? 0 : wareSku.getStockLocked();
                            return stock - locked;
                        })));

        return skuIds.stream().map(skuId -> {
            SkuHasStockVo vo = new SkuHasStockVo();
            vo.setSkuId(skuId);
            // 可用库存 = 总库存 - 锁定库存，大于 0 才算有货
            vo.setHasStock(stockMap.getOrDefault(skuId, 0L) > 0);
            return vo;
        }).collect(Collectors.toList());
    }


    @Override
    @Transactional(rollbackFor = NoStockException.class)
    public Boolean orderLockStock(WareSkuLockVo vo) {

        // 工单是「这张订单锁了哪些库存」的凭据。原来只 setOrderSn 就 save，
        // 结果后台「库存工作单」里除了一串订单号，创建时间/状态/仓库/商品全是空的。
        // 这里把工单自己就能确定的信息一次写全；
        // 收货人、电话、地址属于订单侧数据（ware 服务没有 order 的字段），由后台补录或后续同步。
        WareOrderTaskEntity taskEntity = new WareOrderTaskEntity();
        taskEntity.setOrderSn(vo.getOrderSn());
        taskEntity.setCreateTime(new Date());
        // 0-锁定中：下单只锁库存，支付成功后才由订单流程改成 2-已扣减
        taskEntity.setTaskStatus(0);
        taskEntity.setPaymentWay(1);
        taskEntity.setOrderBody(buildOrderBody(vo.getLocks()));
        taskEntity.setTaskComment("下单锁定库存自动生成");
        orderTaskService.save(taskEntity);

        //1.按照下单的收获地址，找到就近仓库
        //2.找到商品再哪个仓库有库存
        List<OrderItemVo> locks = vo.getLocks();
        // skuId -> 商品标题：明细表的 sku_name 原来硬编码成空串，后台只能看到 skuId
        Map<Long, String> skuTitleMap = locks.stream().collect(Collectors.toMap(
                OrderItemVo::getSkuId,
                item -> item.getTitle() == null ? "" : item.getTitle(),
                (first, second) -> first));

        List<SkuWareHasStock> collect = locks.stream().map(item -> {
            SkuWareHasStock stock = new SkuWareHasStock();
            Long skuId = item.getSkuId();
            stock.setNum(item.getCount());
            stock.setSkuId(skuId);
            List<Long> wareIds= wareSkuDao.listWareIdHasSKuStock(skuId);
            stock.setWareId(wareIds);
            return stock;
        }).collect(Collectors.toList());

        Boolean allLock = true;
        // 实际出库的仓库（第一件商品锁到的那个），最后回写到工单上，后台「仓库」列才有值
        Long servedWareId = null;
        //锁定库存
        for (SkuWareHasStock hasStock : collect){
            Boolean skuStocked = false;
            Long skuId= hasStock.getSkuId();
            List<Long> wareIds =hasStock.getWareId();
            if (wareIds == null || wareIds.isEmpty()){
                throw new NoStockException(skuId);
            }
            for (Long wareId : wareIds){
                Long count=  wareSkuDao.lockSkuStock(skuId,wareId,hasStock.getNum());
                if (count == 1){
                    skuStocked =true;
                    if (servedWareId == null) {
                        servedWareId = wareId;
                    }

                    WareOrderTaskDetailEntity orderTaskDetail = new WareOrderTaskDetailEntity(null,skuId,
                            skuTitleMap.getOrDefault(skuId, ""),hasStock.getNum(),taskEntity.getId(),wareId,1);
                    orderTaskDetailService.save(orderTaskDetail);
                    StockLockedTo stockLockedTo = new StockLockedTo();
                    stockLockedTo.setId(taskEntity.getId());
                    StockDetailTo stockDetailTo = new StockDetailTo();
                    BeanUtils.copyProperties(orderTaskDetail, stockDetailTo);
                    stockLockedTo.setDetailTo(stockDetailTo);
                    rabbitTemplate.convertAndSend("stock-event-exchange",
                            "stock.locked",
                            stockLockedTo);
                    break;
                }else {
                    skuStocked =false;
                }
            }
            if (skuStocked  == false) {
                throw new NoStockException(skuId);
            }
        }

        // 回写出库仓库，列表里的「仓库」列才不会永远是空
        if (servedWareId != null) {
            taskEntity.setWareId(servedWareId);
            orderTaskService.updateById(taskEntity);
        }

        return true;
    }

    /**
     * 订单描述：把这次锁库存的商品拼成「商品A × 2；商品B × 1」
     * 后台库存工作单直接展示这一列，比只给一个订单号有用。
     */
    private String buildOrderBody(List<OrderItemVo> locks) {
        if (locks == null || locks.isEmpty()) {
            return null;
        }
        return locks.stream()
                .map(item -> (item.getTitle() == null ? ("sku " + item.getSkuId()) : item.getTitle())
                        + " × " + (item.getCount() == null ? 1 : item.getCount()))
                .collect(Collectors.joining("；"));
    }

    @Data
    class SkuWareHasStock{
        Long skuId;
        private Integer num;
        List<Long> wareId;
    }

    /**
     * 解锁库存（路径一：锁库存成功后发的延迟消息 stock.locked，2 分钟后到期回到这里）
     *
     * <p>加 @Transactional：回滚 ware_sku.stock_locked + 更新 work_task_detail.lock_status
     * 必须是一个事务，否则可能只回滚了库存、工单还停在"已锁定"，
     * 下次这条消息重投时又会被判成"已解锁"而跳过。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unlockStock(StockLockedTo to) {
        StockDetailTo detail = to.getDetailTo();
        Long skuId = detail.getSkuId();
        Long detailId = detail.getId();
        //解锁

        //1.查询数据库关于这个订单的信息
        //有
        //没有：库存锁定失败了，库存回滚了，这种情况无需解锁
        WareOrderTaskDetailEntity byId = orderTaskDetailService.getById(detailId);
        if (byId != null){
            //解锁
            Long id =to.getId();
            WareOrderTaskEntity taskEntity = orderTaskService.getById(id);
            String orderSn = taskEntity.getOrderSn();
            R r = orderFeignService.getOrderStatus(orderSn);
            if (r.getCode() == 0){
                OrderVo data = r.getData(new TypeReference<OrderVo>() {
                });
                if (data == null || data.getStatus() == 4){
                    if (byId.getLockStatus() == 1){
                        unLockStock(detail.getSkuId(),detail.getWareId(),detail.getSkuNum(),detailId);;

                    }
                }
            }else {

                throw new RuntimeException("远程服务失败");
            }
        }else {
        }
    }

    //防止订单服务卡顿
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unlockStock(OrderTo orderTo) {
        String orderSn = orderTo.getOrderSn();
        //查最新的状态,防止重复解锁库存
        WareOrderTaskEntity task = orderTaskService.getTaskByOrderSn(orderSn);
        /*
         * 【必须判空】不是每个关掉的订单都锁过库存：
         *   - 锁库存失败/价格没通过而回滚的单；
         *   - 秒杀单（走的是另一条链路，没有库存工作单）；
         * 这些订单被关单时也会收到 order.release.other，这里 task 就是 null。
         * 不判空 -> task.getId() 直接 NPE -> StockReleaseListener 走 basicReject(requeue=true)
         * -> 这条消息永远消费不掉，日志被刷爆。
         */
        if (task == null) {
            log.info("订单 {} 没有库存锁定记录，无需解锁库存", orderSn);
            return;
        }
        Long id = task.getId();
        List<WareOrderTaskDetailEntity> entities = orderTaskDetailService.list(new QueryWrapper<WareOrderTaskDetailEntity>()
                .eq("task_id", id)
                .eq("lock_status", 1)
        );
        for (WareOrderTaskDetailEntity entity : entities){
            unLockStock(entity.getSkuId(), entity.getWareId(), entity.getSkuNum(), entity.getId());
        }

    }
}
