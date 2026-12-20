package com.fangkuai.fk.aigc.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AIGC - 登录用户的历史会话消息
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AigcHistoryMessageVo {

    /** user / assistant */
    private String role;

    private String content;

    /** 助手回复附带的商品卡片（历史回显用） */
    private List<ProductCard> products;

    private Long createTime;

}
