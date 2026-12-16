<p align="center">
  <img src="docs/images/logo.png" alt="MokaTest" width="200" />
</p>
<h3 align="center">AI 驱动的一站式自动化测试平台</h3>
<p align="center">
  <img src="https://img.shields.io/badge/license-BSL%201.1-blue" alt="License">
  <img src="https://img.shields.io/badge/Spring%20Boot-3-brightgreen" alt="Spring Boot">
  <img src="https://img.shields.io/badge/Vue-3-brightgreen" alt="Vue">
  <img src="https://img.shields.io/badge/MySQL-8.0-orange" alt="MySQL">
  <img src="https://img.shields.io/badge/Docker-compose-blue" alt="Docker">
</p>
<p align="center">
  <a href="https://mokatest.cn">在线演示</a>（账号 <code>mokatest</code> / <code>mokatest</code>） ·
  <a href="https://mokatest.cn/docs/">使用文档</a>
</p>
<p align="center">
  <a href="https://github.com/Jinglong233/MokaTest">GitHub</a> ·
  <a href="https://gitee.com/Jinglong233/MokaTest">Gitee（国内镜像）</a>
</p>

---

MokaTest 是面向测试团队的 AI 驱动一站式自动化测试平台，覆盖从需求到报告的完整测试流程：

- **AI 能力**：对话式 AI 工作台、AI 生成测试用例（功能用例四阶段流水线 / 接口调试用例）、AI 需求评审、执行失败智能分诊（自动判别数据/环境/产品 BUG）、知识库增强（RAG），AI 贯穿测试全流程
- **UI 自动化**：场景可视化编排、元素库集中管理、调试支持暂停/断点/执行到指定步骤，定位失败时 AI 自动修复
- **质量管理**：需求池（Epic/Story 层级）、BUG 池、测试用例、血缘追踪，缺陷全生命周期可追溯
- **API 测试**：接口调试、断言/提取/脚本、参数级 Mock、数据模板、多环境一键切换
- **测试计划**：定时/手动触发、并发执行、Webhook 通知、测试报告
- **团队协作**：团队/项目/成员三级权限隔离，角色灵活配置，站内信通知

## AI 功能

AI 不是附属插件，而是贯穿测试全流程的核心能力：

| 能力 | 说明 |
|------|------|
| **AI 工作台** | 自然语言对话查需求/用例/BUG/知识库，对话式生成并入库用例，支持快捷指令模板 |
| **AI 生成用例** | 需求 → 拆测试点 → 逐点生成 → 覆盖审计 → 采纳入库，全流程 AI 辅助、自动去重 |
| **接口用例生成** | 基于接口定义生成带断言/参数变体的调试用例，一键挂到接口下即可执行 |
| **AI 需求评审** | 从完整性/可测性/边界/安全维度评审需求，识别描述不清之处，评分回显需求列表 |
| **失败智能分诊** | 场景执行失败自动判别是数据问题、环境问题还是产品 BUG，后者一键生成 BUG 单 |
| **AI 定位自愈** | UI 元素定位失效时自动推断新定位器并验证重试，是否写回元素库由人工确认 |
| **知识库（RAG）** | 上传项目文档建立索引，所有 AI 功能自动参考并标注出处，让输出贴合项目实际 |


| AI工作台                                                          | SKILL                             |
|----------------------------------------------------------------|-----------------------------------|
| ![AI-1.png](docs/images/AI-1.png)                              | ![AI-2.png](docs/images/AI-2.png) |
| **知识库**                                                        | **AI配置**                          |
| ![AI-3.png](docs/images/AI-3.png) | ![AI-4.png](docs/images/AI-4.png) |
| **AI生成接口用例**                                                        |                           |
| ![AI-5.png](docs/images/AI-5.png) |  |


## 项目状态

本项目目前处于早期阶段（v0.x），由个人独立开发维护：功能持续迭代中，接口和表结构可能变动；部分模块尚不完善，可能存在缺陷。生产环境使用请自行充分评估，也欢迎通过 Issue 反馈你遇到的问题。

## UI 展示

| 质量管理                          | API 测试                          |
|-------------------------------|---------------------------------|
| ![质量管理](docs/images/QM.png)   | ![API 测试](docs/images/API.png)  |
| **UI 自动化**                    | **团队协作**                        |
| ![UI 自动化](docs/images/UI.png) | ![团队协作](docs/images/Team.png)   |
| **计划任务**                      | **报告**                          |
| ![UI 自动化](docs/images/Plan.png) | ![报告](docs/images/Report.png) |

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue 3 + Vite + Arco Design Vue + TypeScript |
| 后端 | Spring Boot 3 + MyBatis-Plus + Sa-Token |
| AI | LangChain4j（Agent / RAG / 护栏）+ Qdrant（向量检索，可选）|
| 数据库 | MySQL 8.0 |
| 其他 | Playwright（UI 自动化）、MinIO（文件存储）|

## 快速开始（Docker 一键部署）

```bash
git clone https://github.com/Jinglong233/MokaTest.git 
# git clone https://gitee.com/Jinglong233/MokaTest.git  #gitee 仓库

cp .env.example .env       # 按需修改密码和端口
docker compose up -d --build
```

首次构建需要拉取基础镜像和依赖，耗时较长，请耐心等待。启动完成后：

- 访问地址：`http://<服务器IP>`（端口由 `.env` 的 `HOST_HTTP_PORT` 控制，默认 80）
- 默认账号：`admin` / `Moka_Init_9xK2pQ7vT4`（**仅首次部署初始口令，登录后请立即修改**）

服务包含：MySQL、后端、前端 Nginx、MinIO 对象存储，全部容器化，无需本机安装任何依赖。

**启用 AI 功能**：登录后进入「AI 中心 → AI 配置」，添加模型配置（填入你的模型服务地址与 API Key）即可使用全部 AI 功能。知识库的语义检索（RAG）需额外部署 [Qdrant](https://qdrant.tech/) 向量库（可选，不部署不影响其他 AI 功能，仅知识库引用失效）。

## 本地开发

### 后端

```bash
# 准备数据库：创建数据库并导入表结构
mysql -u root -p < backEnd/sql/mokatest_full_schema.sql

cd backEnd
```

后端默认端口：`7529`

### 前端

```bash
cd frontEnd
yarn install
yarn dev
```

前端默认端口：`5173`（Vite 默认）

## 远程调试（IDEA）

后端容器通过 JDWP 暴露调试端口，只绑定宿主机 `127.0.0.1:5005`，必须经 SSH 隧道访问。
JDWP 无鉴权，**不要**把 5005 加进云防火墙。

```bash
# 1. 本地建隧道（保持前台运行，Windows 用 PowerShell 的 ssh 亦可）
ssh -N -L 5005:127.0.0.1:5005 ubuntu@<服务器IP>
```

2. IDEA 打开 `backEnd` 目录（Maven 工程），新建 **Remote JVM Debug**：Host `127.0.0.1`、Port `5005`，
   classpath 选 `platform-starter`，点 Debug 看到 `Connected to the target VM` 即可下断点。
3. 改完 compose 首次生效：`docker compose up -d backend`（仅重启后端，约 1 分钟）。
4. 关闭调试：在 `.env` 里把 `BACKEND_JDWP_OPTS=` 置空，再 `docker compose up -d backend`。

注意：线上 jar 必须由当前源码构建，否则断点行号会错位。

## 数据库连接（IDEA / DataGrip）

MySQL 只绑定宿主机 `127.0.0.1:3306`，公网不可达，用 IDEA 自带的 SSH 隧道连：

1. Database 工具窗口 → `+` → 数据源 → MySQL。
2. **常规**：主机 `localhost`、端口 `3306`、用户 `root`、密码取 `.env` 的 `MYSQL_ROOT_PASSWORD`、
   URL `jdbc:mysql://localhost:3306/mokatest?serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true`。
3. **SSH/SSL**：勾选「使用 SSH 隧道」，新建 SSH 配置（主机 `<服务器IP>`、端口 `22`、用户 `ubuntu`、
   认证用密码或私钥），代理主机 `127.0.0.1`、代理端口 `3306`。
4. 测试连接 → 确定。

## 后端访问与错误日志

Docker Compose 部署：在项目根目录执行 `docker compose up -d --build backend`，宿主机 `./logs/backend` 挂载到容器 `/app/logs`。非 Docker 启动默认使用进程工作目录下的 `logs/backend`。目录须允许后端写入，只向授权人员开放；每个后端实例使用独立目录，避免并发滚动。首次有记录时才创建相应文件。

| 子目录 | 活动文件示例 | 用途 |
| --- | --- | --- |
| `access/` | `access-2026-12-16.0.log` | 一行一条 JSON，记录平台收到的 HTTP 请求，不是平台向被测接口发送的完整报文。 |
| `error/` | `error-2026-12-16.0.log` | Logback ERROR 事件的时间、追踪 ID、日志来源以及可用的异常类型、调用栈；不复制原始消息。 |

从浏览器网络面板获取响应头 `X-Trace-Id`，或从访问日志获取 `traceId`，在项目根目录查询：

```bash
# 查看当前文件最近的访问记录（只在已有访问记录时执行）
tail -n 20 logs/backend/access/*.log
# 查找同一请求的访问与错误记录，含压缩归档
trace='替换成实际追踪ID'
find logs/backend -type f \( -name '*.log' -o -name '*.log.gz' \) -exec zgrep -H -F -- "$trace" {} +
```

- 访问字段含时间、方法、路由模板、接口名、IP、用户、可用的团队/项目 ID、参数摘要、HTTP 状态、可用的 SaResult 业务码及耗时。即使 HTTP 为 200 也应检查业务码。普通业务失败不一定有错误堆栈。未登录标识为 `anonymous`；用户名从登录会话读取，旧会话可能需要重新登录。接口名维护在 `access-api-names.properties`，未映射时使用控制器和方法名。
- 只提取白名单内的数字 ID、分页和枚举等顶层参数，批量 ID 最多 10 项。参数摘要最多 1 KiB，访问行最多 2 KiB，错误记录最多 32 KiB。不复制原始查询串、鉴权信息、文件、脚本、请求或响应正文。正常健康检查及 CORS 预检不记；异步请求在完成时汇总，WebSocket 记录握手、传输异常和关闭，不逐条记录消息。
- 按北京时间自然日和大小双重滚动。写入下一条将超过 100,000,000 字节时先换卷，不拆分记录；每天从序号 0 开始，当天重启可续写。归档使用 `.log.gz`，最多保留含当天的 15 个自然日。
- 后端启动时及运行期间每约 10 秒检查一次容量。`access/` 和 `error/` 的 `.log` 与 `.log.gz` 合并按文件字节数计量；超过 4 GiB 时，按日志日期、同日文件最后写入时间从最早依次删除，直到总量不超过 2 GiB。正在写入的文件计入总量但不删除。容量清理可能使实际保留不足 15 天；压缩临时文件、非日志文件、Docker 控制台日志和数据库审计不计入。
- 可用 Spring 配置 `mokatest.logs.directory`、`mokatest.logs.slow-ms`（默认 2000）、`mokatest.logs.total-high-watermark`（默认 `4GB`，即 4 GiB）、`mokatest.logs.total-low-watermark`（默认 `2GB`，即 2 GiB）调整。两个水位替代原有的分目录归档限额。`mokatest.logs.trust-proxy` 默认关闭；Docker 配置开启，要求后端仅经可信 Nginx 访问且由其覆盖 `X-Real-IP`。
- 异步队列满时写入方等待；异常终止或磁盘故障可能导致记录丢失。若未生成文件，请检查目录权限、磁盘空间及 `docker compose logs backend` 中的 `Request log I/O failed`。这里的脱敏与保留策略仅适用于上述新增文件，不改变已有控制台、Nginx 或数据库日志。

## 注册与短信验证码（默认关闭）

注册默认关闭，需要开号时再临时打开，两级开关都在 `.env`：

| 配置项 | 默认值 | 作用 |
| --- | --- | --- |
| `REGISTER_ENABLED` | `false` | 注册总开关，关闭时 `/api/user/register` 直接拒绝，前端不显示注册入口 |
| `SMS_ENABLED` | `false` | 验证码发送开关，关闭时不生成、不发送验证码 |
| `SMS_PROVIDER` | `log` | `log`：验证码打印到后端日志；`tencent`：腾讯云短信（需先补实现） |

开启步骤：

```bash
# 1. 修改 .env：REGISTER_ENABLED=true、SMS_ENABLED=true
# 2. 只重启后端
docker compose up -d backend
# 3. log 通道下查看验证码
docker compose logs -f backend | grep "\[SMS\]"
```

4. 登录页出现「注册账号」，填手机号 → 获取验证码 → 用户名/密码；注册成功自动登录，并自动创建「个人_xxx」团队。

频控与有效期：同一手机号 60s 一次、每天最多 10 次；同一 IP 每小时 10 次；验证码 5 分钟有效、输错 5 次作废。

接入真实短信：实现 `backEnd/.../register/sms/TencentSmsSender.java`（引入腾讯云短信 SDK 并配置 SecretId/Key、签名、模板 ID），再把 `SMS_PROVIDER` 改成 `tencent`。

安全提示：注册页目前走 HTTP 明文，长期开放注册建议先上 HTTPS；平时记得把两个开关改回 `false`。

## 项目结构

```
MokaTest/
├── backEnd/                    # 后端服务
│   ├── platform-starter/       # 启动模块（Spring Boot 入口）
│   ├── platform-ai/            # AI 能力中枢（Agent / RAG / 模型管理 / 护栏）
│   ├── platform-automation/    # UI/API 自动化测试核心模块
│   ├── platform-qa/            # 质量管理模块（需求/BUG/用例）
│   ├── platform-common/        # 公共模块
│   └── sql/                    # 数据库脚本
├── frontEnd/                   # 前端（Vue 3 + Arco Design）
├── docs/images/                # README 截图
├── docker-compose.yml          # Docker 一键部署
├── .env.example                # 环境变量模板
└── LICENSE                     # BSL 1.1
```

---

## 参与贡献

欢迎任何形式的参与：

- 遇到 Bug 或有功能建议，请提交 Issue（请尽量附上复现步骤、环境信息）
- 欢迎提交 Pull Request，较大改动建议先开 Issue 讨论方案
- 觉得项目有用，点个 Star 就是对作者最大的支持

---

## 联系方式

欢迎交流使用问题、提需求建议或洽谈商业授权，添加微信时请备注「MokaTest」：

<p align="center">
  <img src="docs/images/wechat.png" alt="微信二维码" width="200" />
</p>

也可以关注公众号「测试开发日记」，回复「MokaTest录制插件」获取浏览器录制插件。
<p align="center">
  <img src="docs/images/official-account-qrcode.png" alt="微信二维码" width="200" />
</p>

QQ群
<p align="center">
  <img src="docs/images/QQ.png" alt="微信二维码" width="200" />
</p>

---

## License

本项目采用 [Business Source License 1.1](LICENSE)（BSL）：

- 学习、测试、评估、非生产环境使用：**完全免费**
- 公司内网部署、内部业务自用（含生产环境）：**免费**，无需授权
- 以下用途需获得**商业授权**：将本软件作为托管/云服务提供给第三方；转售；包装进与作者构成竞争关系的产品或服务
- 每个版本发布满 4 年后自动转为 **Apache License 2.0**，届时可自由商用

商业授权请联系项目作者。

---

## 品牌与商标

- **MokaTest 名称与 Logo 不随代码协议授权**：你可以自由使用、修改、分发代码，但不得在对外发布的产品或服务中使用 MokaTest 名称或 Logo，以免造成混淆。
- 本项目界面中的 Logo 及部分配图为 AI 生成图片，未主张版权；如对素材有更高要求，可自行替换。
- 前端部分页面基于 [Arco Design Pro Vue](https://github.com/arco-design/arco-design-pro-vue)（MIT License）开发，其自带 banner 图片素材版权归原项目所有，遵循 MIT 协议使用，详见 [NOTICE](NOTICE)。

## 第三方组件与素材

本项目依赖的所有开源组件及其协议见 [NOTICE](NOTICE) 文件。
