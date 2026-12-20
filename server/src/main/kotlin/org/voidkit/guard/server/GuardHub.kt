package org.voidkit.guard.server

import org.voidkit.guard.common.ClientReport
import org.voidkit.guard.common.DeepScanResult
import org.voidkit.guard.platform.GChannel
import org.voidkit.guard.platform.GPlayer
import org.voidkit.guard.platform.GServer
import org.voidkit.guard.GuardBootstrap

/**
 * guard 模块基类：持有共享 [GuardHub]。
 *
 * 四大模块都继承它，装配时由 `GuardBootstrap` 统一注入 hub ——
 * 模块自己不去单例里找依赖，保持可测试、可拆装。
 *
 * hub 的装配发生在 [onServerAboutToStart]（每个模块都会调，幂等）：
 * 这是套件铁律规定的「插件读配置的正确时机」，也保证任何模块的
 * 后续回调拿到 hub 时，数据库/密钥/白名单都已就绪。
 */
abstract class GuardFeature : org.voidkit.core.api.Feature() {
    lateinit var hub: GuardHub

    final override fun onServerAboutToStart(server: net.minecraft.server.MinecraftServer) {
        hub = GuardBootstrap.assembleHub(server)
        onStart(server)
    }

    /** 子类的启动钩子（hub 已就绪）。 */
    protected open fun onStart(server: net.minecraft.server.MinecraftServer) {}
}

/**
 * guard 服务端共享上下文。
 *
 * 四大模块（完整性/封禁/截屏/审计）之间不互相 import，全靠这一个 hub 中转 ——
 * 和套件「跨模块走 CoreServices」是同一条纪律：任意一个模块拆出去都能单独跑。
 *
 * 装配顺序（GuardBootstrap.assembleHub，ServerAboutToStart 阶段）：
 * ```
 * config.load() → db.open() → keys.load() → whitelist.load()
 *   → new BanFeature/ScreenshotFeature/AuditFeature/IntegrityFeature（挂进 hub）
 *   → channel.onClientMessage = { 切主线程 → sessions.onMessage }
 * ```
 */
class GuardHub {

    lateinit var server: GServer
    lateinit var channel: GChannel
    lateinit var db: GuardDb
    lateinit var config: GuardConfig
    lateinit var keys: ServerKeyPair
    lateinit var whitelist: WhitelistStore

    /** 四大模块。sessions 持有对 screenshots/bans 的引用（失败处置用）。 */
    lateinit var sessions: GuardSessions
    lateinit var bans: BanFeature
    lateinit var screenshots: ScreenshotFeature
    lateinit var deep: DeepScanFeature
    lateinit var xrayStats: XrayStatisticsFeature
    lateinit var combat: CombatFeature

    @Volatile
    var started: Boolean = false

    fun logInfo(message: String) = server.logInfo(message)

    fun logWarn(message: String) = server.logWarn(message)

    /** 记一条审计（入队即走，不阻塞调用方）。 */
    fun audit(
        type: String,
        actor: String = "",
        target: String = "",
        ip: String = "",
        detail: Map<String, Any?> = emptyMap(),
    ) {
        if (!started) return
        if (!db.offerAudit(GuardAudit.row(type, actor, target, ip, detail))) {
            logWarn("guard: 审计队列已满 type=$type actor=$actor target=$target result=${detail["result"]} count=${detail["count"]} code=${detail["code"]}")
        }
    }

    fun changeWhitelist(action: String, actor: String, target: String, change: () -> Int): Int {
        val result = runCatching(change)
        val count = result.getOrDefault(0)
        val status = when {
            result.isFailure -> "failed"
            count == 0 -> "unchanged"
            else -> "changed"
        }
        audit("whitelist_$action", actor, target, detail = mapOf(
            "count" to count, "result" to status, "error" to result.exceptionOrNull()?.javaClass?.simpleName))
        if (result.isFailure) {
            logWarn("guard: 白名单 $action 失败，检查条目格式、容量和文件权限 ($actor)")
            return -1
        }
        return count
    }

    /** 握手通过：落身份档案 → 审计 → 撞库检查（封禁可能在 auth 之后才生效）。 */
    fun onVerified(s: GuardSessions.Session) {
        val report: ClientReport = s.report ?: return
        val fp = report.fingerprint
        db.recordIdentity(
            uuid = s.player.uuid,
            name = s.player.name,
            ip = s.player.ip,
            machine = fp?.machine ?: "",
        )
        audit(
            "guard_pass", actor = s.player.name, target = s.player.uuid, ip = s.player.ip,
            detail = mapOf(
                "mods" to report.mods.size,
                "machine" to (fp?.machine?.take(12) ?: ""),

            ),
        )
    }
}
