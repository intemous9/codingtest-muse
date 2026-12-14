package jp.co.zaico.codingtest.ui.inventorylist

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import jp.co.zaico.codingtest.Inventory
import jp.co.zaico.codingtest.R
import jp.co.zaico.codingtest.databinding.FirstItemBinding

/** 在庫一覧の RecyclerView アダプタ。 */
class InventoryAdapter(
    private val onItemClick: (Inventory) -> Unit,
) : ListAdapter<Inventory, InventoryAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = FirstItemBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: FirstItemBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(inventory: Inventory) {
            binding.inventoryIdTextView.text =
                binding.root.context.getString(R.string.inventory_id_value, inventory.id)
            binding.inventoryTitleTextView.text = inventory.title
            binding.inventoryQuantityTextView.text = inventory.quantityLabel
            binding.root.setOnClickListener { onItemClick(inventory) }
        }
    }

    companion object {
        /**
         * 同一アイテムかどうかはタイトルではなく一意な ID で判定する。
         * （同名の在庫が複数存在し得るため）
         */
        val DIFF_CALLBACK: DiffUtil.ItemCallback<Inventory> =
            object : DiffUtil.ItemCallback<Inventory>() {
                override fun areItemsTheSame(oldItem: Inventory, newItem: Inventory): Boolean =
                    oldItem.id == newItem.id

                override fun areContentsTheSame(oldItem: Inventory, newItem: Inventory): Boolean =
                    oldItem == newItem
            }
    }
}
