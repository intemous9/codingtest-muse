package jp.co.zaico.codingtest.ui.inventorydetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import jp.co.zaico.codingtest.Inventory
import jp.co.zaico.codingtest.data.InventoryApiException
import jp.co.zaico.codingtest.data.InventoryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 在庫詳細画面の UI 状態。 */
data class InventoryDetailUiState(
    val inventory: Inventory? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/** 在庫詳細画面の ViewModel。 */
class InventoryDetailViewModel(
    private val repository: InventoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryDetailUiState())
    val uiState: StateFlow<InventoryDetailUiState> = _uiState.asStateFlow()

    private var loadedInventoryId: Int? = null

    fun load(inventoryId: Int) {
        if (inventoryId <= 0) {
            _uiState.update {
                it.copy(isLoading = false, errorMessage = "在庫 ID が不正です")
            }
            return
        }
        // 同じ ID の再読み込み（画面回転など）では通信を繰り返さない
        if (loadedInventoryId == inventoryId && _uiState.value.inventory != null) return
        loadedInventoryId = inventoryId

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val inventory = repository.getInventory(inventoryId)
                _uiState.update { it.copy(inventory = inventory, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InventoryApiException) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message) }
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
        fun factory(repository: InventoryRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { InventoryDetailViewModel(repository) }
            }
    }
}
