package com.fangkuai.fk.product.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.fangkuai.common.valid.AddGroup;
import com.fangkuai.common.valid.ListValue;
import com.fangkuai.common.valid.UpdateGroup;
import com.fangkuai.common.valid.UpdateStatusGroup;
import lombok.Data;
import jakarta.validation.constraints.*;
// org.hibernate.validator.constraints.URL 是 Hibernate Validator 6/7 的坐标，
// Boot 3 带的是 8.x，类全名没变，所以这个 import 不用改（javax/jakarta 只影响约束注解本身）
import org.hibernate.validator.constraints.URL;

import java.io.Serializable;

/**
 * 品牌
 * 
 * @author 夏沫止水
 * @email HeJieLin@fkmall.work
 * @date 2020-05-22 19:00:18
 */
@Data
@TableName("pms_brand")
public class BrandEntity implements Serializable {
	private static final long serialVersionUID = 1L;

	/**
	 * 品牌id
	 *
	 * 【为什么这里也要带 UpdateStatusGroup】
	 * /product/brand/update/status 只改"显示状态"，它用的是 UpdateStatusGroup 分组；
	 * brandId 的 @NotNull 如果只挂在 UpdateGroup 上，那个接口就完全不校验 id，
	 * 传个 null 进来会变成 updateById(null) —— 要么啥也没改、要么直接抛异常。
	 */
	@NotNull(message = "修改必须指定品牌id",groups = {UpdateGroup.class, UpdateStatusGroup.class})
	@Null(message = "新增不能指定id",groups = {AddGroup.class})
	@TableId
	private Long brandId;
	/**
	 * 品牌名
	 */
	@NotBlank(message = "品牌名必须提交",groups = {AddGroup.class,UpdateGroup.class})
	private String name;
	/**
	 * 品牌logo地址
	 */
	@NotBlank(groups = {AddGroup.class})
	@URL(message = "logo必须是一个合法的url地址",groups={AddGroup.class,UpdateGroup.class})
	private String logo;
	/**
	 * 介绍
	 */
	private String descript;
	/**
	 * 显示状态[0-不显示；1-显示]
	 */
//	@Pattern()
	@NotNull(groups = {AddGroup.class, UpdateStatusGroup.class})
	@ListValue(vals={0,1},groups = {AddGroup.class, UpdateStatusGroup.class})
	private Integer showStatus;
	/**
	 * 检索首字母
	 */
	@NotEmpty(groups={AddGroup.class})
	@Pattern(regexp="^[a-zA-Z]$",message = "检索首字母必须是一个字母",groups={AddGroup.class,UpdateGroup.class})
	private String firstLetter;
	/**
	 * 排序
	 */
	@NotNull(groups={AddGroup.class})
	@Min(value = 0,message = "排序必须大于等于0",groups={AddGroup.class,UpdateGroup.class})
	private Integer sort;

}
