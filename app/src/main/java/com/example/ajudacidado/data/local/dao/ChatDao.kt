package com.example.ajudacidado.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.ajudacidado.data.local.entity.ChatMensagemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_mensagens WHERE ownerUid = :ownerUid ORDER BY criadoEm ASC, id ASC")
    fun observarMensagens(ownerUid: String): Flow<List<ChatMensagemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserir(mensagem: ChatMensagemEntity)

    @Query("DELETE FROM chat_mensagens WHERE ownerUid = :ownerUid")
    suspend fun limparPorUsuario(ownerUid: String)
}