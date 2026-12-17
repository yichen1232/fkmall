package com.fangkuai.fk.search.service;

import java.util.List;

/**
 * 搜索联想 / 热词
 *
 * <p>前端有两条链路会用到它：
 * <ol>
 *   <li>搜索框输入时弹下拉联想 -> {@link #suggest(String, Integer)}</li>
 *   <li>搜索框下面那一排词（没历史时显示热词）-> {@link #hotWords(Integer)}</li>
 * </ol>
 *
 * @author fk
 */
public interface SearchSuggestService {

    /**
     * 搜索联想
     *
     * @param keyword 用户已经输入的内容，允许 null / 空（直接返回空列表）
     * @param limit   最多返回多少条，null 用默认值 10
     * @return 命中的词，已按权重倒序，可能为空列表（不返回 null）
     */
    List<String> suggest(String keyword, Integer limit);

    /**
     * 热词（真实被搜索次数最多的词）
     *
     * @param limit 最多返回多少条，null 用默认值 6
     * @return 词列表，词库为空时返回内置兜底词，不会返回 null
     */
    List<String> hotWords(Integer limit);

    /**
     * 记录一次真实搜索（由 /search/web/list 调用）
     *
     * <p>做了两件事：热榜 ZINCRBY、以及把该词补进各层前缀桶（用户搜过的词下次也能被联想到）。
     * 内部吞掉所有异常 —— 记录失败绝不能影响检索本身。
     *
     * @param keyword 用户搜索的词，允许 null / 空
     */
    void recordKeyword(String keyword);

    /**
     * 重建词库：内置词表 + ES 里的品牌名/分类名 + 历史真实搜索词 -> 写进各层前缀桶
     *
     * <p>幂等，可以随时手动触发（{@code POST /search/web/suggest/rebuild}）。
     *
     * @return 写入的词条数
     */
    int rebuild();
}
