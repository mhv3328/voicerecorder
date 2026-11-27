package com.example.voicerecorder

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.voicerecorder.databinding.ItemRecordingBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecordingsAdapter(
    private var items: List<File>,
    private val onPlay: (File) -> Unit,
    private val onDelete: (File) -> Unit
) : RecyclerView.Adapter<RecordingsAdapter.VH>() {

    inner class VH(val binding: ItemRecordingBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemRecordingBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val file = items[position]
        val date = Date(file.lastModified())
        holder.binding.recordingName.text =
            SimpleDateFormat("d MMM yyyy, HH:mm:ss", Locale.getDefault()).format(date)
        val kb = file.length() / 1024
        holder.binding.recordingSize.text =
            holder.itemView.context.getString(R.string.size_kb, kb)
        holder.binding.playButton.setOnClickListener { onPlay(file) }
        holder.binding.deleteButton.setOnClickListener { onDelete(file) }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<File>) {
        items = newItems
        notifyDataSetChanged()
    }
}
