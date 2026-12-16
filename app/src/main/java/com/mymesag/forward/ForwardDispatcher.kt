package com.mymesag.forward

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * 转发调度：采集旁路 → 合并去抖 → 令牌桶限流 → 投递 → 退避重试 → 发送记录。
 *
 * 与 MQTT 同步链路完全隔离：不读连接状态、失败不影响发布，MQTT 断线时照常转发。
 * 只处理本机采集的通知；对端重建的通知在采集入口就被防回环标记挡掉，不会到这里。
 */
class ForwardDispatcher(
    private val store: ForwardConfigStore,
    /** 只取用户自填的转发标签这一个配置值，不读连接状态，也不读同步标签。 */
    private val deviceTagFlow: Flow<String?>
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val pending = HashMap<String, ArrayDeque<ForwardPayload>>()
    private val jobs = HashMap<String, Job>()
    private val channelMutex = ConcurrentHashMap<String, Mutex>()
    private val recentSends = ConcurrentHashMap<String, ArrayDeque<Long>>()
    private val globalSlots = Semaphore(2)

    @Volatile
    private var configs: List<ForwardChannelConfig> = emptyList()

    @Volatile
    private var deviceTag: String = ""

    private val _dropped = MutableStateFlow(0)
    val dropped: StateFlow<Int> = _dropped

    fun start() {
        scope.launch {
            store.channels.collect { configs = it }
        }
        scope.launch {
            deviceTagFlow.collect { deviceTag = it.orEmpty() }
        }
    }

    /** 采集入口先用它挡掉「没开任何转发渠道」的情况，避免白付 appLabel 的 PackageManager IPC。 */
    fun hasActiveChannels(): Boolean = configs.any { it.enabled }

    /** 采集入口调用：不阻塞、不抛异常，任何失败都不得影响通知同步。 */
    fun submit(p: ForwardPayload) {
        try {
            val snapshot = configs
            if (snapshot.isEmpty()) return
            for (cfg in snapshot) {
                if (!cfg.enabled) continue
                if (!cfg.useGlobalApps && p.pkg !in cfg.apps) continue
                if (p.isVerification && !cfg.includeVerification) continue
                if (ForwardPresets.byId(cfg.id) == null) continue
                enqueue(cfg.id, cfg.mergeSeconds, p)
            }
        } catch (e: Exception) {
            Log.w(TAG, "submit error: ${e.javaClass.simpleName}")
        }
    }

    private fun enqueue(channelId: String, mergeSeconds: Int, p: ForwardPayload) {
        val key = "$channelId|${p.pkg}"
        synchronized(lock) {
            while (totalPending() >= MAX_PENDING) {
                if (!dropOldest()) break
                _dropped.value = _dropped.value + 1
            }
            pending.getOrPut(key) { ArrayDeque() }.addLast(p)
            jobs.remove(key)?.cancel()
            if (mergeSeconds <= 0) {
                val list = pending.remove(key)?.toList().orEmpty()
                if (list.isNotEmpty()) scope.launch { dispatch(channelId, list) }
            } else {
                jobs[key] = scope.launch {
                    delay(mergeSeconds * 1000L)
                    val list = synchronized(lock) {
                        jobs.remove(key)
                        pending.remove(key)?.toList()
                    }
                    if (!list.isNullOrEmpty()) dispatch(channelId, list)
                }
            }
        }
    }

    private fun totalPending(): Int = pending.values.sumOf { it.size }

    private fun dropOldest(): Boolean {
        val oldestKey = pending.entries
            .filter { it.value.isNotEmpty() }
            .minByOrNull { it.value.first().ts }
            ?.key ?: return false
        val q = pending[oldestKey] ?: return false
        q.removeFirst()
        if (q.isEmpty()) {
            jobs.remove(oldestKey)?.cancel()
            pending.remove(oldestKey)
        }
        return true
    }

    private suspend fun dispatch(channelId: String, list: List<ForwardPayload>) {
        val cfg = configs.firstOrNull { it.id == channelId } ?: return
        if (!cfg.enabled) return
        val payload = mergePayloads(list)
        if (!cfg.useGlobalApps && payload.pkg !in cfg.apps) return
        if (payload.isVerification && !cfg.includeVerification) return
        val record = deliver(cfg, payload, MAX_ATTEMPTS)
        store.addRecord(record)
        logResult(record)
    }

    /** 详情页「发送测试消息」：立即投递一次，不合并、不重试。 */
    suspend fun testSend(channelId: String): ForwardRecord {
        val cfg = store.channel(channelId) ?: ForwardChannelConfig(id = channelId)
        val preset = ForwardPresets.byId(channelId)
        val payload = ForwardPayload(
            stableKey = "test",
            pkg = "com.mymesag",
            appName = "MyMesag",
            title = "转发测试",
            text = "这是一条测试消息，收到即表示「${preset?.title ?: channelId}」配置可用。",
            contact = "",
            ts = System.currentTimeMillis(),
            isVerification = false,
            deviceTag = deviceTag
        )
        val record = deliver(cfg, payload, 1)
        store.addRecord(record)
        logResult(record)
        return record
    }

    /**
     * 唯一的投递出口，自己负责切到 IO：调用方可能在主线程（详情页与首页的测试按钮
     * 走 viewModelScope），而这里既有阻塞网络也有 Keystore 解密。
     */
    private suspend fun deliver(
        cfg: ForwardChannelConfig,
        payload: ForwardPayload,
        maxAttempts: Int
    ): ForwardRecord = withContext(Dispatchers.IO) {
        val channelId = cfg.id
        val preset = ForwardPresets.byId(channelId) ?: return@withContext ForwardRecord(
            System.currentTimeMillis(), channelId, payload.title, false, "未知渠道", 0
        )
        val secrets = store.secrets(channelId)
        val missing = preset.secrets.filter { it.required && secrets[it.key].isNullOrBlank() }
        if (missing.isNotEmpty()) {
            return@withContext ForwardRecord(
                System.currentTimeMillis(), channelId, payload.title, false,
                "缺少凭据：${missing.joinToString("、") { it.label }}", 0
            )
        }
        if (channelId == "wxpusher" && secrets["uid"].isNullOrBlank() && secrets["topicId"].isNullOrBlank()) {
            return@withContext ForwardRecord(
                System.currentTimeMillis(), channelId, payload.title, false,
                "UID 与主题 ID 至少填一个", 0
            )
        }

        val mutex = channelMutex.getOrPut(channelId) { Mutex() }
        mutex.withLock {
            globalSlots.withPermit {
                var attempt = 0
                var detail = "未发送"
                while (attempt < maxAttempts) {
                    attempt++
                    if (cfg.dailyLimit > 0 && store.todayCount(channelId) >= cfg.dailyLimit) {
                        return@withPermit ForwardRecord(
                            System.currentTimeMillis(), channelId, payload.title, false,
                            "已达今日上限 ${cfg.dailyLimit} 条", attempt
                        )
                    }
                    throttle(channelId, preset.perMinute)
                    val raw = try {
                        val direct = preset.sendDirect
                        val build = preset.build
                        when {
                            direct != null -> direct(payload, secrets, cfg.options)
                            build != null -> WebhookSender.send(build(payload, secrets, cfg.options))
                            else -> RawResponse(0, "", "渠道未实现投递方式", false)
                        }
                    } catch (e: Exception) {
                        return@withPermit ForwardRecord(
                            System.currentTimeMillis(), channelId, payload.title, false,
                            "构造请求失败：${e.javaClass.simpleName}", attempt
                        )
                    }
                    val ok = raw.error == null && preset.ok(raw.httpCode, raw.body)
                    detail = WebhookSender.redact(
                        raw.error ?: raw.body.ifBlank { "HTTP ${raw.httpCode}" },
                        secrets.values
                    )
                    if (ok) {
                        store.bumpToday(channelId)
                        // 成功也要留响应体：自定义渠道只按 HTTP 状态判定，200 里可能藏着业务错误
                        val suffix = if (raw.body.isBlank()) "" else " · $detail"
                        return@withPermit ForwardRecord(
                            System.currentTimeMillis(), channelId, payload.title, true,
                            "${raw.protocol} ${raw.httpCode}$suffix", attempt
                        )
                    }
                    // 业务码错误（token 失效等）是永久性的，重试只会白耗额度
                    if (!raw.retryable || attempt >= maxAttempts) break
                    delay(BACKOFF_MS[attempt - 1])
                }
                ForwardRecord(System.currentTimeMillis(), channelId, payload.title, false, detail, attempt)
            }
        }
    }

    /** 令牌桶：同渠道串行 + 每分钟条数上限（钉钉 20/min 超限会被封 10 分钟）。 */
    private suspend fun throttle(channelId: String, perMinute: Int) {
        if (perMinute <= 0) return
        val q = recentSends.getOrPut(channelId) { ArrayDeque() }
        while (true) {
            val wait: Long
            synchronized(q) {
                val now = SystemClock.elapsedRealtime()
                while (q.isNotEmpty() && now - q.first() >= 60_000L) q.removeFirst()
                if (q.size < perMinute) {
                    q.addLast(now)
                    return
                }
                wait = 60_000L - (now - q.first()) + 50L
            }
            delay(wait.coerceAtLeast(50L))
        }
    }

    private fun logResult(r: ForwardRecord) {
        // 标题/正文可能含个人信息，只把渠道与结果写进 logcat，详情留在发送记录里
        Log.i(TAG, "forward ${r.channelId} ok=${r.ok} attempts=${r.attempts}")
    }

    companion object {
        private const val TAG = "ForwardDispatch"
        private const val MAX_PENDING = 200
        private const val MAX_ATTEMPTS = 3
        private val BACKOFF_MS = longArrayOf(1_000L, 4_000L, 16_000L)
    }
}