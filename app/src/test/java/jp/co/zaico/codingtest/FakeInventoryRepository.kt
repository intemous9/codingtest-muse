package jp.co.zaico.codingtest

import jp.co.zaico.codingtest.data.CreateInventoryParams
import jp.co.zaico.codingtest.data.InventoryRepository

/** ViewModel の単体テストで使うフェイクリポジトリ。 */
class FakeInventoryRepository : InventoryRepository {

    var inventoriesResult: Result<List<Inventory>> = Result.success(emptyList())
    var inventoryResult: Result<Inventory> = Result.success(
        Inventory(id = 1, title = "テスト物品", quantity = "1"),
    )
    var createResult: Result<Inventory> = Result.success(
        Inventory(id = 100, title = "作成された物品", quantity = "1"),
    )

    var lastTitleQuery: String? = null
        private set
    var lastInventoryId: Int? = null
        private set
    var lastCreateParams: CreateInventoryParams? = null
        private set
    var createCallCount: Int = 0
        private set

    override suspend fun getInventories(titleQuery: String?): List<Inventory> {
        lastTitleQuery = titleQuery
        return inventoriesResult.getOrThrow()
    }

    override suspend fun getInventory(inventoryId: Int): Inventory {
        lastInventoryId = inventoryId
        return inventoryResult.getOrThrow()
    }

    override suspend fun createInventory(params: CreateInventoryParams): Inventory {
        createCallCount++
        lastCreateParams = params
        return createResult.getOrThrow()
    }
}
