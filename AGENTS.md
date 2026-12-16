# 「安医教务」项目局部规则

本文件仅作用于 `d:\Documents\codex\ahmu jw app`（GitHub 公开仓库 `https://github.com/haoan33/ahmu-jw-app`，主分支 `master`）。

---

## 1. 网页调试与数据抓取铁律

1. **工具唯一性**：所有网页抓包、接口验证、页面结构查看工作，**一律只允许使用 Chrome DevTools**，**严禁使用内置浏览器和浏览器子代理（browser subagent）**。
2. **手机版教务（`jwwx.ahmu.edu.cn`）调试规范**：
   - 必须先将 Chrome DevTools 切换为手机版 UA（如 iPhone Safari）与手机视口尺寸（如 `390×844`），再访问 `https://x.ahmu.edu.cn/` 走统一身份认证跳入 `http://jwwx.ahmu.edu.cn/app-web/`。
   - `/app-ws/ws/app-service/...` 返回体中的 `business_data` 为 Base64 编码，需解码后解析 JSON。
3. **电脑版教务（`jwgl.ahmu.edu.cn`）调试规范**：
   - 校外通过 `https://webvpn.ahmu.edu.cn/` 登录统一身份认证后访问代理路径下的 `/eams/homeExt.action`，再点击「从教学平台登录 → 统一认证平台登录」进入；校内直接访问 `https://jwgl.ahmu.edu.cn/eams/homeExt.action`。
   - **禁止直接对 `homeExt.action` 外框页面执行“另存为”**，必须直接请求具体业务页面地址（例如 `/eams/myPlan.action`、`/eams/stdExamTable.action` 等）。
   - 已对齐页面入口：**校外考试**位于「我的考试 → 校外考试」，**校历**位于「公共服务 → 查看校历」。

---

## 2. 安全、隐私与只读边界

1. **Public 仓库隐私红线**：本仓库为公开仓库，**严禁提交任何个人账号、学号、姓名、密码、Cookie、`token`、`dynamicSecret`、真实课表/成绩/考试原始报文**。本地抓包统一放在被 `.gitignore` 忽略的 `local-captures/` 目录中；进入单元测试的夹具数据必须彻底脱敏。
2. **人工登录边界**：凡遇到需要输入账号密码与图形验证码的登录页，必须暂停并交由用户在 Chrome 窗口中手动完成；AI 绝不索要、记录或代填用户密码，绝不尝试识别或绕过验证码。
3. **只读测试边界**：所有教务接口与网页调试仅做只读查询与解析验证，**严禁执行选课提交、退课、提交缓考/异动申请等任何会修改个人教务数据的操作**。

---

## 3. 技术架构与编译约束

1. **平台与构建**：
   - 目标系统：**仅支持 Android 13 及以上（`minSdk = 33`）**。
   - 架构与体积：仅编译 **`arm64-v8a`** 64 位架构；Release 构建开启 R8 代码混淆与资源压缩。
   - 核心技术栈：Kotlin + Jetpack Compose + Material 3 + `io.github.kyant0:backdrop`（AndroidLiquidGlass）+ Room + Encrypted DataStore（Android Keystore）+ WorkManager + Jetpack Glance。
2. **云端编译与真机安装流水线**：
   - 仓库已配置 GitHub Actions 云端自动编译流程（`.github/workflows/android-build.yml`），支持按需触发或重要阶段合并后编译产出 APK；日常小改动不强制每次都在云端编过一遍。
   - **真机 `adb` 安装铁律**：如果要使用 `adb` 将安装包安装到真机（如 OPD2508）测试，**必须先在 GitHub 发布一个 Release（附带安装包），再走本地代理（如 `127.0.0.1:7890`）从 Release 中下载安装包，通过 `adb` 安装完成后立即删掉本地安装包**。
3. **代码分层规范**：
   - `core/`：网络客户端、MD5 签名计算、WebVPN 地址编解码、Keystore 加密与凭证管理。
   - `data/`：Room 实体与 DAO、DataStore 配置、双数据源 Repository 与 HTML/JSON 解析器。
   - `domain/`：领域模型、作息时间映射、课表/绩点计算用例。
   - `ui/`：Jetpack Compose 页面、液态玻璃基础组件、Jetpack Glance 桌面小组件、Android 16+ 实况通知。
   - 严格先完成数据层与脱敏单元测试，再接入 UI；UI 层不直接发起网络请求或解析 HTML/JSON。

---

## 4. 视觉与交互规范（已对齐）

1. **极简纯白现代风**：纯白画布、细灰分割线、清晰深灰/纯黑文字层级，深色模式为纯黑/深灰，**绝不使用“安医绿/黄”**。
2. **应用图标**：简约扁平化纯色几何线面 Vector Drawable 自适应图标，白底深灰/纯黑线条，不加厚重渐变。
3. **液态玻璃策略**：仅在底栏、悬浮周次条、课程详情弹窗、悬浮操作区等克制使用 `io.github.kyant0:backdrop`；默认全开，设置页提供**「全开 / 适中 / 关闭」三档开关**，系统开启省电模式时自动降级为纯白卡片。
4. **刷新与同步体验**：
   - 每次启动 App 时静默触发一次同步，并由 WorkManager 每天后台定时同步一次。
   - **禁止使用网页感强的“下拉转圈刷新”**，改用原生的同步触发设计（如顶部状态胶囊/同步按钮轻点触发，配合平滑微动画与轻触震动反馈）。
5. **课表作息时间**：`jwwx` 接口本身携带 `start_time` 与 `end_time`，展示与倒计时优先使用学校返回时间；同时内置完整 1~13 节默认作息表，并在设置页提供微调/校区切换入口。
6. **登录过期处理**：登录凭证失效后保留本地离线课表与缓存数据正常展示，仅在顶部以轻提示条引导“登录已过期，点击重新登录”。
7. **桌面小组件**：使用 Jetpack Glance 复刻 WakeUp 课程表多尺寸小组件体验，不同尺寸分别承担不同功能（小尺寸下一节课与倒计时、中尺寸今日课程、大尺寸全天/本周概览）。
8.开发UI时必须参考"D:\Documents\codex\ahmu jw app\docs\UI_DESIGN_SPEC.md"设计规范，依据设计规范设计UI元素，统一软件UI，不造成杂乱无章的视觉效果。
