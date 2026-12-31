# Fork 发布维护说明

本 Fork 的仓库、下载页和应用更新源统一为 `Nygmua/Nekobox-Next`。保留上游许可证、作者声明和历史变更记录，不依赖旧维护者的 Release。

## 安装兼容性

- 保留包名 `shixiaoheia.nekobox.next`，调试包为 `shixiaoheia.nekobox.next.debug`。
- 本 Fork 使用新生成的私有正式签名，SHA-256：`bc7b854edb61726954872f5543bc3d9a0e1a0646594d36b9fe0ead4596fac9af`。
- 新签名不能覆盖旧签名 APK，也不能在相同包名下与旧版共存。迁移前先导出备份，卸载旧版，安装本 Fork 后导入；卸载会删除旧应用数据。
- 后续发布必须持续使用同一密钥。丢失密钥将失去覆盖更新能力，请离线安全备份密钥及密码。
- 仓库原有 `release.keystore` 属于上游遗留文件，不是本 Fork 的正式密钥。新的 distribution 构建只使用 `NEKOBOX_SIGNING_*` 指定的仓库外密钥，自动测试使用 Android 调试签名。

## 一次性配置 GitHub Secrets

新密钥保存在生成它的电脑的用户主目录下：`.android-signing/Nygmua-Nekobox-Next/`，目录已限制为当前 Windows 用户访问。

- `release.p12`：PKCS12 私有密钥库，别名 `key0`，密钥库和私钥使用同一密码。
- `release-pkcs12.der`：公开证书。
- 前期生成的 `release.jks` / `release.der` 已弃用，不用于后续发布。
- `github-secrets.json`：以下四项 Secret 的本机副本，含私密信息，不能提交、发到聊天或作为构建产物上传。

由仓库管理员进入 **Settings → Secrets and variables → Actions → New repository secret**，逐项添加：

| Secret | 内容 |
|---|---|
| `APK_SIGNING_STORE_BASE64` | `release.p12` 的 Base64 |
| `NEKOBOX_SIGNING_STORE_PASSWORD` | 密钥库密码 |
| `NEKOBOX_SIGNING_KEY_ALIAS` | `key0` |
| `NEKOBOX_SIGNING_KEY_PASSWORD` | 私钥密码 |

这些值已经保存在本机 `github-secrets.json`，无需重新生成。Fork 不会自动继承上游 Secrets。SSH 推送凭据与 GitHub API Token 是两种独立授权；SSH 可推送不代表当前 `gh` Token 可以配置 Secrets。

## 自动测试

`.github/workflows/preview.yml`（Test Build）：

- `main` 推送、目标为 `main` 的 PR、手动触发。
- 运行 Go 核心测试、Android `testOssDebugUnitTest`，产出四架构 OSS Debug APK。
- 不需要私有签名或 `LOCAL_PROPERTIES` Secret；PR 不获得正式签名。
- Debug APK 仅供测试，不是稳定更新渠道，不承诺跨 CI 运行覆盖安装。

## 手动正式构建和发布

`.github/workflows/release.yml`（Release Build）：

1. 在 `nb4a.properties` 更新 `VERSION_NAME` 和 `VERSION_CODE`；实际 Android versionCode 为后者乘以 5，必须高于历史正式版。签名不变时不要更换指纹。
2. 在 Actions 选择 **Release Build → Run workflow**，选择要发布的分支，`tag` 必须为 `v` 加 `VERSION_NAME`（例如 `v1.6.0`）。
3. `publish=false`（默认）只构建、测试、验证并上传 APK artifact，不创建 Release。
4. 确认要公开发布时才选择 `publish=true`。工作流检查标签未被占用，校验四架构、包名、证书、版本及非调试标记，生成 `release-manifest.json`，然后创建草稿并转为正式最新 Release。
5. 首次无正式 Release 时允许发布；后续必须与上一正式版签名及包名一致，且 versionCode 递增。API 异常不会被当作首发跳过。

正式签名缺失时在编译内核之前报错，不回退到仓库密钥或调试签名。Play Bundle CI 已移除。

## 验证范围

本地可运行不依赖 Android SDK 的发布校验脚本测试：

```powershell
python -m unittest discover -s buildScript -p "test_*.py"
```

完整 APK 和 Go 构建由上述 CI 验证；修改工作流文件并不代表已经成功运行。GitHub Fork 首次使用时可能需要在 Actions 页面手动启用工作流。
