# AI 接手说明

这份文档用于下一位维护者或 AI 助手快速接手当前公开仓库。它只记录可以随仓库公开的信息，不包含签名密钥、密码、本地路径日志或真实媒体。

## 当前版本

- App 名称：看了么 / Keepix
- 包名：`com.futureape.kanleme`
- 当前版本：`2.3.5`
- `versionCode`：`61`
- 最低系统：Android 11，`minSdk = 30`
- 目标系统：`targetSdk = 36`

## 当前功能状态

- “照片”“视频”和“我的”各有独立主入口。手机使用底部浮动栏，宽屏横向窗口使用侧栏。
- 照片整理支持年份、月份和自定义日期范围，打开和退出大图时按照片实际比例过渡。
- 视频整理采用会话暂存保留逻辑：下滑默认确认当前视频为保留并进入下一条，上滑可回到上一条重新判定，退出整理时统一提交仍暂存的视频为保留。
- 视频右侧工具组是可上下拖动的整体控件，包含数量 / 撤回、声音、收藏、待删和分享，避免固定遮挡底部信息。
- 回收站已经拆分照片 / 视频，预览页会根据来源场景显示分享、取消收藏、删除或从列表移除等操作。
- 设置中心分为一级菜单和二级页面。“我的 → 高级功能”提供照片筛选、视频筛选和文件夹随机播放。

## 继续维护重点

1. 在真机上复核 Android 13+ 的 `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` 权限和 Android 14+ 的部分媒体访问表现。
2. 在目标设备上复核移动文件夹时的 MediaStore 系统写入授权，覆盖批准和取消两条路径。
3. 大相册场景下继续压测相似照片检测，重点观察指纹缓存复用、候选桶数量、后台任务进度和内存占用。
4. 真机验证照片 / 视频整理页的边缘动作反馈、时间筛选动画、全屏 / 原比例切换和预测式返回是否符合直觉。
5. 发布前检查所有公开文档、Release 草稿和截图是否与实际功能一致。

## 必须遵守

- 不引入账号、会员、VIP、支付、订阅、广告、云同步或远程授权校验。
- 不上传用户照片或视频到服务器。
- 永久删除公共媒体必须走 Android 系统授权流程，不能绕过系统确认。
- 媒体先进入 App 内回收站，再由用户二次确认删除。
- 不提交 `local.properties`、`local-private/`、签名密钥、APK/AAB、`app/build/` 或真实媒体。
- 修改 Room Entity、Dao 或数据库版本时，同步更新 `app/schemas/`。

## 公开文档入口

- `README.md`：项目总览、功能概览、快速开始和 Release 摘要。
- `docs/technical_overview.md`：技术说明、核心流程、数据与隐私边界。
- `docs/architecture.md`：架构分层、页面结构和当前架构要点。
- `docs/build.md`：Debug / Release 构建说明。
- `docs/github_publishing.md`：GitHub 发布前检查清单。
- `docs/release_notes.md`：当前 GitHub Release 草稿。
- `docs/privacy.md`：隐私说明。

## 构建与发布

常用验证命令：

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
.\gradlew.bat :app:assembleRelease --console=plain
```

构建产物和签名流程见[构建说明](build.md)。2026-08 的签名与验收数据见[2.3.4 发布候选验证记录](发布候选验证记录_2026-08-14.md)。
