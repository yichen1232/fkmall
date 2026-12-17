/** Copyright 2020 bejson.com */
package com.fangkuai.fk.product.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * Auto-generated: 2020-05-31 11:3:26
 *
 * @author bejson.com (i@bejson.com)
 * @website http://www.bejson.com/java2pojo/
 */

@Data
public class SpuSaveVo {

  private String spuName;
  private String spuDescription;
  private Long catalogId;
  private Long brandId;
  private BigDecimal weight;
  private int publishStatus;
  /** 是否包邮[0-不包邮；1-包邮]，字段名必须和 SpuInfoEntity 一致（saveSpuInfo 里用 BeanUtils.copyProperties 直接拷） */
  private Integer freeShipping;
  private List<String> decript;
  private List<String> images;
  private Bounds bounds;
  private List<BaseAttrs> baseAttrs;
  private List<Skus> skus;


}
