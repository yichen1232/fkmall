package com.fangkuai.fk.aigc.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AIGC - 登录用户的历史会话列表项
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AigcSessionVo {

    private String conversationId;

    private String title;

    /** 最后更新时间（毫秒时间戳） */
    private Long updatedAt;

}
