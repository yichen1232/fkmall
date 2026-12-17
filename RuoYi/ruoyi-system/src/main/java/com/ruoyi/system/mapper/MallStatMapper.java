package com.ruoyi.system.mapper;

import java.util.Date;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

/**
 * 平台统计（首页看板用）
 *
 * <p>两个口径的数据源不在同一个库：
 * <ul>
 *   <li>商城会员在 {@code fk_ums.ums_member}（C 端会员库）；</li>
 *   <li>商家 = 若依部门（{@code sys_dept}），判定方式是「该部门下有 {@code merchant} 角色的账号」。</li>
 * </ul>
 * 两库在同一个 MySQL 实例上，所以这里用 {@code 库名.表名} 直连查询，不走 Feign（首页统计没必要为一个 count 起远程调用）。
 *
 * <p>时间区间统一用 {@code [start, end)}，避免 23:59:59 的边界丢数据。
 */
public interface MallStatMapper {

    /** 会员总数 */
    long countMembers();

    /** 区间内新增会员数 */
    long countMembersBetween(@Param("start") Date start, @Param("end") Date end);

    /** 区间内新增会员，按 {@code pattern} 分桶（{@code %m-%d} 按天 / {@code %Y-%m} 按月） */
    List<Map<String, Object>> countMembersByLabel(@Param("start") Date start,
                                                  @Param("end") Date end,
                                                  @Param("pattern") String pattern);

    /** 商家总数（有 merchant 角色账号的部门数） */
    long countMerchants();

    /** 区间内新增商家数 */
    long countMerchantsBetween(@Param("start") Date start, @Param("end") Date end);

    /** 区间内新增商家，按 {@code pattern} 分桶 */
    List<Map<String, Object>> countMerchantsByLabel(@Param("start") Date start,
                                                    @Param("end") Date end,
                                                    @Param("pattern") String pattern);
}
