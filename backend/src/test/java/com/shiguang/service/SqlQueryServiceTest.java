package com.shiguang.service;

import com.shiguang.agent.prompt.PromptCatalog;
import com.shiguang.service.impl.SqlQueryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 只读 SQL 的改写与拦截：用户隔离靠服务端改写，不能依赖模型自觉。
 */
class SqlQueryServiceTest {

    private JdbcTemplate jdbc;
    private SqlQueryService service;

    @BeforeEach
    void setUp() {
        jdbc = mock(JdbcTemplate.class);
        service = new SqlQueryServiceImpl(jdbc, new PromptCatalog());
    }

    private String captured(String sql) {
        when(jdbc.query(anyString(), any(PreparedStatementSetter.class),
                any(ResultSetExtractor.class))).thenReturn("ok");
        String result = service.query(7L, sql);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(jdbc).query(captor.capture(), any(PreparedStatementSetter.class),
                any(ResultSetExtractor.class));
        assertTrue("ok".equals(result), "应该执行到数据库层");
        return captor.getValue();
    }

    @Test
    void mealRecordIsRewrittenWithUserFilter() {
        String sql = captured("SELECT COUNT(*) FROM sg_meal_record WHERE deleted = 0");
        assertTrue(sql.contains("(SELECT * FROM sg_meal_record WHERE user_id = 7 AND deleted = 0)"));
        assertTrue(sql.endsWith("LIMIT 120"));
    }

    @Test
    void aliasIsKeptAndLibraryTablesGetOwnerFilter() {
        String sql = captured("SELECT r.amount, f.name FROM sg_meal_record r"
                + " JOIN sg_food f ON f.id = r.food_id");
        assertTrue(sql.contains(") r"));
        assertTrue(sql.contains(") f"));
        assertTrue(sql.contains("owner_id = 0 OR owner_id = 7"));
    }

    @Test
    void optionTableIsFilteredThroughVisibleFood() {
        String sql = captured("SELECT name FROM sg_food_option");
        assertTrue(sql.contains("JOIN sg_food f ON f.id = o.food_id"));
        assertTrue(sql.contains("f.owner_id = 0 OR f.owner_id = 7"));
    }

    @Test
    void updateAndMultiStatementAreRejected() {
        assertTrue(service.query(7L, "UPDATE sg_meal_record SET amount = 0").contains("只支持单条 SELECT"));
        assertTrue(service.query(7L, "SELECT 1 FROM sg_meal_record; DROP TABLE sg_meal_record")
                .contains("一条 SQL"));
        assertTrue(service.query(7L, "SELECT 1 FROM sg_meal_record -- 注释")
                .contains("注释"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void accountAndSystemTablesAreRejected() {
        assertTrue(service.query(7L, "SELECT username FROM sg_user").contains("账号"));
        assertTrue(service.query(7L, "SELECT * FROM sg_agent_run").contains("可查"));
        assertTrue(service.query(7L, "SELECT * FROM sg_chat_message").contains("可查"));
        assertTrue(service.query(7L, "SELECT * FROM information_schema.tables").contains("可查"));
        verifyNoInteractions(jdbc);
    }

    @Test
    void commaJoinIsRejectedButSelectListIsNot() {
        assertTrue(service.query(7L, "SELECT * FROM sg_meal_record r, sg_food f")
                .contains("JOIN"));
        String sql = captured("SELECT f.name, m.name FROM sg_food f JOIN sg_merchant m ON m.id = f.merchant_id");
        assertTrue(sql.contains("JOIN (SELECT * FROM sg_merchant"));
    }

    @Test
    void columnNamesContainingWriteWordsAreAllowed() {
        String sql = captured("SELECT created_at, updated_at FROM sg_meal_record");
        assertTrue(sql.contains("user_id = 7"));
    }
}
