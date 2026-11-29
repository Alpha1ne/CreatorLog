package com.creatorlog.app.util

import android.content.Context
import androidx.room.withTransaction
import com.creatorlog.app.data.local.AppDatabase
import com.creatorlog.app.data.model.IdeaVaultEntry
import com.creatorlog.app.data.model.Promotion
import com.creatorlog.app.data.model.Reminder
import com.creatorlog.app.data.model.SongPost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object JsonBackupSerializer {

    private const val CURRENT_BACKUP_VERSION = 1

    private data class BackupDataSnapshot(
        val songs: List<SongPost>,
        val ideas: List<IdeaVaultEntry>,
        val reminders: List<Reminder>,
        val promotions: List<Promotion>
    )

    suspend fun generateBackupJson(context: Context): String = withContext(Dispatchers.Default) {
        val database = AppDatabase.getDatabase(context)

        val snapshot = database.withTransaction {
            BackupDataSnapshot(
                songs = database.songPostDao().getAllSongPosts().first(),
                ideas = database.ideaVaultDao().getAllIdeas().first(),
                reminders = database.reminderDao().getAllReminders().first(),
                promotions = database.promotionDao().getAllPromotions().first()
            )
        }

        val root = JSONObject()
        root.put("version", CURRENT_BACKUP_VERSION)
        root.put("appVersion", com.creatorlog.app.BuildConfig.VERSION_NAME)
        root.put("schemaVersion", database.openHelper.readableDatabase.version)
        root.put("exportedAt", System.currentTimeMillis())

        val songsArray = JSONArray()
        snapshot.songs.forEach { song ->
            songsArray.put(JSONObject().apply {
                put("id", song.id)
                put("entryNumber", song.entryNumber)
                put("title", song.title)
                put("movieName", song.movieName)
                put("singers", song.singers)
                put("notes", song.notes)
                put("musicDirector", song.musicDirector)
                put("language", song.language)
                put("postDate", song.postDate ?: JSONObject.NULL)
                put("contentLink", song.contentLink ?: JSONObject.NULL)
                put("isPostedConfirmed", song.isPostedConfirmed)
            })
        }
        root.put("songs", songsArray)

        val ideasArray = JSONArray()
        snapshot.ideas.forEach { idea ->
            ideasArray.put(JSONObject().apply {
                put("id", idea.id)
                put("title", idea.title)
                put("content", idea.content)
                put("category", idea.category ?: JSONObject.NULL)
                put("color", idea.color ?: JSONObject.NULL)
                put("isPosted", idea.isPosted)
                put("createdAt", idea.createdAt)
                put("updatedAt", idea.updatedAt)
                put("isPinned", idea.isPinned)
            })
        }
        root.put("ideas", ideasArray)

        val remindersArray = JSONArray()
        snapshot.reminders.forEach { reminder ->
            remindersArray.put(JSONObject().apply {
                put("id", reminder.id)
                put("title", reminder.title)
                put("note", reminder.note)
                put("reminderDate", reminder.reminderDate)
                put("reminderTime", reminder.reminderTime ?: JSONObject.NULL)
                put("repeatType", reminder.repeatType.name)
                put("notificationsEnabled", reminder.notificationsEnabled)
                put("colorLabel", reminder.colorLabel ?: JSONObject.NULL)
                put("createdAt", reminder.createdAt)
                put("updatedAt", reminder.updatedAt)
            })
        }
        root.put("reminders", remindersArray)

        val promotionsArray = JSONArray()
        snapshot.promotions.forEach { promo ->
            promotionsArray.put(JSONObject().apply {
                put("id", promo.id)
                put("promotionTitle", promo.promotionTitle)
                put("amount", promo.amount)
                put("paymentStatus", promo.paymentStatus.name)
                put("client", promo.client ?: JSONObject.NULL)
                put("contentLink", promo.contentLink ?: JSONObject.NULL)
                put("notes", promo.notes ?: JSONObject.NULL)
                put("createdAt", promo.createdAt)
                put("paymentDate", promo.paymentDate ?: JSONObject.NULL)
            })
        }
        root.put("promotions", promotionsArray)

        root.toString(4)
    }
}
