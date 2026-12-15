package com.eva.lead.capture.ui.fragments.leadform

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.eva.lead.capture.databinding.ItemAddPhotoBinding
import com.eva.lead.capture.databinding.ItemMediaBinding
import java.io.File

class EvaAttachedMediaAdapter(val mContext: Context) :
    RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private var mList: List<String?> = listOf(null, null)
    internal var onItemClickListener: (path: String, action: String, position: Int) -> Unit = { _, _, _ -> }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_PLACEHOLDER) {
            val binding = ItemAddPhotoBinding.inflate(LayoutInflater.from(mContext), parent, false)
            EvaAddMediaVH(binding)
        } else {
            val binding = ItemMediaBinding.inflate(LayoutInflater.from(mContext), parent, false)
            EvaMediaVH(binding)
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int
    ) {
        if (holder is EvaMediaVH) {
            holder.bind(position)
        } else if (holder is EvaAddMediaVH) {
            holder.bind(position)
        }
    }

    fun setList(mediaList: List<String?>?) {
        val slots = MutableList<String?>(MAX_SLOTS) { null }
        mediaList?.take(MAX_SLOTS)?.forEachIndexed { index, path ->
            slots[index] = path
        }
        this.mList = slots
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = MAX_SLOTS

    override fun getItemViewType(position: Int): Int {
        return if (mList.getOrNull(position).isNullOrEmpty()) {
            VIEW_TYPE_PLACEHOLDER
        } else {
            VIEW_TYPE_MEDIA
        }
    }

    inner class EvaMediaVH(val binding: ItemMediaBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(position: Int) {
            val path = mList[position].orEmpty()
            val file = File(path)
            Glide.with(mContext).load(file).into(binding.ivEventLogo)
            binding.ivCross.setOnClickListener {
                onItemClickListener.invoke(path, "remove", position)
            }
            binding.clSelectedImage.setOnClickListener {
                onItemClickListener.invoke(path, "select", position)
            }
        }
    }

    inner class EvaAddMediaVH(val binding: ItemAddPhotoBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(position: Int) {
            binding.root.setOnClickListener {
                onItemClickListener.invoke("", "add", position)
            }
        }
    }

    companion object {
        private const val VIEW_TYPE_MEDIA = 0
        private const val VIEW_TYPE_PLACEHOLDER = 1
        private const val MAX_SLOTS = 2
    }
}