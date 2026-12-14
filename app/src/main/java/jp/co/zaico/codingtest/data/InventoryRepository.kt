package jp.co.zaico.codingtest.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import jp.co.zaico.codingtest.Inventory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 在庫データの作成に必要な入力値。タイトル以外は任意項目。 */
data class CreateInventoryParams(
    val title: String,
    val quantity: String? = null,
    val unit: String? = null,
    val place: String? = null,
    val category: String? = null,
)

/** API 通信・設定まわりのエラーを、画面に表示できるメッセージ付きで表す例外。 */
class InventoryApiException(
    message: String,
    val statusCode: Int? = null,
) : Exception(message)

/**
 * 在庫データの取得・作成を行うリポジトリ。
 *
 * ViewModel はこのインターフェースにのみ依存するため、テストでは
 * フェイク実装に差し替えて検証できる（SOLID の依存性逆転）。
 */
interface InventoryRepository {
    /** 在庫一覧を取得する。[titleQuery] を指定するとタイトルの部分一致で絞り込む。 */
    suspend fun getInventories(titleQuery: String? = null): List<Inventory>

    /** 指定 ID の在庫詳細を取得する。 */
    suspend fun getInventory(inventoryId: Int): Inventory

    /** 在庫データを新規作成し、作成されたデータを返す。 */
    suspend fun createInventory(params: CreateInventoryParams): Inventory
}

/**
 * zaico 公開 API v2 を使う [InventoryRepository] の実装。
 *
 * 旧 API v1 は組織向け API トークンに対応しておらず、ドキュメントでも
 * v2 の利用が推奨されているため、v2 のエンドポイントを使用する。
 * v2 では拠点（company）単位で URL が分かれるため、拠点 ID が
 * 未設定の場合は拠点一覧 API から先頭の拠点を解決してキャッシュする。
 */
class ZaicoInventoryRepository(
    private val httpClient: HttpClient,
    baseUrl: String,
    private val apiToken: String,
    private val configuredCompanyId: Int = 0,
) : InventoryRepository {

    private val baseUrl: String = baseUrl.trimEnd('/')

    private val companyIdMutex = Mutex()
    private var cachedCompanyId: Int? = null

    override suspend fun getInventories(titleQuery: String?): List<Inventory> {
        val companyId = resolveCompanyId()
        val response = execute {
            httpClient.get("$baseUrl/api/v2/orgs/companies/$companyId/inventories.json") {
                authorize()
                parameter("per_page", PAGE_SIZE)
                titleQuery?.trim()?.takeIf { it.isNotEmpty() }?.let { query ->
                    parameter("title", query)
                }
            }
        }
        return response.body<Envelope<List<InventoryDto>>>().data.map { it.toInventory() }
    }

    override suspend fun getInventory(inventoryId: Int): Inventory {
        val companyId = resolveCompanyId()
        val response = execute {
            httpClient.get("$baseUrl/api/v2/orgs/companies/$companyId/inventories/$inventoryId.json") {
                authorize()
            }
        }
        return response.body<Envelope<InventoryDto>>().data.toInventory()
    }

    override suspend fun createInventory(params: CreateInventoryParams): Inventory {
        val title = params.title.trim()
        require(title.isNotEmpty()) { "タイトルは必須です" }

        val companyId = resolveCompanyId()
        val response = execute {
            httpClient.post("$baseUrl/api/v2/orgs/companies/$companyId/inventories.json") {
                authorize()
                contentType(ContentType.Application.Json)
                setBody(
                    CreateInventoryRequestDto(
                        title = title,
                        quantity = params.quantity?.trim()?.takeIf { it.isNotEmpty() },
                        unit = params.unit?.trim()?.takeIf { it.isNotEmpty() },
                        place = params.place?.trim()?.takeIf { it.isNotEmpty() },
                        category = params.category?.trim()?.takeIf { it.isNotEmpty() },
                    ),
                )
            }
        }
        return response.body<Envelope<InventoryDto>>().data.toInventory()
    }

    /**
     * 使用する拠点 ID を返す。
     * 設定値があればそれを使い、なければ拠点一覧の先頭を使う。
     */
    private suspend fun resolveCompanyId(): Int {
        if (configuredCompanyId > 0) return configuredCompanyId

        cachedCompanyId?.let { return it }
        return companyIdMutex.withLock {
            cachedCompanyId?.let { return@withLock it }

            val response = execute {
                httpClient.get("$baseUrl/api/v2/orgs/companies.json") { authorize() }
            }
            val companies = response.body<Envelope<List<CompanyDto>>>().data
            val companyId = companies.firstOrNull()?.id
                ?: throw InventoryApiException("利用できる拠点が見つかりませんでした")
            cachedCompanyId = companyId
            companyId
        }
    }

    private fun HttpRequestBuilder.authorize() {
        val token = apiToken.trim()
        if (token.isEmpty()) {
            throw InventoryApiException(
                "API トークンが設定されていません。" +
                    "local.properties に zaico.api.token を設定してください",
            )
        }
        header(HttpHeaders.Authorization, "Bearer $token")
    }

    /** リクエストを実行し、HTTP エラーの場合はレスポンスの内容を例外に変換する。 */
    private suspend fun execute(request: suspend () -> HttpResponse): HttpResponse {
        val response = request()
        if (response.status.isSuccess()) return response

        val errorBody = runCatching { response.bodyAsText() }.getOrDefault("")
        val apiMessage = runCatching {
            val error = errorJson.decodeFromString<ErrorDto>(errorBody)
            error.detail ?: error.message ?: error.title
        }.getOrNull()

        throw InventoryApiException(
            message = apiMessage?.takeIf { it.isNotBlank() }
                ?: "API リクエストに失敗しました（HTTP ${response.status.value}）",
            statusCode = response.status.value,
        )
    }

    private companion object {
        const val PAGE_SIZE = 100
        val errorJson = Json { ignoreUnknownKeys = true }
    }
}

// region API DTO

@Serializable
private data class Envelope<T>(val data: T)

@Serializable
private data class CompanyDto(val id: Int)

@Serializable
private data class InventoryDto(
    val id: Int,
    val title: String? = null,
    val quantity: String? = null,
    val unit: String? = null,
    val place: String? = null,
    val category: String? = null,
    val state: String? = null,
    val etc: String? = null,
) {
    fun toInventory(): Inventory = Inventory(
        id = id,
        title = title.orEmpty(),
        quantity = quantity.orEmpty(),
        unit = unit?.takeIf { it.isNotBlank() },
        place = place?.takeIf { it.isNotBlank() },
        category = category?.takeIf { it.isNotBlank() },
        state = state?.takeIf { it.isNotBlank() },
        etc = etc?.takeIf { it.isNotBlank() },
    )
}

@Serializable
private data class CreateInventoryRequestDto(
    val title: String,
    val quantity: String? = null,
    val unit: String? = null,
    val place: String? = null,
    val category: String? = null,
)

@Serializable
private data class ErrorDto(
    val detail: String? = null,
    val message: String? = null,
    val title: String? = null,
)

// endregion
