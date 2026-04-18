package com.example.nexus

import android.view.*
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(private val list: MutableList<Message>) :
    RecyclerView.Adapter<ChatAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val text: TextView = view.findViewById(R.id.messageText)
        val name: TextView = view.findViewById(R.id.userName)
        val avatar: TextView = view.findViewById(R.id.avatar)
        val container: LinearLayout = view.findViewById(R.id.container)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val msg = list[position]

        holder.text.text = msg.text
        holder.name.text = msg.userName
        holder.avatar.text =
            msg.userName.firstOrNull()?.uppercase() ?: "?"

        if (msg.isMe) {
            holder.container.gravity = Gravity.END
            holder.text.setBackgroundResource(R.drawable.bg_message_me)
        } else {
            holder.container.gravity = Gravity.START
            holder.text.setBackgroundResource(R.drawable.bg_message)
        }
    }

    override fun getItemCount() = list.size

    fun addMessage(msg: Message) {
        list.add(msg)
        notifyItemInserted(list.size - 1)
    }
}