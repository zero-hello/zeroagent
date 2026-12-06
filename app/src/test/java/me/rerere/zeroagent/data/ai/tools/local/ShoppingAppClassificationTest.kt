package me.rerere.zeroagent.data.ai.tools.local

import org.junit.Assert.*
import org.junit.Test

class ShoppingAppClassificationTest {
    @Test fun `a brand in an unrelated package label stays unconfirmed`() {
        assertEquals(ShoppingRelevance.POSSIBLE, classifyShoppingApp("invalid.example", "蝦皮網路購物"))
        assertEquals(ShoppingRelevance.POSSIBLE, classifyShoppingApp("invalid.example", "Samsung Shop"))
    }

    @Test
    fun `recognizes launchable retailers without an exact package catalog`() {
        assertEquals(ShoppingRelevance.RELEVANT, classifyShoppingApp("com.new.retailer.app", "新品牌網路購物"))
        assertEquals(ShoppingRelevance.RELEVANT, classifyShoppingApp("com.example.samsung.global", "Samsung Shop"))
        assertEquals(ShoppingRelevance.RELEVANT, classifyShoppingApp("com.pchome.androidonlineshopping", "PChome24h"))
    }

    @Test
    fun `distinct confidence levels exclude delivery and loyalty cards from phone shopping`() {
        assertEquals(ShoppingRelevance.UNRELATED, classifyShoppingApp("com.global.foodpanda.android", "foodpanda"))
        assertEquals(ShoppingRelevance.UNRELATED, classifyShoppingApp("com.vendor.store", "三商i美食卡"))
        assertEquals(ShoppingRelevance.POSSIBLE, classifyShoppingApp("com.example.store", "Example Store"))
    }

    @Test
    fun `public catalog classification relies on a category field`() {
        assertEquals(ShoppingRelevance.RELEVANT, catalogShoppingRelevance("<meta itemprop='genre' content='Shopping'>"))
        assertEquals(ShoppingRelevance.UNRELATED, catalogShoppingRelevance("<meta itemprop='genre' content='Food &amp; Drink'>"))
        assertNull(catalogShoppingRelevance("<p>Our Shopping app</p>"))
    }
}
