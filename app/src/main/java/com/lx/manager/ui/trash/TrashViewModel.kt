package com.lx.manager.ui.trash

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lx.manager.core.storage.StorageRepository
import com.lx.manager.core.storage.TrashItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lx.manager.core.i18n.tr
import com.lx.manager.core.i18n.trF

data class TrashUiState(
    val items: List<TrashItem> = emptyList(),
    val loading: Boolean = true,
    val busy: String? = null,
    val message: String? = null,
)

class TrashViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = StorageRepository(application.applicationContext)
    private val _state = MutableStateFlow(TrashUiState())
    val state: StateFlow<TrashUiState> = _state.asStateFlow()

    fun load() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { repo.listTrash() } }
                .onSuccess { items ->
                    _state.update { it.copy(items = items, loading = false) }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(items = emptyList(), loading = false, message = trF("读取回收站失败：%1\$s", err.message  ?: "未知错误"))
                    }
                }
        }
    }

    fun restore(item: TrashItem) {
        runBusy(trF("正在还原「%1\$s」", item.name)) {
            val ok = repo.restoreTrash(item)
            if (!ok) throw IllegalStateException(tr("原位置已不存在或无法写入，未能还原"))
            trF("已还原「%1\$s」", item.name)
        }
    }

    fun deleteForever(item: TrashItem) {
        runBusy(trF("正在永久删除「%1\$s」", item.name)) {
            repo.deleteTrashForever(item.id)
            trF("已永久删除「%1\$s」", item.name)
        }
    }

    fun clearAll() {
        runBusy(tr("正在清空回收站")) {
            repo.clearTrash()
            tr("回收站已清空")
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun runBusy(title: String, block: suspend () -> String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = title, message = null) }
            try {
                val done = block()
                _state.update { it.copy(busy = null, message = done) }
            } catch (c: CancellationException) {
                _state.update { it.copy(busy = null) }
                throw c
            } catch (t: Throwable) {
                _state.update { it.copy(busy = null, message = t.message ?: tr("操作失败")) }
            } finally {
                load()
            }
        }
    }
}
