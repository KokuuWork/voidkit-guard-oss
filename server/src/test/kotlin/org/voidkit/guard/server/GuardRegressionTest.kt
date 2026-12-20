package org.voidkit.guard.server

import java.nio.file.Files
import org.voidkit.guard.common.*

/** 离线回归测试，无需启动客户端。 */
class GuardRegressionTest {
    @org.junit.jupiter.api.Test fun whitelistAndAudit() {
        val dir = Files.createTempDirectory("guard-regression")
        val file = dir.resolve("whitelist.json")
        val store = WhitelistStore(file)
        val mod = ModEntry("demo", "1", "demo.jar", 1L, "a".repeat(64))
        fun report(vararg mods: ModEntry) = ClientReport(1, "", "", "", "", "",
            mods.toList(), null, emptyList(), SelfIntegrity(true, "", "", ""))
        try {
            store.load()
            check(!store.match(report()).clean())
            check(store.learn(report(mod, mod)) == 1)
            check(store.pendingCount() == 1 && !store.match(report(mod)).clean())
            check(store.learn(report(mod)) == 0)
            check(store.approve("demo") == 1)
            store.load()
            check(store.match(report(mod)).clean())
            val other = mod.copy(id = "other", sha256 = "b".repeat(64))
            check(store.learn(report(mod, other)) == 1)
            check(store.match(report(mod)).clean())
            check(!store.match(report(mod, other)).clean())
            check(store.approveAll() == 1)
            check(!store.match(report(mod)).clean())
            check(store.remove("other") == 1)
            check(runCatching { store.learn(report(mod.copy(sha256 = null))) }.isFailure)
            Files.writeString(file, "{")
            check(runCatching { store.load() }.isFailure && store.match(report(mod)).clean())
            Files.delete(file)
            Files.createDirectory(file)
            check(runCatching { store.remove("demo") }.isFailure && store.match(report(mod)).clean())
            val salt = GuardPolicy.salt("", false)
            check(salt.length >= 32 && salt != GuardPolicy.salt("", false))
            check(GuardPolicy.salt("", true) == "" && GuardPolicy.salt(salt, true) == salt)
            check(GuardPolicy.salt("legacy", false) == "legacy")
            for (code in listOf("no_agent", "whitelist_pending", "whitelist_mismatch", "verification_error",
                "proto_mismatch", "keepalive_timeout", "whitelist_empty", "whitelist_error")) check(!GuardPolicy.allowBan(code))
            check(GuardPolicy.validExpiry(0, 20) && GuardPolicy.validExpiry(21, 20))
            check(!GuardPolicy.validExpiry(20, 20) && !GuardPolicy.validExpiry(-1, 20))
            val cfg = GuardConfig()
            cfg.screenshotAutoOnFail = true
            cfg.hashlockRequireReview = false
            cfg.normalize()
            check(!cfg.screenshotAutoOnFail && !cfg.screenshotSpotCheck && !cfg.screenshotBurstOnFail)
            check(cfg.hashlockRequireReview && cfg.deepScanGameOnly && cfg.noticeEnabled)
            println("GuardRegressionTest OK")
        } finally {
            Files.deleteIfExists(file)
            Files.deleteIfExists(dir)
        }
    }
}
