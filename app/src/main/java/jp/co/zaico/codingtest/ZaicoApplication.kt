package jp.co.zaico.codingtest

import android.app.Application
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import jp.co.zaico.codingtest.data.InventoryRepository
import jp.co.zaico.codingtest.data.ZaicoInventoryRepository
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * アプリ全体で共有する依存オブジェクトを保持する Application クラス。
 *
 * DI フレームワークを使わず、手動でリポジトリを組み立てることで
 * 依存関係を追いやすくしている。HttpClient はプロセスで 1 つだけ生成する。
 */
class ZaicoApplication : Application() {

    @OptIn(ExperimentalSerializationApi::class)
    val inventoryRepository: InventoryRepository by lazy {
        ZaicoInventoryRepository(
            httpClient = HttpClient(Android) {
                install(ContentNegotiation) {
                    json(
                        Json {
                            ignoreUnknownKeys = true
                            // null の任意項目はリクエストボディに含めない
                            explicitNulls = false
                        },
                    )
                }
            },
            baseUrl = getString(R.string.api_endpoint),
            apiToken = BuildConfig.ZAICO_API_TOKEN,
            configuredCompanyId = BuildConfig.ZAICO_COMPANY_ID,
        )
    }
}
