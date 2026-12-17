package com.fangkuai.fk.order.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.util.Date;
import lombok.Data;

/**
 * 
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
@Data
@TableName("mq_message")
public class MqMessageEntity implements Serializable {
	private static final long serialVersionUID = 1L;

	/**
	 * 
	 */
	@TableId
	private String messageId;
	/**
	 * 
	 */
	private String content;
	/**
	 * 
	 */
	private String toExchane;
	/**
	 * 
	 */
	private String routingKey;
	/**
	 * 
	 */
	private String classType;
	/**
	 * 0-新建 1-已发送 2-错误抵达 3-已抵达 4-已放弃
	 * 见 enume/MqMessageStatusEnum
	 */
	private Integer messageStatus;
	/**
	 * 重发次数：定时任务每重发一次 +1，达到上限后整条置为"已放弃"
	 *
	 * 【这一列要手工加，DDL 见 docker/mysql/mq_message.sql】
	 *   ALTER TABLE mq_message ADD COLUMN try_count INT NOT NULL DEFAULT 0 COMMENT '重发次数';
	 * 忘了加的话，MyBatis-Plus 拼出来的 SELECT 会带上 try_count，
	 * 启动不报错、一查消息就 Unknown column 'try_count' in 'field list'。
	 */
	private Integer tryCount;
	/**
	 * 
	 */
	private Date createTime;
	/**
	 * 
	 */
	private Date updateTime;

}
