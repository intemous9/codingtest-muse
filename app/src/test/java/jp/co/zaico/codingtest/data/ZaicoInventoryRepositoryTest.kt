package jp.co.zaico.codingtest.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ZaicoInventoryRepositoryTest {

    private val requests = mutableListOf<HttpRequestData>()

    @OptIn(ExperimentalSerializationApi::class)
    private fun createRepository(
        apiToken: String = "test-token",
        configuredCompanyId: Int = 0,
        handler: (HttpRequestData) -> Pair<HttpStatusCode, String>,
    ): ZaicoInventoryRepository {
        val engine = MockEngine { request ->
            requests += request
            val (status, body) = handler(request)
            respond(
                content = body,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        explicitNulls = false
                    },
                )
            }
        }
        return ZaicoInventoryRepository(
            httpClient = client,
            baseUrl = "https://example.com/",
            apiToken = apiToken,
            configuredCompanyId = configuredCompanyId,
        )
    }

    @Test
    // 一覧取得は拠点を解決し、null項目を含めてマッピングできる
    fun getInventories_resolvesCompanyAndMapsNullFields() = runTest {
        val repository = createRepository { request ->
            when (request.url.encodedPath) {
                "/api/v2/orgs/companies.json" ->
                    HttpStatusCode.OK to """{"data":[{"id":10,"name":"本社"}]}"""
                "/api/v2/orgs/companies/10/inventories.json" ->
                    HttpStatusCode.OK to """
                        {"data":[
                          {"id":1,"title":"テスト物品","quantity":"3","unit":"個","place":null,"category":""},
                          {"id":2,"title":"別の物品","quantity":null}
                        ],"pagination":{"current_page":1,"per_page":100,"total_count":2,"total_pages":1}}
                    """.trimIndent()
                else -> HttpStatusCode.NotFound to """{"detail":"not found"}"""
            }
        }

        val inventories = repository.getInventories(titleQuery = "テスト")

        assertEquals(2, inventories.size)
        assertEquals("テスト物品", inventories[0].title)
        assertEquals("3 個", inventories[0].quantityLabel)
        assertNull(inventories[0].place)
        assertNull(inventories[0].category)
        assertEquals("", inventories[1].quantity)

        val listRequest = requests.last()
        assertEquals("Bearer test-token", listRequest.headers[HttpHeaders.Authorization])
        assertEquals("テスト", listRequest.url.parameters["title"])
        assertEquals("100", listRequest.url.parameters["per_page"])
    }

    @Test
    // 拠点IDはキャッシュされ、拠点一覧APIは一度だけ呼ばれる
    fun getInventories_cachesCompanyId() = runTest {
        val repository = createRepository { request ->
            when (request.url.encodedPath) {
                "/api/v2/orgs/companies.json" ->
                    HttpStatusCode.OK to """{"data":[{"id":10}]}"""
                else ->
                    HttpStatusCode.OK to """{"data":[]}"""
            }
        }

        repository.getInventories()
        repository.getInventories()

        val companyRequests = requests.count {
            it.url.encodedPath == "/api/v2/orgs/companies.json"
        }
        assertEquals(1, companyRequests)
    }

    @Test
    // 拠点IDが設定済みの場合は拠点一覧APIを呼ばない
    fun getInventories_withConfiguredCompanyId_skipsCompaniesApi() = runTest {
        val repository = createRepository(configuredCompanyId = 99) { request ->
            assertEquals("/api/v2/orgs/companies/99/inventories/5.json", request.url.encodedPath)
            HttpStatusCode.OK to """{"data":{"id":5,"title":"詳細物品","quantity":"1"}}"""
        }

        val inventory = repository.getInventory(5)

        assertEquals(5, inventory.id)
        assertEquals("詳細物品", inventory.title)
        assertEquals(1, requests.size)
    }

    @Test
    // 作成はタイトル等をPOSTし、未入力の任意項目を送らない
    fun createInventory_postsFieldsAndOmitsBlankOptionalFields() = runTest {
        val repository = createRepository(configuredCompanyId = 10) { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/v2/orgs/companies/10/inventories.json", request.url.encodedPath)
            HttpStatusCode.Created to
                """{"data":{"id":123,"title":"新規物品","quantity":"2","unit":"箱"}}"""
        }

        val created = repository.createInventory(
            CreateInventoryParams(
                title = "  新規物品  ",
                quantity = "2",
                unit = "箱",
                place = "",
                category = null,
            ),
        )

        assertEquals(123, created.id)
        assertEquals("新規物品", created.title)

        val requestBody = requests.single().body.toString()
        // TextContent の文字列表現ではなく、送信された JSON を検証する
        val bodyText = (requests.single().body as io.ktor.http.content.TextContent).text
        val json = Json.parseToJsonElement(bodyText).jsonObject
        assertEquals("新規物品", json["title"]?.jsonPrimitive?.content)
        assertEquals("2", json["quantity"]?.jsonPrimitive?.content)
        assertEquals("箱", json["unit"]?.jsonPrimitive?.content)
        assertFalse(json.containsKey("place"))
        assertFalse(json.containsKey("category"))
        assertTrue(requestBody.isNotEmpty())
    }

    @Test
    // APIエラーはステータスとメッセージを持つ例外になる
    fun apiError_becomesExceptionWithStatusAndMessage() = runTest {
        val repository = createRepository(configuredCompanyId = 10) {
            HttpStatusCode.Forbidden to """{"detail":"権限がありません","status":403}"""
        }

        try {
            repository.getInventories()
            fail("InventoryApiException が投げられるはず")
        } catch (e: InventoryApiException) {
            assertEquals(403, e.statusCode)
            assertEquals("権限がありません", e.message)
        }
    }

    @Test
    // トークン未設定の場合はリクエストを送らずに例外になる
    fun missingToken_throwsWithoutRequest() = runTest {
        val repository = createRepository(apiToken = "") {
            HttpStatusCode.OK to """{"data":[]}"""
        }

        try {
            repository.getInventories()
            fail("InventoryApiException が投げられるはず")
        } catch (e: InventoryApiException) {
            assertTrue(e.message.orEmpty().contains("API トークン"))
        }
        assertTrue(requests.isEmpty())
    }
}
