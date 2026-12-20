package com.fangkuai.fk.aigc.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AIGC - C 端流式对话 SSE 事件
 *
 * <p>每个事件序列化成一行 JSON 放到 SSE 的 data 里：
 * <pre>
 * {"type":"delta","content":"推荐你..."}        增量文本
 * {"type":"cards","conversationId":"...","products":[...]}  商品卡片（工具调用结果）
 * {"type":"done","conversationId":"..."}        生成结束
 * {"type":"error","conversationId":"...","content":"..."}  失败
 * </pre>
 *
 * @author fk
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AigcStreamEvent {

    public static final String TYPE_DELTA = "delta";

    public static final String TYPE_CARDS = "cards";

    public static final String TYPE_DONE = "done";

    public static final String TYPE_ERROR = "error";

    private String type;

    private String content;

    private String conversationId;

    private List<ProductCard> products;

    public static AigcStreamEvent delta(String content) {
        return AigcStreamEvent.builder().type(TYPE_DELTA).content(content).build();
    }

    public static AigcStreamEvent cards(String conversationId, List<ProductCard> products) {
        return AigcStreamEvent.builder()
                .type(TYPE_CARDS)
                .conversationId(conversationId)
                .products(products)
                .build();
    }

    public static AigcStreamEvent done(String conversationId) {
        return AigcStreamEvent.builder().type(TYPE_DONE).conversationId(conversationId).build();
    }

    public static AigcStreamEvent error(String conversationId, String content) {
        return AigcStreamEvent.builder()
                .type(TYPE_ERROR)
                .conversationId(conversationId)
                .content(content)
                .build();
    }

}
