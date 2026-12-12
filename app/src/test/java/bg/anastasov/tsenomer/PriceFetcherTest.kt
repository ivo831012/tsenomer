package bg.anastasov.tsenomer

import bg.anastasov.tsenomer.data.PriceFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceFetcherTest {

    @Test fun numbers() {
        assertEquals(279.0, PriceFetcher.number("279.00")!!, 0.001)
        assertEquals(279.0, PriceFetcher.number("279,00 €")!!, 0.001)
        assertEquals(1299.9, PriceFetcher.number("1 299,90 лв.")!!, 0.001)
        assertEquals(1299.9, PriceFetcher.number("1.299,90")!!, 0.001)
        assertEquals(1299.9, PriceFetcher.number("1,299.90")!!, 0.001)
        assertEquals(1299.0, PriceFetcher.number("1.299")!!, 0.001)
        assertEquals(1299.0, PriceFetcher.number("1 299")!!, 0.001)
        assertEquals(89.9, PriceFetcher.number("89.9")!!, 0.001)
        assertNull(PriceFetcher.number("—"))
    }

    @Test fun jsonLdProduct() {
        val html = """
            <html><head><title>Ignored | Shop</title>
            <script type="application/ld+json">{"@context":"https://schema.org","@type":"BreadcrumbList","itemListElement":[]}</script>
            <script type="application/ld+json">
            {"@context":"https://schema.org","@type":"Product","name":"Слушалки Sony WH-1000XM5 &amp; калъф",
             "offers":{"@type":"Offer","price":"279.00","priceCurrency":"EUR"}}
            </script></head><body></body></html>
        """.trimIndent()
        val r = PriceFetcher.parse(html)!!
        assertEquals("Слушалки Sony WH-1000XM5 & калъф", r.name)
        assertEquals(279.0, r.price, 0.001)
        assertEquals("EUR", r.currency)
    }

    @Test fun jsonLdGraphAndOfferList() {
        val html = """
            <script type='application/ld+json'>{"@graph":[{"@type":"WebPage"},
            {"@type":["Product"],"name":"LEGO Technic","offers":[{"price":99.9,"priceCurrency":"BGN"},{"price":"89,90","priceCurrency":"BGN"}]}]}</script>
        """.trimIndent()
        val r = PriceFetcher.parse(html)!!
        assertEquals("LEGO Technic", r.name)
        assertEquals(89.9, r.price, 0.001)
        assertEquals("BGN", r.currency)
    }

    @Test fun aggregateOffer() {
        val html = """<script type="application/ld+json">{"@type":"Product","name":"Кафемашина",
            "offers":{"@type":"AggregateOffer","lowPrice":"349.99","highPrice":"399","priceCurrency":"EUR"}}</script>"""
        assertEquals(349.99, PriceFetcher.parse(html)!!.price, 0.001)
    }

    @Test fun openGraphMeta() {
        val html = """
            <meta property="og:title" content="Прахосмукачка Dyson V12" />
            <meta content="549.00" property="product:price:amount">
            <meta property="product:price:currency" content="EUR">
        """.trimIndent()
        val r = PriceFetcher.parse(html)!!
        assertEquals("Прахосмукачка Dyson V12", r.name)
        assertEquals(549.0, r.price, 0.001)
    }

    @Test fun microdata() {
        val html = """
            <title>Маратонки Nike Pegasus 41 - Sport</title>
            <div itemscope itemtype="https://schema.org/Product">
              <span itemprop="price" content="129.99">129,99 €</span>
              <meta itemprop="priceCurrency" content="EUR">
            </div>
        """.trimIndent()
        val r = PriceFetcher.parse(html)!!
        assertEquals("Маратонки Nike Pegasus 41 - Sport", r.name)
        assertEquals(129.99, r.price, 0.001)
        assertEquals("EUR", r.currency)
    }

    @Test fun microdataTextOnly() {
        val html = """<h1>Книга</h1><meta property="og:title" content="Книга"><span class="x" itemprop="price">24,90 лв.</span>"""
        assertEquals(24.9, PriceFetcher.parse(html)!!.price, 0.001)
    }

    @Test fun noPrice() {
        assertNull(PriceFetcher.parse("<html><title>Начало</title><body>Здравей</body></html>"))
    }

    @Test fun extractUrlAndStore() {
        val u = PriceFetcher.extractUrl("Виж това: https://www.emag.bg/slushalki-sony/pd/D1/?ref=share !")
        assertNotNull(u)
        assertEquals("https://www.emag.bg/slushalki-sony/pd/D1/?ref=share", u)
        assertEquals("emag.bg", PriceFetcher.storeOf(u!!))
    }

    @Test fun images() {
        val ld = """<script type="application/ld+json">{"@type":"Product","name":"A","image":["https://x.bg/a.jpg"],"offers":{"price":"1.00"}}</script>"""
        assertEquals("https://x.bg/a.jpg", PriceFetcher.parse(ld)!!.image)
        val ldObj = """<script type="application/ld+json">{"@type":"Product","name":"A","image":{"@type":"ImageObject","url":"/img/b.png"},"offers":{"price":2}}</script>"""
        assertEquals("/img/b.png", PriceFetcher.parse(ldObj)!!.image)
        assertEquals("https://shop.bg/img/b.png", PriceFetcher.absolute("https://shop.bg/p/1", "/img/b.png"))
        assertEquals("https://cdn.shop.bg/c.jpg", PriceFetcher.absolute("https://shop.bg/p/1", "//cdn.shop.bg/c.jpg"))
        val og = """<meta property="og:title" content="B"><meta property="og:image" content="https://x.bg/og.jpg?v=1&amp;w=600"><meta property="product:price:amount" content="5">"""
        assertEquals("https://x.bg/og.jpg?v=1&w=600", PriceFetcher.parse(og)!!.image)
    }

    @Test fun shopify() {
        val json = """{"id":1,"title":"Храна за риби","handle":"fish-400gr","price":1299,
            "featured_image":"//cdn.shopify.com/s/files/fish.jpg",
            "variants":[{"id":111,"title":"200 гр","price":799,"available":true},
                        {"id":63896024383837,"title":"400 гр","price":1299,"available":true,"featured_image":{"src":"https://cdn.shopify.com/s/files/fish400.jpg"}}]}"""
        val r = PriceFetcher.parseShopify(json, "63896024383837", "eur")!!
        assertEquals("Храна за риби – 400 гр", r.name)
        assertEquals(12.99, r.price, 0.001)
        assertEquals("EUR", r.currency)
        assertEquals("https://cdn.shopify.com/s/files/fish400.jpg", r.image)
        val def = PriceFetcher.parseShopify(json, null, "BGN")!!
        assertEquals(7.99, def.price, 0.001)
        assertEquals("//cdn.shopify.com/s/files/fish.jpg", def.image)
        val single = """{"title":"Книга","price":2490,"variants":[{"id":5,"title":"Default Title","price":2490}]}"""
        assertEquals("Книга", PriceFetcher.parseShopify(single, "5", "EUR")!!.name)
        assertTrue(PriceFetcher.isShopify("https://pet.bg/products/fish-400gr?variant=1"))
    }
}
