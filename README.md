# Voidkit Guard · 反作弊

面向 Forge 1.20.1、NeoForge 1.21.1 和 Forge 1.21.1 的客户端校验与服内管理组件。检测结果用于人工核查，客户端报告可能不完整，不能仅凭一项提示认定作弊。

[下载 0.1.0-beta.2](https://github.com/KokuuWork/voidkit-guard-oss/releases/tag/0.1.0-beta.2) · [主项目](https://github.com/KokuuWork/voidkit) · [报告问题](https://github.com/KokuuWork/voidkit-guard-oss/issues)

## 安装前先告知玩家

公开说明服务器启用哪些检查、检查范围、谁可查阅、存放位置、保存期限和申诉渠道。取得授权后再启用涉及个人信息的操作。限制管理权限，定期清理留存资料，禁止公开上传机器标识、玩家截图和原始报告。

| 安装位置 | 必需文件 |
|---|---|
| 服务端 `mods/` | 同版本、同加载器的 `voidkit_core` 与 `voidkit_guard` |
| 玩家客户端 `mods/` | 对应的 `voidkit_guard_client` |

请按 Minecraft 版本和加载器选择客户端与服务端包。Forge 1.20.1 使用 Guard 0.1.0-beta.2 时，服务端将 `voidkit/guard/config.json` 里的 `enabled` 改为 `false` 并执行 `/guard reload` 后，新连接可以不装 Guard 客户端。启用校验后需要匹配的客户端。其他模组的要求仍然有效。

使用主套件内置权限时，请升级到 0.1.0-beta.6 并检查管理员组的通配授权。查询截图记录使用 `/greports <玩家> [页码]`，需要 `voidkit.guard.screen`。封禁可能生成多条身份记录，`/gunban <编号>` 每次解除一条，请用 `/gbanlist` 核实剩余记录。

## 从旧版升级

停服并备份原模组、世界、整个 `voidkit/`、密钥及数据库附属文件。先在副本上替换两个 Guard 包，保留原路径，核对历史封禁、白名单、密钥和测试身份，检查正常进服、退出和重启。不要用新生成的空库覆盖旧库。新环境生成并保存随机盐。旧环境沿用原有值，包含历史空盐，避免已有标识无法匹配。

## 管理员操作

- 用 `/guard status` 核对状态，`/guard reload` 重读支持重载的配置。配置在 `voidkit/guard/config.json`。默认完整性模式为 `smart`。上线前先用管理员维护的干净整合包检查模式与版本。
- 哈希白名单用 `/guard whitelist list` 和 `/guard whitelist pending` 查看。自动学习只建立待审记录。对照可信整合包核实后，用 `/guard whitelist approve <modId>` 批准。不要把未知客户端当成信任来源。批准、移除和重载会留下审计记录。
- 连接异常、超时和完整性不匹配可能导致拒绝或断开，请核对版本和日志后再决定处罚。多服联防使用 `/guard fence export` 与 `/guard fence import` 手工交换，仅接受可信管理员提供的数据。没有后台自动传播封禁的承诺。

## 检查范围与限制

- 登录与复检、设备标识、深度扫描和截图是不同的功能。检查 `collectMachine`、`noticeEnabled`、`screenshotEnabled` 等设置。仅关闭某一项不能关闭全部收集。
- `deepScanGameOnly` 默认开启。管理员手动深度检查默认仅请求游戏目录及指定子目录的直接条目元数据。旧服务端或不同配置可能请求系统信息。请先确认客户端与服务端版本及告知内容。
- 截图只保留已验证会话的管理员手动操作。失败连拍、随机截图和复检自动截图停用。新版从游戏渲染目标取图，聊天、游戏菜单和游戏内叠加内容仍可能出现。旧客户端可能截到覆盖窗口。
- 服务端记录操作结果。请求失败时先检查会话状态、客户端版本、权限和冷却。排障时提供脱敏后的时间、版本和日志片段。维护交流群 498700382。
