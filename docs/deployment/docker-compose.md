# Docker Compose 内网部署

当前部署骨架面向单台 Linux 主机、单个后端副本和公司内网域名。前端与 API 由同一个 Nginx 入口提供，浏览器请求使用同源 `/api`；MySQL 和后端端口不映射到宿主机。

## 部署前条件

- Linux x86_64 主机已安装 Docker Engine 与 Docker Compose v2。
- 内网 DNS 将应用域名指向公司入口或该主机。
- 应用通过 HTTPS 对用户开放。公司网关终止 TLS 后，应保留含非标准端口的原始 `Host`，覆盖 `X-Forwarded-Proto`，并按可信代理链设置 `X-Forwarded-For`。网关需允许至少 110MB 请求体、关闭 SSE 响应缓冲，并将流式读取超时设为至少 1900 秒。
- `HTTP_BIND_ADDRESS` 默认绑定本机回环地址。跨主机网关访问时，将其改为服务器内网地址，并通过服务器防火墙限制入口仅供该网关访问。
- 将 `TRUSTED_PROXY_CIDR` 改为 web 容器实际看到的网关源 IP 或最小 CIDR。Nginx 只信任该来源的客户端 IP 和 HTTP/HTTPS 协议头，并根据原始 `Host` 重建主机及端口头。默认值仅信任 `127.0.0.1/32`，主机代理经 Docker 网络访问时通常也需要调整。
- 已确认 MySQL 数据库备份、附件备份和加密密钥保管方式。

## 首次启动

1. 将代码检出到 Linux 主机，并复制环境模板：

   ```sh
   cp .env.example .env
   ```

2. 编辑 `.env`，设置实际内网域名、MySQL 用户和强密码、超级管理员邮箱和初始密码。为 `AUTO_PLATFORM_CRYPTO_SECRET` 生成并保管长期密钥，例如：

   ```sh
   openssl rand -base64 48
   ```

   HTTPS 部署保持 `SERVER_SERVLET_SESSION_COOKIE_SECURE=true`。仅在本机 HTTP 验证时设为 `false`，并同步将两个公共 URL 和 CORS 来源改为测试地址。生产会话使用 HttpOnly 和 SameSite=Lax。

   同一数据库恢复或应用重建时，必须继续使用原来的加密密钥。SMTP、数据库连接及 AI 凭据的密钥应按现有配置迁移。若原有 AI 密钥独立配置，还需填写原始 `AUTO_PLATFORM_AI_SECRET`，留空时使用通用加密密钥。

3. 检查 Compose 配置并构建镜像：

   ```sh
   docker compose config --quiet
   docker compose build --pull
   ```

4. 启动服务并检查状态：

   ```sh
   docker compose up -d
   docker compose ps
   docker compose logs -f api
   ```

   首次启动会运行 MySQL Flyway 迁移，完成后再通过内网 HTTPS 域名访问。

   `/api/health` 无需登录，只返回应用及数据库查询是否可用，数据库不可用时返回 503。Compose 使用该探针控制前端启动，API 启动日志应确认迁移成功，登录后复验业务查询。

## 数据与账号

- `mysql_data` 保存 MySQL 数据，`app_data` 保存报告、缺陷、用例执行、测试计划、AI 素材和 Web UI 产物。两者都必须纳入备份。
- 容器标准输出日志按每份 10MB、保留 3 份轮转，可通过 `docker compose logs` 查看。应用重建后需保留的历史日志由公司日志平台采集。
- 生产密钥 `AUTO_PLATFORM_CRYPTO_SECRET` 需要和数据库备份一起保管，但应通过独立的密钥管理渠道保存，不能提交到 Git。
- `AUTO_PLATFORM_SUPER_ADMIN_PASSWORD` 只用于首次创建或修复缺失密码的超级管理员；数据库已有有效管理员密码时，重启不会覆盖它。
- SMTP 配置由超级管理员在平台设置中保存到数据库，并使用 `AUTO_PLATFORM_CRYPTO_SECRET` 加密；SMTP 密码不需要放在 Compose 环境变量中。
- MySQL 的初始迁移 `V2` 会插入演示业务数据；`V130` 会停用密码仍为默认弱口令的五个演示账号，但不会删除演示业务记录。首次开放给同事前，请按公司数据要求检查这些样例记录。不要在已有数据的数据库上执行未经备份和核对的批量清理。

## 首期范围与限制

- 后端暂按单副本运行。当前会话注册表在进程内，且有定时任务；扩容前需要先处理共享会话和任务调度协调。
- 后端镜像使用项目 Playwright Java 依赖安装匹配的 Chromium 和 Linux 依赖，服务以非 root 用户运行。Compose 配置 1GB 共享内存和 init 进程，服务端浏览器使用 headless 模式。需要有界面的调试通过本地 Runner 完成。镜像构建需要访问 Maven、npm、系统软件源及 Playwright 浏览器下载站点。
- 本地 Runner 发布包通过 `LOCAL_RUNNER_RELEASE_DIR` 只读挂载到 `/app/release/local-runner`。默认目录为 `./release/local-runner`，下载服务还需要目录中存在经过校验的 zip，并使 `LOCAL_RUNNER_RELEASE_VERSION`、`LOCAL_RUNNER_WINDOWS_X64_FILE` 与该包一致。仓库及镜像不附带发布包。
- SMTP 邮件发送、公司 AI 服务连接和内网域名解析需要在部署后按公司环境单独配置和验证。

## 公开接口凭据与限流

production profile 强制 Mock 调用携带 `X-Mock-Execution-Token`，包括尚未发布的草稿应用。平台执行引擎自动签发凭据。外部调用方需先使用有当前空间写权限的登录会话，请求 `POST /api/settings/mock/applications/{id}/execution-token`，携带 `X-Workspace-Code`，取响应 `data.token` 作为上述请求头。凭据默认有效 24 小时，由 `autoplatform.mock.execution-token-ttl-seconds` 控制；发布版本的凭据绑定该版本，草稿凭据在后续发布后使用当前激活版本。

`AUTO_PLATFORM_MOCK_EXECUTION_SECRET` 可独立设置，Compose 留空时回退到 `AUTO_PLATFORM_CRYPTO_SECRET`。production 启动拒绝空值及已知 Mock 开发默认密钥。更换 Mock 签名密钥会使已有凭据失效，需要重新签发。新的 Mock 调用日志对凭据类请求头脱敏，历史日志、请求体、查询参数及响应内容仍需按实际数据管理。

本地 Runner 的采集验证回调要求任务专属 Bearer 凭据，绑定任务和 Runner，默认有效 24 小时，由 `app.web-ui.collect-validation-token-ttl-seconds` 控制。前端通过登录接口自动申请，再交给本地 Runner。前端、后端与 Runner 源码应同步更新。本批已生成并验证 `Auto-Platform-Local-Runner-v0.1.2-windows-x64.zip`，部署目录需要单独提供该文件，仓库和镜像不提交发布包。ZIP 不内置 Chromium，目标机器仍需按 Runner 状态提示安装 Playwright Chromium。公司实际下载链路、代理配置、浏览器安装和真实业务环境仍需验收。旧包的后台采集验证回调会收到 401。

Nginx 对可信代理链重建后的客户端 IP 使用以下限流参数，超过额度返回 429。

| 路径 | 持续速率 | burst |
| --- | --- | --- |
| `/api/automation/web/ci/batches/run` | 1 次/秒 | 5 |
| `/api/mock/` | 30 次/秒 | 60 |
| `/api/public/local-runner/` | 20 次/秒 | 100 |
| 其他 `/api/public/` | 10 次/秒 | 30 |

这些额度仅作用于本部署的 Nginx 网关，同一 NAT 出口的调用方共享额度。公司网关需正确覆盖转发头，并将 `TRUSTED_PROXY_CIDR` 限定为实际代理来源。CI 调用继续使用已有 CI Token，标准 Runner 使用已有执行凭据，公开报告分享使用分享令牌及有效状态校验。

Nginx access log 省略查询串和 Referer，并将公开报告分享路径中的令牌替换为固定路径。error log 仍可能记录请求 URI，部署日志平台需要按该范围控制访问和保留期。

## 更新与回滚

### 已有 MySQL 数据库的 V118 校验

本批修复了空数据库部署时的迁移冲突。`V1` 已含 `bug_type` 和 `environment_name`，旧 `V118` 再次添加会使启动失败。修复后的 `V118` 按项目已有迁移模式，分别检查字段后再添加。

新数据库可直接运行全部迁移。已经成功执行旧 `V118` 的数据库，其历史校验值为 `-847225616`，本版本校验值为 `-2069592762`，升级时会触发 Flyway 校验失败。升级前应备份数据库、停止应用写入，并在目标数据库查询迁移记录与字段定义。

```sql
SELECT version, script, checksum, success
FROM flyway_schema_history
WHERE version = '118';

SELECT column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name = 'tb_bug_info'
  AND column_name IN ('bug_type', 'environment_name');
```

仅当历史记录成功、脚本名一致、校验值恰为旧值，且两个字段分别为可空的 `varchar(64)` 和 `varchar(128)` 时，执行以下定向校验值更新。此操作只确认本次已核对的等价字段迁移，运行后应影响一行。随后启动新版本，让 Flyway 完整验证其余迁移。

```sql
UPDATE flyway_schema_history
SET checksum = -2069592762
WHERE version = '118'
  AND script = 'V118__add_bug_type_and_environment.sql'
  AND checksum = -847225616
  AND success = 1
  AND (
      SELECT COUNT(*)
      FROM information_schema.columns
      WHERE table_schema = DATABASE()
        AND table_name = 'tb_bug_info'
        AND is_nullable = 'YES'
        AND (
            (column_name = 'bug_type' AND column_type = 'varchar(64)')
            OR (column_name = 'environment_name' AND column_type = 'varchar(128)')
        )
  ) = 2;
SELECT ROW_COUNT();
```

校验值已为新值时无需此操作。若记录失败、字段定义不符、校验值为其他值或还有其他迁移校验错误，应根据该数据库实际历史排查。不要关闭 Flyway 校验，也不要用整库 `repair` 自动接受其他未经核对的历史差异。应用不会自动修改已有库的迁移历史。

### 常规更新

部署新版本前备份 MySQL 和 `app_data`，记录当前镜像/代码版本，再执行：

```sh
docker compose build --pull
docker compose up -d
docker compose ps
```

数据库迁移通常不可逆。回滚应用镜像前先确认新版本是否已执行迁移；需要恢复旧数据库时，应恢复与该版本对应的数据库备份。不要使用 `docker compose down -v`，该命令会删除数据库和附件卷。

首次部署仍有一项上线前决策：确认新库中的演示业务记录是否保留，或先制定经过数据核对的清理方案。本仓库不会自动删除这些记录。

## 本批验证记录

2026-12-18 使用独立 Docker Compose 项目、全新 MySQL 8.4 数据库及随机测试凭据验证，未接入现有业务数据库。

- 前后端镜像实际构建成功，前端类型检查及生产构建通过，后端定向测试 26 项通过。
- 全新 MySQL 完成迁移至 V130。V118 的字段全缺、部分存在、全部存在及重复执行通过验证；V130 保留已改密码或用户名的账号。
- 真实 HTTP 验证静态资源、SPA 深链接、健康探针、未登录 401、登录会话、未知 API 404、附件上传下载及 11MB multipart 上传返回 413。
- MySQL 与 API 容器重建后，数据库记录和上传附件仍可读取。
- 强制更换 API 容器 IP 后，原 Nginx 容器通过 Docker DNS 重新解析并恢复请求。
- 临时自签证书 TLS 网关验证 HTTPS 登录、Secure / HttpOnly / SameSite=Lax Cookie、会话保持，以及显式允许和拒绝的跨源预检。代理隔离测试验证可信来源转发及伪造转发头清理。
- 真实数据库停机时健康探针返回脱敏的 503，数据库恢复后重新返回 200。
- 非 root Chromium 实际启动、加载前端并写入截图产物。运行期直接使用预装 Chromium，避免初始化时继续下载其他浏览器。

公司实际域名、证书链、网关配置、存量生产数据与密文、SMTP 和 AI 服务仍需在目标环境验收。本地 Runner 发布包也需单独准备并验证下载。

本轮官方 npm registry 的 `npm audit --omit=dev` 报告 44 个受影响依赖项，其中 1 个中危、42 个高危、1 个严重，多个条目来自传递依赖。后续安全批次需要评估依赖版本及实际调用场景，并在回归验证后升级。

### 2026-12-18 公开接口复核

- 后端全量 Maven 测试 579 项通过，0 失败、0 错误、0 跳过，覆盖草稿与发布 Mock 凭据、跨应用及空间拒绝、执行引擎调用草稿、采集回调缺凭据与跨任务拒绝、凭据过期及篡改。
- 前端类型检查、生产构建及 Docker 镜像构建通过。相关文件 ESLint 为 0 error，保留原有 3 条模板属性顺序及换行 warning。Runner 客户端及真实 Chromium 采集回调集成测试共 9 项通过，回调携带 Bearer，状态响应不回显凭据。
- 使用独立 Docker 网络与模拟上游验证镜像内 Nginx 配置，静态页与 SPA 深链接返回 200。四组入口并发请求均验证正常响应与超额 429，正常 Runner 轮询通过，非可信来源伪造转发 IP 无法绕过，可信代理后的不同客户端额度互相隔离，access log 令牌省略通过。
- 本批前端仅调整脚本调用链，模板和样式未修改。公司真实并发量、代理链和完整业务回归，以及新 Runner 发布包仍需目标环境验收。
