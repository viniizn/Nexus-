package com.example.nexus

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(private val list: MutableList<Message>) :
    RecyclerView.Adapter<ChatAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val text: TextView = view.findViewById(android.R.id.text1)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_1, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val msg = list[position]

        holder.text.text = msg.text

        holder.text.gravity =
            if (msg.isMe) Gravity.END else Gravity.START
    }

    override fun getItemCount() = list.size

    fun addMessage(msg: Message) {
        list.add(msg)
        notifyItemInserted(list.size - 1)
    }
}