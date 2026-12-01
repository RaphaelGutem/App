package com.example.ajudacidado.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseProvider {
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `chat_mensagens` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerUid` TEXT NOT NULL, `papel` TEXT NOT NULL, `texto` TEXT NOT NULL, `criadoEm` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_chat_mensagens_ownerUid_criadoEm` ON `chat_mensagens` (`ownerUid`, `criadoEm`)"
            )
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS demandas_conta (ownerUid TEXT NOT NULL, id TEXT NOT NULL, titulo TEXT NOT NULL, descricao TEXT NOT NULL, categoria TEXT NOT NULL, prioridade TEXT NOT NULL, status TEXT NOT NULL, localizacao TEXT, dataCriacao INTEGER NOT NULL, dataAlteracaoStatus INTEGER, retencaoAcumuladaMillis INTEGER NOT NULL DEFAULT 0, retencaoVerificacaoElapsed INTEGER, retencaoVerificacaoBoot INTEGER, versaoRemota INTEGER NOT NULL, atualizadoEm INTEGER NOT NULL, PRIMARY KEY(ownerUid, id))")
            db.execSQL("CREATE TABLE IF NOT EXISTS sync_pendencias (ownerUid TEXT NOT NULL, id TEXT NOT NULL, mutacao TEXT NOT NULL, versaoBase INTEGER NOT NULL, excluir INTEGER NOT NULL, falha INTEGER NOT NULL, conflitoJson TEXT, PRIMARY KEY(ownerUid, id))")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE demandas ADD COLUMN dataAlteracaoStatus INTEGER")
            db.execSQL("ALTER TABLE demandas ADD COLUMN retencaoAcumuladaMillis INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE demandas ADD COLUMN retencaoVerificacaoElapsed INTEGER")
            db.execSQL("ALTER TABLE demandas ADD COLUMN retencaoVerificacaoBoot INTEGER")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS cidadaos (id INTEGER NOT NULL, nome TEXT NOT NULL, email TEXT NOT NULL, PRIMARY KEY(id))")
        }
    }

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // A versão 2 foi publicada sem alteração de esquema.
        }
    }

    @Volatile
    private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "voz_cidadao.db"
            ).addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6
            ).build().also {
                INSTANCE = it
            }
        }
    }
}