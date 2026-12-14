package jp.co.zaico.codingtest.ui

import jp.co.zaico.codingtest.FakeInventoryRepository
import jp.co.zaico.codingtest.Inventory
import jp.co.zaico.codingtest.data.InventoryApiException
import jp.co.zaico.codingtest.ui.addinventory.AddInventoryViewModel
import jp.co.zaico.codingtest.ui.addinventory.InventoryInputValidator
import jp.co.zaico.codingtest.ui.inventorydetail.InventoryDetailViewModel
import jp.co.zaico.codingtest.ui.inventorylist.InventoryAdapter
import jp.co.zaico.codingtest.ui.inventorylist.InventoryListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // region 一覧

    @Test
    // 一覧取得に成功するとUI状態に反映される
    fun list_success_updatesUiState() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository().apply {
            inventoriesResult = Result.success(
                listOf(Inventory(id = 1, title = "物品A", quantity = "1")),
            )
        }
        val viewModel = InventoryListViewModel(repository)

        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(listOf("物品A"), state.inventories.map { it.title })
    }

    @Test
    // 一覧取得に失敗するとエラーメッセージが表示される
    fun list_failure_showsErrorMessage() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository().apply {
            inventoriesResult = Result.failure(InventoryApiException("権限がありません", 403))
        }
        val viewModel = InventoryListViewModel(repository)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals("権限がありません", viewModel.uiState.value.errorMessage)
        assertTrue(viewModel.uiState.value.inventories.isEmpty())
    }

    @Test
    // 検索キーワードはデバウンス後にリポジトリへ渡る
    fun search_isDebouncedBeforeCallingRepository() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository()
        val viewModel = InventoryListViewModel(repository)

        viewModel.onSearchQueryChanged("ねじ")
        advanceTimeBy(299)
        assertNull(repository.lastTitleQuery)

        advanceUntilIdle()
        assertEquals("ねじ", repository.lastTitleQuery)
    }

    // endregion

    // region 詳細

    @Test
    // 詳細取得に成功するとUI状態に反映される
    fun detail_success_updatesUiState() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository().apply {
            inventoryResult = Result.success(
                Inventory(id = 42, title = "詳細物品", quantity = "5", unit = "個"),
            )
        }
        val viewModel = InventoryDetailViewModel(repository)

        viewModel.load(42)
        advanceUntilIdle()

        assertEquals(42, repository.lastInventoryId)
        assertEquals("詳細物品", viewModel.uiState.value.inventory?.title)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    // 不正なIDでは通信せずエラーになる
    fun detail_invalidId_showsErrorWithoutRequest() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository()
        val viewModel = InventoryDetailViewModel(repository)

        viewModel.load(-1)
        advanceUntilIdle()

        assertNull(repository.lastInventoryId)
        assertNotNull(viewModel.uiState.value.errorMessage)
    }

    // endregion

    // region 追加

    @Test
    // タイトル未入力では作成APIを呼ばずエラーになる
    fun add_blankTitle_showsErrorWithoutCallingApi() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository()
        val viewModel = AddInventoryViewModel(repository)

        viewModel.submit(title = "  ", quantity = "", unit = "", place = "", category = "")
        advanceUntilIdle()

        assertEquals(0, repository.createCallCount)
        assertEquals("タイトルを入力してください", viewModel.uiState.value.errorMessage)
    }

    @Test
    // 数量が数値でない場合は作成APIを呼ばずエラーになる
    fun add_nonNumericQuantity_showsErrorWithoutCallingApi() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository()
        val viewModel = AddInventoryViewModel(repository)

        viewModel.submit(title = "物品", quantity = "abc", unit = "", place = "", category = "")
        advanceUntilIdle()

        assertEquals(0, repository.createCallCount)
        assertEquals("数量は数値で入力してください", viewModel.uiState.value.errorMessage)
    }

    @Test
    // 作成に成功すると作成結果がUI状態に入る
    fun add_success_setsCreatedInventory() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository().apply {
            createResult = Result.success(
                Inventory(id = 100, title = "新規物品", quantity = "2", unit = "箱"),
            )
        }
        val viewModel = AddInventoryViewModel(repository)

        viewModel.submit(
            title = "新規物品",
            quantity = "2",
            unit = "箱",
            place = "倉庫",
            category = "製品",
        )
        advanceUntilIdle()

        assertEquals(1, repository.createCallCount)
        assertEquals("新規物品", repository.lastCreateParams?.title)
        assertEquals("倉庫", repository.lastCreateParams?.place)
        assertEquals(100, viewModel.uiState.value.createdInventory?.id)
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    // 作成に失敗するとエラーメッセージが表示される
    fun add_failure_showsErrorMessage() = runTest(testDispatcher) {
        val repository = FakeInventoryRepository().apply {
            createResult = Result.failure(InventoryApiException("タイトルが不正です", 400))
        }
        val viewModel = AddInventoryViewModel(repository)

        viewModel.submit(title = "物品", quantity = "", unit = "", place = "", category = "")
        advanceUntilIdle()

        assertEquals("タイトルが不正です", viewModel.uiState.value.errorMessage)
        assertNull(viewModel.uiState.value.createdInventory)
    }

    // endregion

    // region 入力チェック・DiffUtil

    @Test
    // 入力チェックはタイトル必須と数量の範囲を検証する
    fun validator_checksTitleAndQuantityRange() {
        assertNotNull(InventoryInputValidator.validate("", ""))
        assertNotNull(InventoryInputValidator.validate("a".repeat(201), ""))
        assertNotNull(InventoryInputValidator.validate("物品", "-1"))
        assertNotNull(InventoryInputValidator.validate("物品", "1,000"))
        assertNull(InventoryInputValidator.validate("物品", ""))
        assertNull(InventoryInputValidator.validate("物品", "0"))
        assertNull(InventoryInputValidator.validate("物品", "1.5"))
    }

    @Test
    // DiffUtilは同名でもIDが違えば別アイテムとして扱う
    fun diffUtil_sameTitleDifferentId_areDifferentItems() {
        val first = Inventory(id = 1, title = "同名物品", quantity = "1")
        val second = Inventory(id = 2, title = "同名物品", quantity = "1")
        val updated = Inventory(id = 1, title = "同名物品", quantity = "2")

        assertFalse(InventoryAdapter.DIFF_CALLBACK.areItemsTheSame(first, second))
        assertTrue(InventoryAdapter.DIFF_CALLBACK.areItemsTheSame(first, updated))
        assertFalse(InventoryAdapter.DIFF_CALLBACK.areContentsTheSame(first, updated))
    }

    // endregion
}
