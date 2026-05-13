package com.gandhasiri.guard.ui

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.gandhasiri.guard.R
import com.gandhasiri.guard.data.Tree
import com.gandhasiri.guard.databinding.ItemTreeBinding
import java.io.File
import java.util.Locale

class TreeAdapter(
    private val onShareTree: (Tree) -> Unit
) : ListAdapter<Tree, TreeAdapter.TreeViewHolder>(TreeDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TreeViewHolder {
        val binding = ItemTreeBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TreeViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TreeViewHolder, position: Int) {
        holder.bind(getItem(position), onShareTree)
    }

    class TreeViewHolder(
        private val binding: ItemTreeBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(tree: Tree, onShareTree: (Tree) -> Unit) {
            val context = binding.root.context
            val maturityStatus = Tree.calculateMaturity(tree.age, tree.girth)

            binding.treeIdText.text = tree.treeId
            binding.girthText.text = String.format(
                Locale.getDefault(),
                "Age: %d yrs  |  Breadth: %.1f cm",
                tree.age,
                tree.girth
            )
            binding.maturityStatusText.text = maturityStatus
            binding.gpsStatusText.text = String.format(
                Locale.getDefault(),
                "GPS tagged: %.5f, %.5f",
                tree.latitude,
                tree.longitude
            )

            val statusColor = when (maturityStatus) {
                "Mature Tree" -> R.color.sandalwood_500
                "Growing Well" -> R.color.forest_500
                else -> R.color.muted_text
            }
            binding.maturityStatusText.setTextColor(ContextCompat.getColor(context, statusColor))

            val imageFile = File(tree.photoPath)
            if (imageFile.exists()) {
                binding.treeImage.setPadding(0, 0, 0, 0)
                binding.treeImage.setImageBitmap(BitmapFactory.decodeFile(imageFile.absolutePath))
            } else {
                val padding = context.resources.getDimensionPixelSize(R.dimen.tree_image_placeholder_padding)
                binding.treeImage.setPadding(padding, padding, padding, padding)
                binding.treeImage.setImageResource(R.drawable.ic_tree_24)
            }

            binding.shareRecordButton.setOnClickListener {
                onShareTree(tree)
            }
        }
    }

    private class TreeDiffCallback : DiffUtil.ItemCallback<Tree>() {
        override fun areItemsTheSame(oldItem: Tree, newItem: Tree): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Tree, newItem: Tree): Boolean {
            return oldItem == newItem
        }
    }
}
