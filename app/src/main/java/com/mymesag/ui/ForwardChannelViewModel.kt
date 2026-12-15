package com.mymesag.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mymesag.MyMesagApp
import com.mymesag.forward.ForwardChannelConfig
import com.mymesag.forward.ForwardPresets
import com.mymesag.forward.ForwardPreset
import com.mymesag.forward.ForwardRecord
import com.mymesag.model.AppFilterConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ForwardChannelViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MyMesagApp
    private val store = app.forwardConfigStore

    data class Edit(
        val preset: ForwardPreset,
        val config: ForwardChannelConfig,
        val secrets: Map<String, String>,
        val busy: Boolean = false,
        val message: String? = null,
        val testResult: ForwardRecord? = null,
        val todayCount: Int = 0
    )

    private val _edit = MutableStateFlow<Edit?>(null)
    val edit: StateFlow<Edit?> = _edit

    private val installed: List<AppFilterConfig> = app.appFilterRepository.installedApps()
    private val query = MutableStateFlow("")
    val searchQuery: StateFlow<String> = query

    val appList: StateFlow<List<AppFilterConfig>> = query.map { q ->
        val t = q.trim()
        if (t.isEmpty()) installed
        else installed.filter { it.appName.contains(t, true) || it.pkg.contains(t, true) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, installed)

    fun setQuery(q: String) {
        query.value = q
    }

    fun load(id: String) {
        val preset = ForwardPresets.byId(id) ?: return
        viewModelScope.launch {
            val cfg = store.channel(id) ?: ForwardChannelConfig(id = id)
            val options = preset.options.associate { o ->
                o.key to (cfg.options[o.key] ?: o.default)
            }
            _edit.value = Edit(
                preset = preset,
                config = cfg.copy(options = options),
                secrets = store.secrets(id),
                todayCount = store.todayCount(id)
            )
        }
    }

    private fun update(transform: (Edit) -> Edit) {
        _edit.value = _edit.value?.let(transform)
    }

    fun setSecret(key: String, value: String) = update {
        it.copy(secrets = it.secrets + (key to value), message = null)
    }

    fun setOption(key: String, value: String) = update {
        it.copy(config = it.config.copy(options = it.config.options + (key to value)), message = null)
    }

    fun setMergeSeconds(seconds: Int) = update {
        it.copy(config = it.config.copy(mergeSeconds = seconds))
    }

    fun setDailyLimit(limit: Int) = update {
        it.copy(config = it.config.copy(dailyLimit = limit.coerceAtLeast(0)))
    }

    fun setEnabled(enabled: Boolean) = update {
        it.copy(config = it.config.copy(enabled = enabled))
    }

    fun setIncludeVerification(enabled: Boolean) = update {
        it.copy(config = it.config.copy(includeVerification = enabled))
    }

    /** 跟随全局 = 不再按渠道过滤（全局应用选择已挡过一道）；单独选择 = 只发勾选的应用。 */
    fun setFollowGlobal(follow: Boolean) = update {
        it.copy(config = it.config.copy(followGlobalApps = follow))
    }

    /** 三个快捷操作都只作用于当前列表，搜索时即搜索结果。 */
    fun selectAllApps() = update {
        it.copy(config = it.config.copy(apps = appList.value.map { a -> a.pkg }.toSet()))
    }

    fun invertApps() = update {
        val all = appList.value.map { a -> a.pkg }.toSet()
        it.copy(config = it.config.copy(apps = all - it.config.apps))
    }

    fun clearApps() = update { it.copy(config = it.config.copy(apps = emptySet())) }

    fun toggleApp(pkg: String, checked: Boolean) = update {
        val cur = it.config.apps
        val next = if (checked) cur + pkg else cur - pkg
        it.copy(config = it.config.copy(apps = next))
    }

    fun clearMessage() = update { it.copy(message = null, testResult = null) }

    /** 凭据先加密落盘，失败则整体不保存并提示（绝不声称已保存）。 */
    private suspend fun persist(e: Edit): Boolean {
        val missing = e.preset.secrets.filter { it.required && e.secrets[it.key].isNullOrBlank() }
        if (missing.isNotEmpty()) {
            update { it.copy(message = "请填写：${missing.joinToString("、") { s -> s.label }}") }
            return false
        }
        return try {
            // Keystore 加密同步阻塞，而 viewModelScope 在主线程，这里必须自己切 IO
            withContext(Dispatchers.IO) {
                store.saveSecrets(e.config.id, e.secrets.filterValues { v -> v.isNotBlank() })
                store.saveChannel(e.config)
            }
            true
        } catch (ex: Exception) {
            update {
                it.copy(message = "本机安全存储不可用，凭据未保存，请检查系统密钥库后重试")
            }
            false
        }
    }

    fun save() {
        val e = _edit.value ?: return
        viewModelScope.launch {
            update { it.copy(busy = true) }
            val ok = persist(e)
            val count = store.todayCount(e.config.id)
            update {
                it.copy(
                    busy = false,
                    message = if (ok) "已保存" else it.message,
                    todayCount = count
                )
            }
        }
    }

    fun test() {
        val e = _edit.value ?: return
        viewModelScope.launch {
            update { it.copy(busy = true, testResult = null) }
            if (!persist(e)) {
                update { it.copy(busy = false) }
                return@launch
            }
            val result = app.forwardDispatcher.testSend(e.config.id)
            val count = store.todayCount(e.config.id)
            update { it.copy(busy = false, testResult = result, todayCount = count) }
        }
    }
}