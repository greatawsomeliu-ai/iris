package com.iris.document.constants;

public interface RoutingKey {
    String DOCUMENT_REVIEW_ROUTING_KEY = "document.review";
    /** 已归档通过文档 → 案例向量索引 */
    String DOCUMENT_CASE_INDEX_ROUTING_KEY = "document.case.index";
}
