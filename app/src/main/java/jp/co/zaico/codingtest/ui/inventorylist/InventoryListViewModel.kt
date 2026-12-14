package jp.co.zaico.codingtest.ui.inventorylist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import jp.co.zaico.codingtest.Inventory
import jp.co.zaico.codingtest.data.InventoryApiException
import jp.co.zaico.codingtest.data.InventoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 在庫一覧画面の UI 状態。 */
data class InventoryListUiState(
    val inventories: List<Inventory> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null && inventories.isEmpty()
}

/**
 * 在庫一覧画面の ViewModel（MVVM の ViewModel 層）。
 *
 * Context や View への参照を持たず、リポジトリから取得したデータを
 * [StateFlow] で公開する。画面回転や再表示でも状態が保持される。
 */
class InventoryListViewModel(
    private val repository: InventoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryListUiState())
    val uiState: StateFlow<InventoryListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    /** 現在の検索キーワードで一覧を再取得する。追加画面から戻った際の更新にも使う。 */
    fun refresh() {
        loadInventories(debounceMillis = 0)
    }

    /** 検索キーワードの変更を受け取り、少し待ってから検索する。 */
    fun onSearchQueryChanged(query: String) {
        if (query == _uiState.value.searchQuery) return
        _uiState.update { it.copy(searchQuery = query) }
        loadInventories(debounceMillis = SEARCH_DEBOUNCE_MILLIS)
    }

    private fun loadInventories(debounceMillis: Long) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (debounceMillis > 0) delay(debounceMillis)
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val inventories = repository.getInventories(
                    titleQuery = _uiState.value.searchQuery,
                )
                _uiState.update {
                    it.copy(inventories = inventories, isLoading = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InventoryApiException) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.message)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "通信に失敗しました。ネットワーク接続を確認してください",
                    )
                }
            }
        }
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MILLIS = 300L

        fun factory(repository: InventoryRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { InventoryListViewModel(repository) }
            }
    }
}
