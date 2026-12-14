package jp.co.zaico.codingtest

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import jp.co.zaico.codingtest.databinding.ActivityAddBinding
import jp.co.zaico.codingtest.ui.addinventory.AddInventoryViewModel
import kotlinx.coroutines.launch

/**
 * 在庫追加画面。
 *
 * タイトル（必須）に加えて、数量・単位・保管場所・カテゴリを任意で登録できる。
 * 作成に成功したら [RESULT_OK] を返して画面を閉じ、一覧側で再取得される。
 */
class AddActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddBinding

    private val viewModel: AddInventoryViewModel by viewModels {
        val application = application as ZaicoApplication
        AddInventoryViewModel.factory(application.inventoryRepository)
    }

    /** 成功時の Toast と画面遷移を一度だけ行うためのフラグ。 */
    private var hasFinishedWithSuccess = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddBinding.inflate(layoutInflater)
        setContentView(binding.root)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.submitButton.setOnClickListener {
            viewModel.submit(
                title = binding.titleInputText.text?.toString().orEmpty(),
                quantity = binding.quantityInputText.text?.toString().orEmpty(),
                unit = binding.unitInputText.text?.toString().orEmpty(),
                place = binding.placeInputText.text?.toString().orEmpty(),
                category = binding.categoryInputText.text?.toString().orEmpty(),
            )
        }

        observeUiState()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.loadingProgressBar.isVisible = state.isSubmitting
                    binding.submitButton.isEnabled = !state.isSubmitting
                    binding.errorMessageTextView.isVisible = state.errorMessage != null
                    binding.errorMessageTextView.text = state.errorMessage

                    val created = state.createdInventory
                    if (created != null && !hasFinishedWithSuccess) {
                        hasFinishedWithSuccess = true
                        Toast.makeText(
                            this@AddActivity,
                            getString(R.string.add_inventory_success, created.title),
                            Toast.LENGTH_SHORT,
                        ).show()
                        setResult(RESULT_OK)
                        finish()
                    }
                }
            }
        }
    }

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, AddActivity::class.java)
    }
}
