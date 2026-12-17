package com.ruoyi.web.controller.system;

import java.util.HashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.utils.SecurityUtils;

/**
 * 商户身份接口
 *
 * <p>只给网关用：网关带着后台用户的令牌调用这里，拿到 {@code merchantId} 后通过
 * {@code X-Merchant-Id} 透传给商城微服务，微服务据此做数据隔离。</p>
 *
 * <p>约定：</p>
 * <ul>
 *   <li>超级管理员（user_id=1 或角色标识为 admin）→ {@code merchantId = null}，表示看全部数据；</li>
 *   <li>普通账号 → {@code merchantId = 该用户的 dept_id}</li>
 * </ul>
 *
 * <p>这里把「商户」建模成若依的部门（{@code sys_dept}）：注册时自动为该账号建一个商户部门并挂上去，
 * 这样不用给 {@code sys_user} 加字段，用户管理里也能直接看到他是哪个商户。</p>
 *
 * @author fk
 */
@RestController
@RequestMapping("/merchant")
public class MerchantController {

    private static final String ROLE_ADMIN = "admin";

    @GetMapping("/context")
    public AjaxResult context() {
        LoginUser loginUser = SecurityUtils.getLoginUser();
        SysUser user = loginUser.getUser();
        boolean admin = isAdmin(user);

        Map<String, Object> data = new HashMap<>(4);
        data.put("admin", admin);
        data.put("userId", user.getUserId());
        // 管理员 → null：微服务收到"没有商户"就不过滤，效果就是"全都能看到"
        // 普通账号但没挂部门 → 0：按 merchant_id = 0 过滤，看不到任何数据（宁可见不到，也不能越权看全部）
        data.put("merchantId", admin ? null : (user.getDeptId() == null ? Long.valueOf(0L) : user.getDeptId()));
        return AjaxResult.success(data);
    }

    private boolean isAdmin(SysUser user) {
        if (user == null) {
            return false;
        }
        if (user.isAdmin()) {
            return true;
        }
        if (user.getRoles() != null) {
            for (SysRole role : user.getRoles()) {
                if (ROLE_ADMIN.equals(role.getRoleKey())) {
                    return true;
                }
            }
        }
        return false;
    }
}
