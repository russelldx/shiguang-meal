package com.shiguang.service.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentMerchantTypeTest {

    @Test
    void unspecifiedTypeFallsBackToShop() {
        assertEquals("SHOP", AgentToolServiceImpl.normalizeMerchantType(null));
        assertEquals("SHOP", AgentToolServiceImpl.normalizeMerchantType("  "));
    }

    @Test
    void acceptsEnglishValues() {
        assertEquals("CANTEEN", AgentToolServiceImpl.normalizeMerchantType("CANTEEN"));
        assertEquals("DINE_IN", AgentToolServiceImpl.normalizeMerchantType("dine_in"));
        assertEquals("TAKEOUT", AgentToolServiceImpl.normalizeMerchantType("Takeout"));
        assertEquals("SHOP", AgentToolServiceImpl.normalizeMerchantType("shop"));
    }

    @Test
    void acceptsChineseLabels() {
        assertEquals("CANTEEN", AgentToolServiceImpl.normalizeMerchantType("食堂"));
        assertEquals("DINE_IN", AgentToolServiceImpl.normalizeMerchantType("堂食"));
        assertEquals("TAKEOUT", AgentToolServiceImpl.normalizeMerchantType("外卖"));
        assertEquals("SHOP", AgentToolServiceImpl.normalizeMerchantType("小店"));
    }

    @Test
    void unknownValueDoesNotBecomeTakeout() {
        assertEquals("SHOP", AgentToolServiceImpl.normalizeMerchantType("北门"));
        assertEquals("SHOP", AgentToolServiceImpl.normalizeMerchantType("UNKNOWN"));
    }
}
