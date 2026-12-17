package com.fangkuai.fk.order.enume;

/**
 * 退货申请状态
 *
 * <p>和 oms_order_return_apply.status 的取值一一对应，
 * 前端展示、日报统计都用这套数字，别再各写各的。
 *
 * @author fk
 */
public enum OrderReturnStatusEnum {

    /** 用户刚提交，等运营审核 */
    WAIT_HANDLE(0, "待处理"),
    /** 审核通过，等用户把货寄回来 */
    RETURNING(1, "退货中"),
    /** 已收到退货，退款流水已生成 */
    FINISHED(2, "已完成"),
    /** 审核拒绝 */
    REJECTED(3, "已拒绝");

    private final Integer code;
    private final String msg;

    OrderReturnStatusEnum(Integer code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public Integer getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }

    /** 状态码转中文，报错信息里给运营看 */
    public static String text(Integer code) {
        if (code == null) {
            return "未知";
        }
        for (OrderReturnStatusEnum item : values()) {
            if (item.getCode().equals(code)) {
                return item.getMsg();
            }
        }

        return String.valueOf(code);
    }
}
