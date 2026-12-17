package com.fangkuai.fk.search.service;

import com.fangkuai.fk.search.vo.SearchParam;
import com.fangkuai.fk.search.vo.SearchResult;

public interface MallSearchService {
    SearchResult search(SearchParam param);
}
