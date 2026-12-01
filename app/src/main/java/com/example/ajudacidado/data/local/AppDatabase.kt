package com.example.ajudacidado.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.ajudacidado.data.local.dao.ChatDao
import com.example.ajudacidado.data.local.dao.CidadaoDao
import com.example.ajudacidado.data.local.dao.ContaDemandaDao
import com.example.ajudacidado.data.local.dao.DemandaDao
import com.example.ajudacidado.data.local.entity.ChatMensagemEntity
import com.example.ajudacidado.data.local.entity.CidadaoEntity
import com.example.ajudacidado.data.local.entity.DemandaContaEntity
import com.example.ajudacidado.data.local.entity.DemandaEntity
import com.example.ajudacidado.data.local.entity.PendenciaSyncEntity

@Database(
    entities = [
        DemandaEntity::class,
        CidadaoEntity::class,
        DemandaContaEntity::class,
        PendenciaSyncEntity::class,
        ChatMensagemEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun demandaDao(): DemandaDao
    abstract fun cidadaoDao(): CidadaoDao
    abstract fun contaDemandaDao(): ContaDemandaDao
    abstract fun chatDao(): ChatDao
}