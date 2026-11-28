package com.shiguang.service;

/**
 * 自然语言转 SQL 的只读执行器：服务端负责改写与兜底，模型只负责写 SELECT。
 */
public interface SqlQueryService {

    /** 写进系统提示词的表结构说明。 */
    String schema();

    /** 执行一段模型给出的只读查询；校验或执行问题都以文本返回。 */
    String query(long userId, String rawSql);
}
