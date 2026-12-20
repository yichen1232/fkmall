package com.fangkuai.fk.aigc.service;

import com.fangkuai.fk.aigc.vo.AigcHistoryMessageVo;
import com.fangkuai.fk.aigc.vo.AigcSessionVo;
import com.fangkuai.fk.aigc.vo.ProductCard;

import java.util.List;

/**
 * AIGC - 登录用户会话记录服务接口（Redis 存储）
 *
 * <p>只有登录用户（memberId != null）才会保存会话记录；游客聊天不落任何历史记录。
 *
 * @author fk
 */
public interface AigcHistoryService {

    /**
     * 保存一轮问答（用户问题 + 助手回答 + 商品卡片）
     */
    void saveTurn(Long memberId, String conversationId, String question, String answer, List<ProductCard> products);

    /**
     * 当前登录用户的历史会话列表（按最后更新时间倒序）
     */
    List<AigcSessionVo> listSessions(Long memberId);

    /**
     * 当前登录用户某个会话的历史消息
     */
    List<AigcHistoryMessageVo> listMessages(Long memberId, String conversationId);

    /**
     * 删除当前登录用户的某个会话记录，并清理对应的会话记忆
     */
    void deleteSession(Long memberId, String conversationId);

}
