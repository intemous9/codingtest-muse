package jp.co.zaico.codingtest.ui.addinventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import jp.co.zaico.codingtest.Inventory
import jp.co.zaico.codingtest.data.CreateInventoryParams
import jp.co.zaico.codingtest.data.InventoryApiException
import jp.co.zaico.codingtest.data.InventoryRepository
import java.math.BigDecimal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 在庫追加画面の UI 状態。 */
data class AddInventoryUiState(
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val createdInventory: Inventory? = null,
)

/** 在庫追加フォームの入力チェック。UI から切り離して単体テストしやすくしている。 */
object InventoryInputValidator {

    const val TITLE_MAX_LENGTH = 200

    /**
     * 入力値を検証し、問題があればエラーメッセージを、なければ null を返す。
     * タイトルは必須（API 仕様で最大 200 文字）、数量は任意だが
     * 入力する場合は 0 以上の数値であること。
     */
    fun validate(title: String, quantity: String): String? {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return "タイトルを入力してください"
        if (trimmedTitle.length > TITLE_MAX_LENGTH) {
            return "タイトルは ${TITLE_MAX_LENGTH} 文字以内で入力してください"
        }

        val trimmedQuantity = quantity.trim()
        if (trimmedQuantity.isNotEmpty()) {
            val value = trimmedQuantity.toBigDecimalOrNull()
                ?: return "数量は数値で入力してください"
            if (value < BigDecimal.ZERO) return "数量は 0 以上で入力してください"
        }
        return null
    }
}

/** 在庫追加画面の ViewModel。 */
class AddInventoryViewModel(
    private val repository: InventoryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddInventoryUiState())
    val uiState: StateFlow<AddInventoryUiState> = _uiState.asStateFlow()

    /**
     * 入力値を検証してから在庫を作成する。
     * 送信中の二重送信は防ぎ、成功時は [AddInventoryUiState.createdInventory] に結果を入れる。
     */
    fun submit(
        title: String,
        quantity: String,
        unit: String,
        place: String,
        category: String,
    ) {
        if (_uiState.value.isSubmitting) return

        val validationError = InventoryInputValidator.validate(title, quantity)
        if (validationError != null) {
            _uiState.update { it.copy(errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            try {
                val created = repository.createInventory(
                    CreateInventoryParams(
                        title = title,
                        quantity = quantity,
                        unit = unit,
                        place = place,
                        category = category,
                    ),
                )
                _uiState.update {
                    it.copy(isSubmitting = false, createdInventory = created)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: InventoryApiException) {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = e.message) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = "通信に失敗しました。ネットワーク接続を確認してください",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(repository: InventoryRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AddInventoryViewModel(repository) }
            }
    }
}
