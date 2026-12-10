package com.atools.app.ui.thought

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atools.app.data.Thought
import com.atools.app.data.ThoughtDatabase
import com.atools.app.data.ThoughtPhotoStore
import com.atools.app.data.ThoughtTextIo
import com.atools.app.util.TimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ThoughtViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ThoughtDatabase.get(application)
    private val photos = ThoughtPhotoStore(application)

    private val _thoughts = MutableStateFlow<List<Thought>>(emptyList())
    val thoughts: StateFlow<List<Thought>> = _thoughts.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        refresh()
    }

    fun refresh(query: String = _query.value) {
        viewModelScope.launch(Dispatchers.IO) {
            _thoughts.value = db.list(query)
        }
    }

    fun setQuery(value: String) {
        _query.value = value
        refresh(value)
    }

    fun add(thought: Thought): Long {
        val now = System.currentTimeMillis()
        val id = db.insert(
            thought.copy(createdAt = now, updatedAt = now)
        )
        refresh()
        _message.value = "已保存想法"
        return id
    }

    fun update(thought: Thought) {
        db.update(thought.copy(updatedAt = System.currentTimeMillis()))
        refresh()
        _message.value = "已保存修改"
    }

    fun delete(thought: Thought) {
        db.delete(thought.id)
        photos.delete(thought.photoPath)
        refresh()
        _message.value = "已删除"
    }

    suspend fun get(id: Long): Thought? = withContext(Dispatchers.IO) { db.get(id) }

    fun photoStore(): ThoughtPhotoStore = photos

    fun messageShown() {
        _message.value = null
    }

    /** Builds one block of text used for copy and share. */
    fun formatForCopy(items: List<Thought>): String = buildString {
        items.forEachIndexed { index, thought ->
            if (index > 0) append("\n\n")
            if (items.size > 1) append("【${index + 1}】")
            append(thought.content)
            val meta = buildString {
                append(TimeFormatter.full(thought.createdAt))
                if (!thought.locationName.isNullOrBlank()) {
                    append("  ·  ").append(thought.locationName)
                } else if (thought.latitude != null && thought.longitude != null) {
                    append("  ·  ").append(String.format("%.4f,%.4f", thought.latitude, thought.longitude))
                }
            }
            append("\n（").append(meta).append("）")
        }
    }

    suspend fun exportText(): String = withContext(Dispatchers.IO) {
        ThoughtTextIo.serialize(db.list().sortedBy { it.createdAt })
    }

    fun importText(text: String) {
        val items = ThoughtTextIo.parse(text)
        viewModelScope.launch(Dispatchers.IO) {
            for (item in items) db.insert(item)
            val current = db.list(_query.value)
            _thoughts.value = current
        }
        _message.value = "已导入 ${items.size} 条想法"
    }

    suspend fun writeExport(uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
        try {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(text.toByteArray(Charsets.UTF_8))
            } ?: return@withContext false
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun readImport(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes().toString(Charsets.UTF_8)
            }
        } catch (_: Exception) {
            null
        }
    }
}
