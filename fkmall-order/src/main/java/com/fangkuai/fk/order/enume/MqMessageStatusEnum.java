package com.fangkuai.fk.order.enume;

/**
 * 可靠消息（mq_message 表）的状态机
 *
 * <p>整条链路：先落库（新建）→ 发送 → broker 确认（已发送）
 * → 投递失败退回（错误抵达）→ 定时任务重发 → 次数用尽（放弃）
 *
 * <pre>
 *   NEW(0) ──发送成功+ConfirmCallback ack──▶ SENT(1)
 *     │                                        （终态，不再重发）
 *     ├──没有 ack / 连接失败──────────────────▶ 保持 NEW(0)，等定时任务重发
 *     └──ReturnsCallback（到了交换机但没路由到队列）──▶ ERROR_ARRIVED(2)，等定时任务重发
 *                                                        │
 *                       重发次数 ≥ 3 ───────────────────┴──▶ DISCARDED(4)，需人工介入
 * </pre>
 *
 * @author fk
 */
public enum MqMessageStatusEnum {

    /** 刚落库，还没确认投递成功（可能正在发、也可能发失败了等重发） */
    NEW(0, "新建"),

    /** broker 已确认收到（ConfirmCallback ack=true），投递成功，不再重发 */
    SENT(1, "已发送"),

    /** 消息到了交换机但没路由到任何队列（ReturnsCallback） */
    ERROR_ARRIVED(2, "错误抵达"),

    /** 预留：消费端处理完成。本项目没有做消费端回执，暂不使用 */
    ARRIVED(3, "已抵达"),

    /** 重发次数用尽，放弃。需要人工看日志/补发 */
    DISCARDED(4, "已放弃");

    private final Integer code;
    private final String msg;

    MqMessageStatusEnum(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public Integer getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}
