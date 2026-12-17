package com.ruoyi.framework.web.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.common.constant.CacheConstants;
import com.ruoyi.common.constant.Constants;
import com.ruoyi.common.constant.UserConstants;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.RegisterBody;
import com.ruoyi.common.core.redis.RedisCache;
import com.ruoyi.common.exception.user.CaptchaException;
import com.ruoyi.common.exception.user.CaptchaExpireException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.MessageUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.framework.manager.AsyncManager;
import com.ruoyi.framework.manager.factory.AsyncFactory;
import com.ruoyi.system.service.ISysConfigService;
import com.ruoyi.system.service.ISysDeptService;
import com.ruoyi.system.service.ISysUserService;

import java.util.List;

/**
 * 注册校验方法
 * 
 * @author ruoyi
 */
@Component
public class SysRegisterService
{
    private static final Logger log = LoggerFactory.getLogger(SysRegisterService.class);

    /** 是否开启"注册即商户"（true 时注册会自动建商户部门） */
    private static final String CONFIG_MERCHANT_ENABLED = "sys.account.merchantEnabled";

    /** 商户部门挂在哪个父部门下 */
    private static final String CONFIG_MERCHANT_PARENT = "sys.account.merchantParentDeptId";

    /** 注册用户默认角色 id，对应角色管理里"商户"那一条 */
    private static final String CONFIG_DEFAULT_ROLE = "sys.account.defaultRoleId";

    /** 未配置父部门时的兜底值：若依默认的"若依科技"部门 */
    private static final Long DEFAULT_PARENT_DEPT_ID = 100L;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private ISysDeptService deptService;

    @Autowired
    private RedisCache redisCache;

    /**
     * 注册
     */
    public String register(RegisterBody registerBody)
    {
        String msg = "", username = registerBody.getUsername(), password = registerBody.getPassword();
        SysUser sysUser = new SysUser();
        sysUser.setUserName(username);

        // 验证码开关
        boolean captchaEnabled = configService.selectCaptchaEnabled();
        if (captchaEnabled)
        {
            validateCaptcha(username, registerBody.getCode(), registerBody.getUuid());
        }

        if (StringUtils.isEmpty(username))
        {
            msg = "用户名不能为空";
        }
        else if (StringUtils.isEmpty(password))
        {
            msg = "用户密码不能为空";
        }
        else if (username.length() < UserConstants.USERNAME_MIN_LENGTH
                || username.length() > UserConstants.USERNAME_MAX_LENGTH)
        {
            msg = "账户长度必须在2到20个字符之间";
        }
        else if (password.length() < UserConstants.PASSWORD_MIN_LENGTH
                || password.length() > UserConstants.PASSWORD_MAX_LENGTH)
        {
            msg = "密码长度必须在5到20个字符之间";
        }
        else if (!userService.checkUserNameUnique(sysUser))
        {
            msg = "保存用户'" + username + "'失败，注册账号已存在";
        }
        else
        {
            sysUser.setNickName(username);
            sysUser.setPwdUpdateDate(DateUtils.getNowDate());
            sysUser.setPassword(SecurityUtils.encryptPassword(password));
            // 注册即开通商户：先落一个"商户部门"，再把用户挂到该部门下（商户 id 就是这个部门 id）
            Long merchantDeptId = createMerchantDept(username);
            if (merchantDeptId != null)
            {
                sysUser.setDeptId(merchantDeptId);
            }
            boolean regFlag = userService.registerUser(sysUser);
            if (!regFlag)
            {
                msg = "注册失败,请联系系统管理人员";
            }
            else
            {
                // 分配默认角色（"商户"），这样新账号登录后只能看到该角色被勾选的菜单
                assignDefaultRole(sysUser.getUserId());
                AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.REGISTER, MessageUtils.message("user.register.success")));
            }
        }
        return msg;
    }

    /**
     * 注册即开通商户：为账号创建一个"商户"部门，返回部门 id（即商户 id）。
     *
     * <p>没开启 sys.account.merchantEnabled 时返回 null，注册流程与原生若依完全一致。</p>
     *
     * @param username 注册账号
     * @return 商户部门 id，创建失败返回 null
     */
    private Long createMerchantDept(String username)
    {
        if (!"true".equalsIgnoreCase(configService.selectConfigByKey(CONFIG_MERCHANT_ENABLED)))
        {
            return null;
        }

        Long parentId = DEFAULT_PARENT_DEPT_ID;
        String configuredParent = configService.selectConfigByKey(CONFIG_MERCHANT_PARENT);
        if (StringUtils.isNotEmpty(configuredParent))
        {
            try
            {
                parentId = Long.valueOf(configuredParent.trim());
            }
            catch (NumberFormatException e)
            {
                log.warn("sys.account.merchantParentDeptId 不是合法的部门 id：{}，回退到 {}", configuredParent, DEFAULT_PARENT_DEPT_ID);
            }
        }

        SysDept dept = new SysDept();
        dept.setParentId(parentId);
        dept.setDeptName(username + "的商户");
        dept.setOrderNum(0);
        dept.setLeader(username);
        dept.setStatus(UserConstants.DEPT_NORMAL);
        dept.setCreateBy("system");
        try
        {
            deptService.insertDept(dept);
        }
        catch (Exception e)
        {
            log.error("注册时创建商户部门失败：{}", username, e);
            return null;
        }

        // insertDept 的 mapper 没有回填自增主键，这里按「父级 + 商户名」回查一次拿到 id
        SysDept query = new SysDept();
        query.setParentId(parentId);
        query.setDeptName(dept.getDeptName());
        List<SysDept> depts = deptService.selectDeptList(query);
        if (depts == null || depts.isEmpty())
        {
            log.warn("注册时回查商户部门失败：{}", username);
            return null;
        }
        return depts.get(0).getDeptId();
    }

    /**
     * 给新注册账号分配默认角色（sys.account.defaultRoleId）。
     *
     * <p>不配置则保持原生行为：账号零角色，登录后侧边栏为空。</p>
     *
     * @param userId 用户 id
     */
    private void assignDefaultRole(Long userId)
    {
        String configuredRole = configService.selectConfigByKey(CONFIG_DEFAULT_ROLE);
        if (StringUtils.isEmpty(configuredRole))
        {
            return;
        }
        try
        {
            Long roleId = Long.valueOf(configuredRole.trim());
            if (roleId > 0)
            {
                userService.insertUserAuth(userId, new Long[] { roleId });
            }
        }
        catch (NumberFormatException e)
        {
            log.warn("sys.account.defaultRoleId 配置的不是角色 id：{}", configuredRole);
        }
    }

    /**
     * 校验验证码
     * 
     * @param username 用户名
     * @param code 验证码
     * @param uuid 唯一标识
     * @return 结果
     */
    public void validateCaptcha(String username, String code, String uuid)
    {
        String verifyKey = CacheConstants.CAPTCHA_CODE_KEY + StringUtils.nvl(uuid, "");
        String captcha = redisCache.getCacheObject(verifyKey);
        redisCache.deleteObject(verifyKey);
        if (captcha == null)
        {
            throw new CaptchaExpireException();
        }
        if (!code.equalsIgnoreCase(captcha))
        {
            throw new CaptchaException();
        }
    }
}
