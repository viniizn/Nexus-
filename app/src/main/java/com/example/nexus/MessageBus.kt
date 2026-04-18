package com.example.nexus

object MessageBus {
    private var listener: ((String) -> Unit)? = null

    fun setListener(l: (String) -> Unit) {
        listener = l
    }

    fun send(msg: String) {
        listener?.invoke(msg)
    }


}