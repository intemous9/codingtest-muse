package jp.co.zaico.codingtest.ui.inventorydetail

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import jp.co.zaico.codingtest.Inventory
import jp.co.zaico.codingtest.R
import jp.co.zaico.codingtest.ZaicoApplication
import jp.co.zaico.codingtest.databinding.FragmentSecondBinding
import jp.co.zaico.codingtest.ui.inventorylist.InventoryListFragment
import kotlinx.coroutines.launch

/** 在庫詳細画面。 */
class InventoryDetailFragment : Fragment() {

    private var _binding: FragmentSecondBinding? = null
    private val binding: FragmentSecondBinding
        get() = checkNotNull(_binding) { "Binding is only valid between onCreateView and onDestroyView" }

    private val viewModel: InventoryDetailViewModel by viewModels {
        val application = requireActivity().application as ZaicoApplication
        InventoryDetailViewModel.factory(application.inventoryRepository)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSecondBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        observeUiState()
        // 引数が無い・不正な場合もクラッシュさせず、エラー表示に倒す
        val inventoryId = arguments?.getInt(InventoryListFragment.ARG_INVENTORY_ID, INVALID_ID)
            ?: INVALID_ID
        viewModel.load(inventoryId)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.loadingProgressBar.isVisible = state.isLoading
                    binding.errorMessageTextView.isVisible = state.errorMessage != null
                    binding.errorMessageTextView.text = state.errorMessage
                    state.inventory?.let { showInventory(it) }
                }
            }
        }
    }

    private fun showInventory(inventory: Inventory) {
        val emptyLabel = getString(R.string.inventory_detail_empty_value)
        binding.textViewId.text = getString(R.string.inventory_id_value, inventory.id)
        binding.textViewTitle.text = inventory.title
        binding.textViewQuantity.text = inventory.quantityLabel.ifBlank { emptyLabel }
        binding.textViewPlace.text = inventory.place ?: emptyLabel
        binding.textViewCategory.text = inventory.category ?: emptyLabel
        binding.textViewState.text = inventory.state ?: emptyLabel
        binding.textViewEtc.text = inventory.etc ?: emptyLabel
    }

    private companion object {
        const val INVALID_ID = -1
    }
}
