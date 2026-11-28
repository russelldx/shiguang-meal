package com.shiguang.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 联网搜索：用于“附近有什么好吃的”“新店”这类库外问题。
 */
public interface SearchService {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class Hit {

        private String title;
        private String description;
        private String url;
    }

    List<Hit> search(String query);
}
