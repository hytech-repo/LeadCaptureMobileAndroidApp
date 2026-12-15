package com.eva.lead.capture.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.eva.lead.capture.data.local.converter.Converters
import com.eva.lead.capture.data.local.dao.AppDao
import com.eva.lead.capture.domain.model.entity.EvaLeadAppointment
import com.eva.lead.capture.domain.model.entity.DeviceInfo
import com.eva.lead.capture.domain.model.entity.EvaLeadData
import com.eva.lead.capture.domain.model.entity.EvaLeadForm
import com.eva.lead.capture.domain.model.entity.Exhibitor
import com.eva.lead.capture.domain.model.entity.LeadAudioRecording
import com.eva.lead.capture.domain.model.entity.QuestionInfo
import com.eva.lead.capture.domain.model.entity.QuickNote


import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Exhibitor::class, EvaLeadForm::class, EvaLeadData::class, LeadAudioRecording::class,
        QuestionInfo::class, DeviceInfo::class, QuickNote::class, EvaLeadAppointment::class],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lead_data ADD COLUMN field_detail TEXT")
                db.execSQL("ALTER TABLE lead_data ADD COLUMN quick_note_json TEXT")
                db.execSQL("ALTER TABLE lead_data ADD COLUMN answer_json TEXT")
            }
        }

        /**
         * Get the singleton instance of AppDatabase
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "eva_lead_db" // Name of the DB file
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(false) // Auto-reset DB on version mismatch (optional)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}