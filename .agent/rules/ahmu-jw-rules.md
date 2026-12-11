---
trigger: always_on
---

# 安医教务工作区规则

1. **网页调试唯一性**：所有网页抓包、接口验证、页面结构查看，一律只使用 **Chrome DevTools**，严禁使用内置浏览器或浏览器子代理（browser subagent）。
2. **Public 仓库隐私红线**：`haoan33/ahmu-jw-app` 为公开仓库，严禁提交任何个人账号、学号、密码、Cookie、`token`、`dynamicSecret` 或未脱敏的真实教务报文。
3. **只读测试与人工登录**：绝不索要/存储/代填密码，绝不绕过验证码；调试与测试严禁触发选课提交、退课、提交申请等写操作。
4. **已知教务入口**：
   - 手机版（`jwwx.ahmu.edu.cn`）：需手机 UA + 手机视口从 `https://x.ahmu.edu.cn/` 登录跳转；课表接口已带 `start_time` / `end_time`。
   - 电脑版（`jwgl.ahmu.edu.cn` / `webvpn.ahmu.edu.cn`）：直接请求具体业务页面，勿在 `homeExt.action` 外框直接另存为；「校外考试」在「我的考试」下，「校历」在「公共服务」下。
5. **工程与视觉硬约束**：
   - `minSdk = 33`，仅编译 `arm64-v8a`，Release 开启 R8 压缩。
   - 极简纯白现代风（禁用安医绿/黄）、简约扁平化纯色几何矢量图标、克制使用 `io.github.kyant0:backdrop`（提供全开/适中/关闭三档及省电自动降级）。
   - 禁用“下拉转圈刷新”，改用原生顶部胶囊/按钮同步交互；登录过期保留离线课表展示并顶部轻提示；桌面小组件参考 WakeUp 课程表按尺寸分工。
   - 日常小改动不强制每次走云端编译；若需用 `adb` 安装到真机测试，**必须先发布 GitHub Release，再走代理从 Release 下载安装包，并在 `adb` 安装完成后立即删除本地安装包**。
