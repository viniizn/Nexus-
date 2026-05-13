package com.example.nexus

import android.graphics.Color
import android.view.*
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ChatAdapter(private val list: MutableList<Message>) :
    RecyclerView.Adapter<ChatAdapter.VH>() {

    private val nameColors = listOf(
        "#8B5CF6",
        "#06B6D4",
        "#10B981",
        "#F59E0B",
        "#EF4444",
        "#EC4899",
        "#3B82F6",
        "#84CC16"
    )

    private val colorMap = mutableMapOf<String, String>()
    private var colorIndex = 0

    private fun colorForUser(name: String): Int {
        if (!colorMap.containsKey(name)) {
            colorMap[name] = nameColors[colorIndex % nameColors.size]
            colorIndex++
        }

        return Color.parseColor(colorMap[name]!!)
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {

        val container: LinearLayout =
            view.findViewById(R.id.container)

        val messageRow: LinearLayout =
            view.findViewById(R.id.messageRow)

        val userName: TextView =
            view.findViewById(R.id.userName)

        val avatar: TextView =
            view.findViewById(R.id.avatar)

        val messageText: TextView =
            view.findViewById(R.id.messageText)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): VH {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)

        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {

        val msg = list[position]

        holder.messageText.text = msg.text
        holder.messageText.textSize = 14f

        // SISTEMA
        if (msg.userName == "SYSTEM") {

            holder.avatar.visibility = View.GONE
            holder.userName.visibility = View.GONE

            holder.messageRow.gravity =
                Gravity.CENTER_HORIZONTAL

            holder.messageText.setBackgroundResource(
                R.drawable.bg_message_system
            )

            holder.messageText.setTextColor(
                Color.parseColor("#6B6B8A")
            )

            holder.messageText.textSize = 12f

            return
        }

        // MINHA MENSAGEM
        if (msg.isMe) {

            holder.messageRow.gravity = Gravity.END

            holder.avatar.visibility = View.GONE
            holder.userName.visibility = View.GONE

            holder.messageText.setBackgroundResource(
                R.drawable.bg_message_me
            )

            holder.messageText.setTextColor(Color.WHITE)

        } else {

            // OUTRO USUÁRIO

            holder.messageRow.gravity = Gravity.START

            holder.avatar.visibility = View.VISIBLE
            holder.userName.visibility = View.VISIBLE

            val initial =
                msg.userName.firstOrNull()?.uppercase() ?: "?"

            holder.avatar.text = initial

            holder.avatar.setBackgroundResource(
                R.drawable.bg_avatar
            )

            holder.userName.text = msg.userName

            holder.userName.setTextColor(
                colorForUser(msg.userName)
            )

            holder.messageText.setBackgroundResource(
                R.drawable.bg_message
            )

            holder.messageText.setTextColor(
                Color.parseColor("#E0E0F0")
            )
        }
    }

    override fun getItemCount(): Int {
        return list.size
    }

    fun addMessage(msg: Message) {
        list.add(msg)
        notifyItemInserted(list.size - 1)
    }
}