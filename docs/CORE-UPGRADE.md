# 2.0.0 Mihomo / Android 适配记录

## 固定版本与参考资料

- Mihomo 从 `v1.19.34` 更新为 `v1.19.37-0.20261230162119-c37e1a33471f`，固定完整提交 `c37e1a33471fcdb5b59bf23dad17e30edb610e79`，不跟随浮动 Alpha。
- 已阅读 [v1.19.35 Release Notes](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.35)、[v1.19.36 Release Notes](https://github.com/MetaCubeX/mihomo/releases/tag/v1.19.36) 及 [升级区间提交差异](https://github.com/MetaCubeX/mihomo/compare/v1.19.34...c37e1a33471fcdb5b59bf23dad17e30edb610e79)。
- Sub-Store 参考提交：`ab7afad4a56eea0bcdb3f5f09058a8147254662d`，主要查看 `backend/src/core/proxy-utils/parsers/index.js` 的 `Clash_All` 和 `producers/clashmeta.js`。它接受 Clash `type: tsubasa`，并非独立的 Tsubasa URI parser。本项目独立实现格式兼容，不引入或复制 AGPL 服务端代码。

## Tsubasa

- Mihomo 内置独立 Streams 实现，基于 Tsubasa v313.34，选择性纳入至 v313.71 的更新，不等于完整的 v313.71。
- 支持原生 UDP 路径上的 TCP Streams / UDP flows；上游服务端必须启用 `-streams`。
- `tsubasa://` 导入按 Mihomo converter 的含义映射：用户信息为密码；`obfs=tls` 为 `obfs: true`，不是普通 TLS 出站；`look=quic` 与 `hello=browser` 按上游组合处理。
- `ip` 是独立 tsubasa-tun 的本地 TUN 地址，不覆盖 Android VpnService 自己的地址；`transport=udp` 不表示再创建一个 VPN。
- 不支持的传输或参数拒绝导入，不静默改为另一种协议。高级 `also` 地址最终仍需内核校验。
- Clash YAML、单个 Clash JSON、`{"proxies":[...]}` JSON 可保留高级字段。基础编辑页支持服务器、端口、密码、UDP、MTU；其他字段保留在原始配置中。
- 暂不新增有损的 Tsubasa URI 导出；配置分享沿用项目已有机制。

## 上游变化与 Android 的关系

| 上游变化 | 本项目处理 |
|---|---|
| Tsubasa outbound 新增 | 放行桥接类型，接入分享链接、Clash 导入与新建/编辑入口 |
| Sudoku v2；padding-min/max 被 padding-rate 替代 | 编辑页改用 0–1 填充比例，增加 server-key，保存时移除无效的旧填充字段；旧比例没有保证等价的换算，不臆造映射 |
| Sudoku v2 的 httpmask、udp-mode、conns 等 | Clash 原字段保留；v2 不导出为会丢参数的旧分享链接；未声明完整 v2 UI 支持 |
| Android/Wi-Fi 切换 DNS ResetConnection 修复 | 本项目使用 sing-box DNSRouter，不直接创建 Mihomo DNS 客户端；保留现有 resolver 桥接，不复制无关 DNS 重置逻辑 |
| Tailscale UDP 需要有效 rAddrPort | 现有 singBoxDialer 已接收并转发目标地址；桥接测试验证编译接口兼容 |
| Tsubasa 多路径 UDP socket | 上游通过 option.NewDialer 和 DialPath 建 socket，复用桥接 C.Dialer；Android socket protect 继续通过既有 sing-box 与 DefaultSocketHook，不使用裸系统拨号替换 |
| Android WASM、Mieru 及 QUIC 依赖更新 | 纳入依赖解析；Android 四 ABI/JNI 仍需 CI 实际构建验证 |
| Naive、GOST WebSocket、Snell userkey 等新增 | 不因更新依赖就宣称 Android 已有完整 UI 支持；现有字段保留，专项支持另行验证 |

## 验证状态

- Windows 上 Mihomo 桥接包全部现有测试通过，包括新增 Tsubasa 配置构建/校验。
- 新增 Android 单元测试覆盖 Tsubasa URI、IPv6/转义、参数拒绝、Clash/JSON 字段保留和编辑。
- 已构建 Android arm64 AAR 和 OSS Debug APK；Android 单元测试 53 项通过，无失败。已在 Samsung SM-A325F（Android 13、arm64）安装启动。其他 ABI 未本地验证；Kotlin LSP 不可用，不影响本次实际 Gradle 构建结果。
- Tsubasa 在更换 Wi-Fi 后 URL Test 通过；原网络超时原因未确定，不能据此宣称所有网络环境正常。
- 独立 Sudoku 服务端使用相同 Mihomo 提交，v1/v2 分享链接导入及 URL Test 均通过。v2 VPN 实测服务端收到网页 TCP 请求，但页面未完成加载，并出现 UDP 目标地址无效警告；根因尚未确定，未修复，不能宣称完整 VPN/UDP 验证通过。
- 初次手动构建 AAR 漏传 sing-box 版本注入参数，关于页显示 unknown；已按 `libcore/build.sh` 中已有参数重建安装，实机确认显示 `sing-box: v1.14.4`。此项不是内核缺失，也没有为此修改源码。
- 测试服务使用独立凭据并设置运行时限；真实节点地址、认证信息和私有测试配置不写进仓库、测试或文档。
- Alpha 可能有兼容性回归。发布前需验证 Android VPN 下 TCP/UDP、域名解析、网络切换、停止重连及四架构构建。
