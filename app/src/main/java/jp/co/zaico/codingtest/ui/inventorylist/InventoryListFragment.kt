package jp.co.zaico.codingtest.ui.inventorylist

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import jp.co.zaico.codingtest.R
import jp.co.zaico.codingtest.ZaicoApplication
import jp.co.zaico.codingtest.databinding.FragmentFirstBinding
import kotlinx.coroutines.launch

/** 在庫一覧画面。検索キーワードによるタイトル絞り込みにも対応する。 */
class InventoryListFragment : Fragment() {

    private var _binding: FragmentFirstBinding? = null
    private val binding: FragmentFirstBinding
        get() = checkNotNull(_binding) { "Binding is only valid between onCreateView and onDestroyView" }

    private val viewModel: InventoryListViewModel by viewModels {
        val application = requireActivity().application as ZaicoApplication
        InventoryListViewModel.factory(application.inventoryRepository)
    }

    private lateinit var inventoryAdapter: InventoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentFirstBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupSearchInput()
        observeUiState()
    }

    override fun onResume() {
        super.onResume()
        // 在庫追加画面から戻ったときに最新の一覧を表示する
        viewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // View の破棄に合わせて参照を切り、メモリリークを防ぐ
        _binding = null
    }

    private fun setupRecyclerView() {
        inventoryAdapter = InventoryAdapter { inventory ->
            val arguments = bundleOf(ARG_INVENTORY_ID to inventory.id)
            findNavController().navigate(
                R.id.action_InventoryListFragment_to_InventoryDetailFragment,
                arguments,
            )
        }
        val layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.apply {
            this.layoutManager = layoutManager
            adapter = inventoryAdapter
            addItemDecoration(
                DividerItemDecoration(requireContext(), layoutManager.orientation),
            )
        }
    }

    private fun setupSearchInput() {
        binding.searchInputText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                viewModel.onSearchQueryChanged(s?.toString().orEmpty())
            }

            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    inventoryAdapter.submitList(state.inventories)
                    binding.loadingProgressBar.isVisible = state.isLoading
                    binding.emptyMessageTextView.isVisible = state.isEmpty
                    binding.errorMessageTextView.isVisible = state.errorMessage != null
                    binding.errorMessageTextView.text = state.errorMessage
                }
            }
        }
    }

    companion object {
        const val ARG_INVENTORY_ID = "inventoryId"
    }
}
