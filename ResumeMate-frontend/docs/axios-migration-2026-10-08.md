# Axios 请求层迁移与测试记录

日期：2026-10-08，Asia/Shanghai。

## 1. 修改范围

先将迁移前已有的受版本管理改动保存为 `a7d0841`，并推送到 `origin/main`。其中后端和 SQL 修改是原先的工作区内容。本次 Axios 迁移以该提交为基线，仅修改 `ResumeMate-frontend`，未改动后端接口、Java 实现或 SQL。

未跟踪的论文材料、用户上传文件、运行日志和临时文件未加入此次提交。

## 2. 请求层实现

- `src/http.js` 创建统一 Axios 实例，读取原有 `VITE_API_BASE_URL`，浏览器使用 XHR、Node 测试使用 HTTP 适配器，不启用 fetch 适配器。
- 请求拦截器在每次请求时获取当前会话令牌，避免账号切换后继续使用旧令牌。
- 响应拦截器统一处理 HTTP 状态、登录失效、连接错误、JSON 和二进制错误响应，保留供任务轮询判断的 `error.status`。
- 请求具有总截止时间和取消信号，即使响应持续传输少量数据也会到期退出；主动取消与超时区分处理。
- `src/api.js` 保留原有业务 API 名称、URL 和参数，不要求页面组件或后端修改调用契约。
- JSON 使用 Axios `data` 传递，FormData 不手动指定 multipart 边界。文件使用 arraybuffer 接收后转换为 Blob，保留字节、类型和文件名。

| 请求类别 | 保留的超时 |
| --- | ---: |
| 普通业务及任务进度查询 | 30 秒 |
| 同步 AI 分析及相关岗位检索 | 660 秒 |
| 上传、导出与下载 | 120 秒 |
| 提交后台生成任务 | 15 秒 |

这些是前端等待上限，不修改后台任务或服务商的超时设置。文件下载接口返回 JSON 错误时会拒绝下载，不生成伪 PDF。

## 3. 测试方法

使用 Node Test Runner 启动临时本地 HTTP 服务，调用实际 Axios 客户端和业务 API，检查收到的 URL、HTTP 方法、请求头、JSON、multipart 内容及二进制文件字节。请求层测试将原生 fetch 替换成抛出异常的函数，确认相关 API 仍能工作。

测试不调用浏览器，也未修改真实用户资料、消费正式队列或产生 AI 用量。本次测试时本机 5173、8080 未监听，因此没有将受控接口测试表述为真实后端的在线全流程测试。独立前端后台启动命令被本机执行策略拒绝，未据此宣称服务已运行。

## 4. 最终结果

在 `npm ci` 根据锁文件重新安装依赖后重新验证：

| 验证项 | 结果 |
| --- | --- |
| `npm test` | 39 项通过，失败、取消、跳过均为 0 |
| API 协议与文件测试 | 15 项通过 |
| HTTP 请求层测试 | 7 项通过 |
| 认证、草稿隔离与建议缓存 | 6 项通过 |
| 后台任务轮询 | 5 项通过 |
| 定向优化与 Word 内容导出 | 6 项通过 |
| `npm run build` | 成功，Vite 6.4.4，约 6.45 秒 |
| 原生 fetch 扫描 | `src` 内无原生 fetch 调用 |
| 后端 / SQL 基线对比 | `git diff --exit-code a7d0841 -- ResumeMate-backend sql` 通过，无迁移改动 |
| `npm audit --registry=https://registry.npmjs.org --audit-level=high` | 退出码 0，无高危项；仍有 1 项 ECharts 中危公告 |

测试用例总数不是请求数或断言数。例如同一用例可能检查多个接口或多个无效超时值。

## 5. 发现并修复的边界问题

1. 损坏的成功 JSON 响应被 Axios 作为带响应的解析错误返回时，原先通用 HTTP 错误处理会显示原始 JSON 片段。现在识别为 `INVALID_RESPONSE`，显示可读提示；HTTP 401 仍退出登录，503 仍保留重试所需状态。
2. 文件接口以 HTTP 200 返回 JSON 错误时，原有下载逻辑会将其转换成文件。现在识别 JSON 类型并返回业务错误，不把错误正文当作 PDF。

验证包括中文二进制错误解析、PDF 非 ASCII 字节一致性、UTF-8 文件名和损坏文件名回退、真实 multipart 边界、账号令牌切换、持续流式响应总超时及显式取消。

## 6. 依赖与验证限制

新增 Axios 1.20.0。审计发现现有锁文件的 Vue、PostCSS、nanoid、source-map-js 等存在高危公告，使用不带 `--force` 的兼容更新修复；现安装 Vue 3.5.43、Vite 6.4.4，原有声明版本范围保留。

ECharts 5.6.0 仍受 [GHSA-fgmj-fm8m-jvvx](https://github.com/advisories/GHSA-fgmj-fm8m-jvvx) 中危 XSS 公告影响，审计建议升级到 6.1.0。因为需要跨大版本升级和图表专项回归，本次未强制升级，也不宣称依赖审计为零漏洞。

构建仍有 ECharts 图表分包超过 500 kB 的警告，不是构建失败。未验证浏览器布局、实际点击下载、真实后端登录、真实 AI、SMTP 或外部招聘可用性；这些不因请求层单元与 HTTP 测试通过而自动视为通过。2026-10-05 的真实 AI 测试属于另一批次，不能重复计入本次 39 项。

## 7. 复跑

在 `ResumeMate-frontend` 目录运行：

```powershell
npm ci --registry=https://registry.npmjs.org
npm test
npm run build
npm audit --registry=https://registry.npmjs.org --audit-level=high
node --test --test-reporter=junit 'test/*.test.js' > docs/axios-migration-results-2026-10-08.xml
```

[JUnit 用例记录](axios-migration-results-2026-10-08.xml)由最终复跑自动生成，包含用例名称、结果和耗时，不包含真实密钥或简历正文。
