package com.example.ajudacidado.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chat_mensagens",
    indices = [Index(value = ["ownerUid", "criadoEm"])]
)
data class ChatMensagemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerUid: String,
    val papel: String,
    val texto: String,
    val criadoEm: Long = System.currentTimeMillis()
)
