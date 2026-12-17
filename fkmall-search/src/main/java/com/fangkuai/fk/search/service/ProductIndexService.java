package com.fangkuai.fk.search.service;


import com.fangkuai.common.es.SkuEsModel;

import java.io.IOException;
import java.util.List;

public interface ProductIndexService {

    /**
     * 商品上架：批量写入 / 覆盖 product 索引文档
     *
     * <p>声明 throws IOException 是必要的：接口方法如果要让实现类抛受检异常，
     * 必须在接口上声明，否则实现类编译报「未报告的异常」。
     *
     * @return true 全部写入成功
     */
    Boolean productStatusUp(List<SkuEsModel> skuEsModels) throws IOException;
}
