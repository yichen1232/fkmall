package com.fangkuai.fk.ware.controller;

import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.fk.ware.entity.WareOrderTaskEntity;
import com.fangkuai.fk.ware.service.WareOrderTaskService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 库存工作单
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 16:03:46
 */
@RestController
@RequestMapping("ware/wareordertask")
public class WareOrderTaskController {

    /** 只有这个状态的工单允许改/删；1 已解锁、2 已扣减 都算已执行/已过账 */
    private static final int TASK_STATUS_LOCKED = 0;

    @Autowired
    private WareOrderTaskService wareOrderTaskService;

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("ware:wareordertask:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = wareOrderTaskService.queryPage(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("ware:wareordertask:info")
    public R info(@PathVariable("id") Long id){
		WareOrderTaskEntity wareOrderTask = wareOrderTaskService.getById(id);

        return R.ok().put("wareOrderTask", wareOrderTask);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("ware:wareordertask:save")
    public R save(@RequestBody WareOrderTaskEntity wareOrderTask){
		wareOrderTaskService.save(wareOrderTask);

        return R.ok();
    }

    /**
     * 修改
     *
     * 业务规则：只有「锁定中」(task_status=0) 的工单可改。
     * 已解锁 / 已扣减 属于「已执行 / 已过账」，改了就破坏账实一致
     * （库存已经按这张工单动过，改单据等于伪造凭证），所以后端直接拒。
     * 前端虽然也会把按钮置灰，但接口必须自己兜底，否则绕过页面照样能改。
     */
    @RequestMapping("/update")
    //@RequiresPermissions("ware:wareordertask:update")
    public R update(@RequestBody WareOrderTaskEntity wareOrderTask){
        R rejected = rejectIfExecuted(wareOrderTask.getId());
        if (rejected != null) {
            return rejected;
        }
		wareOrderTaskService.updateById(wareOrderTask);

        return R.ok();
    }

    /**
     * 删除
     *
     * 同一条规则：已执行/已过账的工单不允许删除，否则库存流水和工单就对不上了。
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("ware:wareordertask:delete")
    public R delete(@RequestBody Long[] ids){
        for (Long id : ids) {
            R rejected = rejectIfExecuted(id);
            if (rejected != null) {
                return rejected;
            }
        }
		wareOrderTaskService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

    /** 已执行/已过账的工单不允许改删；返回 null 表示可以操作 */
    private R rejectIfExecuted(Long id) {
        if (id == null) {
            return null;
        }
        WareOrderTaskEntity exists = wareOrderTaskService.getById(id);
        if (exists == null) {
            return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(), "工单不存在：" + id);
        }
        Integer status = exists.getTaskStatus();
        if (status != null && status != TASK_STATUS_LOCKED) {
            return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(),
                    "工单 " + id + " 状态为「" + taskStatusText(status) + "」，已执行/已过账，不允许修改或删除");
        }
        return null;
    }

    private String taskStatusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case 1:
                return "已解锁";
            case 2:
                return "已扣减";
            default:
                return "锁定中";
        }
    }

}
