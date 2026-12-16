# API 测试页 —— 功能与后端接口对照表

> 页面入口：`接口测试 / API 测试`
> 前端路由：`frontEnd/src/router/routes/modules/interface-test.ts` → `path: 'apiList'`（locale key `menu.interfaceTest.apiList`）
> 页面根组件：`frontEnd/src/views/apiManager/index.vue`
> 后端 context-path：`/api`（`backEnd/platform-starter/src/main/resources/application.yaml`），因此下表「接口路径」均以 `/api` 开头。
> 主控制器：`backEnd/platform-automation/.../demos/api/controller/APIController.java`（`@RequestMapping("/interface")`）

---

## 一、页面结构总览

```
API 测试页 (views/apiManager/index.vue)
├── 左侧：目录/接口树 (component/ApiListSide.vue)
│     ├── 搜索框
│     ├── 工具栏：新建目录 / 新建接口(HTTP·SQL) / 导入 Swagger / 展开折叠
│     ├── 树节点右键：新建子目录、编辑目录、删除、复制接口
│     └── 拖拽排序
├── 中间：多标签页 (component/ApiTabs.vue)
│     ├── 标签工具栏：保存 / 保存并调试 / 保存为用例 / 发送
│     ├── 环境选择 + 服务地址(HTTP) 或 数据库连接(SQL)
│     ├── 请求区 Tab：Header / Cookie / Query / 鉴权 / Body / SQL / 数据库 /
│     │             提取规则 / 断言 / 前置脚本 / 后置脚本 / Mock / 响应定义 / 响应示例
│     └── 外层 Tab：调试 | 用例列表（component/ApiDetailPanel.vue）
└── 底部：调试结果面板 (component/ApiDebugResult.vue)
      HTTP：状态条 + 实时响应 / 请求头 / 请求体 / 响应头 / 断言结果 / 提取结果 / 变量追踪 / 控制台
      SQL ：执行结果（结果表格 / 影响行数 / 错误详情）
```

---

## 二、接口与目录管理（左侧树）

| 功能 | 前端实现 | 前端 API 封装 | 后端接口 | 后端实现 |
|---|---|---|---|---|
| 目录 + 接口树加载 | `ApiListSide.vue:265` `reloadList()` | `api/MyApi/apiInterface.ts` `getFolderList` / `getApiTreeList` | `GET /api/interface/folderList`<br>`GET /api/interface/apiListTree` | `APIController.java:54` / `:64`<br>→ `ApiRequestServiceImpl.java:180` / `:195` |
| 新建目录 / 编辑目录 | `ApiListSide.vue:304` `userAddOrUpdateFolder`、`:546` `userAddSubFolder` | `saveApi` | `POST /api/interface/save` | `APIController.java:44`<br>→ `ApiRequestServiceImpl.java:155` `saveOrUpdate` |
| 新建接口（HTTP / SQL） | `ApiListSide.vue:18-28` 下拉菜单；`index.vue:389` `handleAddTab` | 仅前端建草稿，保存时才落库 | `POST /api/interface/save` | `APIController.java:44` |
| 打开接口详情 | `ApiListSide.vue:464` `selectApi` → `index.vue:429` | `getApiById` | `GET /api/interface/getApiById` | `APIController.java:94`<br>→ `ApiRequestServiceImpl.java:423` |
| 删除接口 / 目录 | `ApiListSide.vue:558` `handleInterfaceOrFolderDelete` | `deleteApi` | `GET /api/interface/deleteApi` | `APIController.java:74`<br>→ `ApiRequestServiceImpl.java:210`（`@Transactional`） |
| 复制接口 | `ApiListSide.vue:595` `handleSceneCopy` | `copyApi` | `GET /api/interface/copyApi` | `APIController.java:104`<br>→ `ApiRequestServiceImpl.java:330` |
| 拖拽排序 | `ApiListSide.vue:342` `onDrop` | `updateApiTreeList` | `POST /api/interface/updateApiSort` | `APIController.java:84`<br>→ `ApiRequestServiceImpl.java:312` |
| 树内搜索 | `ApiListSide.vue:276` `treeData`（纯本地 computed） | — | — | — |

> 说明：目录和接口同一张表（`ApiRequest.apiNode` 区分 `FOLDER` / `INTERFACE`），所以新建目录也走 `/save`。

---

## 三、接口调试与执行（核心链路）

| 功能 | 前端实现 | 前端 API 封装 | 后端接口 | 后端实现 |
|---|---|---|---|---|
| 保存接口 | `ApiDebugForm.vue:1385` `saveData` → `index.vue:455` `handleSaveTab` | `saveApi` | `POST /api/interface/save` | `APIController.java:44`<br>→ `ApiRequestServiceImpl.java:155` |
| 保存并调试 | `ApiDebugForm.vue:1399` `saveAndDebugApi` → `index.vue:505` `saveAndDebugApi` | `saveApi` + `getApiById` + `debug` | `POST /api/interface/save`<br>`GET /api/interface/getApiById`<br>`GET /api/interface/debug` | `ApiRequestServiceImpl.java:155` / `:423` / `:367` |
| 按 ID 调试 | `ApiDetailPanel.vue:216` `handleCaseSend`、`index.vue:545` | `debug` | `GET /api/interface/debug?id=` | `APIController.java:131`<br>→ `ApiRequestServiceImpl.java:367` `debug` |
| 按配置直接调试（不落库） | `ApiRequestStepEditor.vue:184`、`SqlRequestStepEditor.vue:180`（场景用例复用） | `debugByConfig` | `POST /api/interface/debugByConfig` | `APIController.java:171`<br>→ `ApiRequestServiceImpl.java:521` |

### 调试执行链（HTTP）

```
ApiRequestServiceImpl.debug()                      :367
  ├─ mergeEnvironmentConfig()                       :679   合并环境变量 / Header / Cookie / baseUrl
  ├─ globalVarSupport.mergeIntoRequest()            GlobalVarSupport.java:71   合并全局参数（优先级最低）
  ├─ executorFactory.getExecutor(method)            RequestExecutorFactory.java:17-25
  │     └─ AbstractRequestExecutor.execute()        :115
  │           ├─ buildVariableContext()             :143 / :461   ${var} 替换上下文
  │           ├─ ScriptExecutor.executePreScripts   script/ScriptExecutor.java:56   前置脚本
  │           ├─ buildUrl()                         :746   URL 拼接 + Query 编码
  │           ├─ buildRequestBody()                 :1056  JSON / FORM_DATA / urlencoded / XML
  │           ├─ addHeaders() / applyAuthConfig()   :845 / :881   Header、Bearer、Basic、API Key
  │           ├─ addCookies()                       :969
  │           ├─ OkHttp 发请求（OkHttpConfig）       http/config/OkHttpConfig.java
  │           └─ ScriptExecutor.executePostScripts  :89   后置脚本
  ├─ extractionExecutor.executeWithDetails()        http/extraction/impl/DefaultExtractionExecutor.java
  │                                                 支持 JSONPath / 正则 / 响应头 / Cookie / 状态码
  ├─ assertExecutor.execute()                       http/assertion/impl/DefaultApiAssertExecutor.java
  │                                                 响应体 / 响应头 / 状态码 / 响应时间 / 自定义正则
  └─ appendSchemaValidation()                       :585  → SchemaValidator.java:51  响应定义校验
```

### 调试执行链（SQL）

```
ApiRequestServiceImpl.debug()                      :367
  └─ apiType == SQL → SqlRequestExecutor            SqlRequestExecutor.java:87 execute()
        ├─ resolveDbConnection()                    :313   环境 dbs[name] ← 步骤内联 dbConfig 覆盖
        ├─ ConnectionPoolManager.getOrCreate()      ConnectionPoolManager.java:43   连接池复用
        ├─ 语句白名单：SELECT/SHOW/DESC/EXPLAIN/WITH/ANALYZE
        │             INSERT/UPDATE/DELETE
        │             CREATE/ALTER/DROP/TRUNCATE
        │   拦截：GRANT/REVOKE/CALL/LOCK/KILL/SHUTDOWN
        ├─ 结果写入响应头：X-Sql-Statement / X-Sql-Row-Count /
        │                 X-Sql-Truncated / X-Sql-Elapsed-Ms
        └─ SqlExtraction / SqlAssertion 复用提取与断言框架
```

### 前端请求校验（不发请求）

| 校验 | 位置 |
|---|---|
| 接口名 / 路径 / 参数 / 提取 / 断言 | `ApiDebugForm.vue:1385-1420` |
| SQL 单语句限制 | `ApiDebugForm.vue:796` `validateSqlSingleStatement`（配 `:789` `multiStatementInfo`） |
| DDL 高危提示（按钮转红） | `ApiDebugForm.vue:733` `isDdlStatement` |
| cURL 解析导入 | `ApiDebugForm.vue:1716` `parseCurl`（纯前端解析，无后端） |

---

## 四、请求参数 Tab 与对应能力

| Tab | 前端组件 | 后端支撑 |
|---|---|---|
| Header | `component/ParameterTable.vue`（`context="header"`） | `AbstractRequestExecutor.addHeaders()` `:845` |
| Cookie | `ParameterTable.vue`（`context="cookie"`） | `AbstractRequestExecutor.addCookies()` `:969`；环境 Cookie 覆盖提示见 `ParameterTable.vue:328-340` |
| Query | `ParameterTable.vue`（`context="query"`） | `AbstractRequestExecutor.buildUrl()` `:746` |
| 鉴权 | `ApiDebugForm.vue:230` + `AuthConfig` | `AbstractRequestExecutor.applyAuthConfig()` `:881`（NONE / BEARER / BASIC / API_KEY） |
| Body | `BodyCodeEditor.vue`（JSON/XML）+ `ParameterTable.vue`（form-data / urlencoded） | `AbstractRequestExecutor.buildRequestBody()` `:1056`、`buildFormDataBody()` `:1126`、`buildFormUrlEncodedBody()` `:1228` |
| SQL | `BodyCodeEditor.vue` `lang="sql"` | `SqlRequestExecutor.execute()` `:87` |
| 数据库 | `ApiDebugForm.vue:409` 内联连接表单 | `SqlRequestExecutor.resolveDbConnection()` `:313`、`ConnectionPoolManager.mergeDbConfig()` `:224` |
| 提取规则（HTTP） | `ExtractionTable.vue` | `DefaultExtractionExecutor` |
| 提取规则（SQL） | `SqlExtractionTable.vue` | `SqlRequestExecutor` 内提取段 |
| 断言（HTTP） | `AssertionTable.vue` | `DefaultApiAssertExecutor` |
| 断言（SQL） | `SqlAssertionTable.vue` | `SqlRequestExecutor` 内断言段 |
| 前置脚本 | `ScriptListPanel.vue` + `ScriptEditor.vue` | `script/ScriptExecutor.java:56`、`script/ScriptUtils.java`（md5/base64/uuid/mock/template…） |
| 后置脚本 | `ScriptListPanel.vue` | `script/ScriptExecutor.java:89` |
| Mock | `MockConfigPanel.vue` + `MockFieldTreeNode.vue` 等 | `MockController.java` `/mock/generate` `:32`、`/mock/previewSchema` `:41`<br>→ `MockServiceImpl.java:22/28/37` |
| 响应定义 | `ResponseSchemaPanel.vue` | 保存进 `ApiRequest.responseSchema`；校验 `SchemaValidator.java:51` |
| 响应示例 | `ApiResponseExamplesPanel.vue` | 落库 `ApiRequest.responseExamples`；导入 Swagger 时反推 Mock `ApiRequestServiceImpl.java:825/853` |

### 变量表达式辅助（`@` / `fn.` 触发）

| 功能 | 前端 | 后端 |
|---|---|---|
| 自定义函数联想 | `ExprSuggestInput.vue:58`、`ScriptEditor.vue:231` | `GET /api/customFunction/list` → `CustomFunctionController.java:38` |
| 数据模板联想 | `ExprSuggestInput.vue:59`、`ResponseSchemaPanel.vue:94`、`TemplateDataSelector.vue:43` | `GET /api/dataTemplate/list` → `DataTemplateController.java:49` |
| Mock 表达式生成 | `useMockDataForm.ts:323` | `POST /api/mock/generate` → `MockController.java:32` |
| 变量替换引擎 | — | `util/VariableReplacer.java` |

---

## 五、调试结果面板

| 展示项 | 前端 | 数据来源 |
|---|---|---|
| 状态条（状态码/耗时/大小/Content-Type） | `ApiDebugResult.vue:44-60` | `TestHttpResponse` 字段 |
| 实时响应 | `ResponseViewer.vue`（JSON 高亮 / HTML 预览 / 图片预览 / 下载） | `TestHttpResponse.bodyAsString`、`rawBody`、`responseBytes` |
| 请求头 / 请求体 / 响应头 | `ApiDebugResult.vue:165-181` | `TestHttpResponse.requestHeaders` / `requestBody` / `responseHeaders` |
| 断言结果 | `ApiDebugResult.vue:182` | `assertionResults`（`AssertResult`），含 SCHEMA 校验追加项 |
| 提取结果 | `ApiDebugResult.vue:199` | `extractionDetails` / `extractedVariables` |
| 变量追踪 | `ApiDebugResult.vue:212` | `VariableTrack`（来源、替换记录、未匹配变量） |
| 控制台日志 | `ApiDebugResult.vue:255` | `scriptConsoleLog`（`ScriptContext.ScriptAssertion`） |
| SQL 执行结果 | `ApiDebugResult.vue:92` | 响应头 `X-Sql-*` + body 数组 / `{affectedRows}` |
| SQL 结果导出 Excel / 复制 JSON·CSV | `ApiDebugResult.vue:466` / `:487` | 纯前端（xlsx 动态加载） |

> 结果模型：`backEnd/platform-automation/.../api/http/model/TestHttpResponse.java`（统一承载 HTTP 与 SQL 结果）。

---

## 六、接口用例（外层「用例列表」Tab）

| 功能 | 前端 | 前端 API 封装 | 后端接口 | 后端实现 |
|---|---|---|---|---|
| 用例列表 | `ApiDetailPanel.vue:19` + `ApiCaseList.vue:118` `refreshCases` | `getCases` | `GET /api/interface/cases?sourceId=` | `APIController.java:151`<br>→ `ApiRequestServiceImpl.java:458` |
| 保存为用例 | `ApiDebugForm.vue:33` → `index.vue:563` `handleSaveAsCase` | `saveCase` | `POST /api/interface/saveCase` | `APIController.java:141`<br>→ `ApiRequestServiceImpl.java:431` |
| 编辑用例（保存） | `ApiDetailPanel.vue:196` `handleCaseSave` | `saveApi` | `POST /api/interface/save` | `ApiRequestServiceImpl.java:155` |
| 调试用例 | `ApiDetailPanel.vue:216` `handleCaseSend` | `debug` | `GET /api/interface/debug?id=` | `ApiRequestServiceImpl.java:367` |
| 删除用例 | `ApiCaseList.vue:133` `confirmDeleteCase` | `deleteApi` | `GET /api/interface/deleteApi` | `ApiRequestServiceImpl.java:210` |
| 接口-用例关系树（供场景选用） | `ApiSourcePickerModal.vue:110` | `getInterfaceCaseTree` | `GET /api/interface/interfaceCaseTree` | `APIController.java:161`<br>→ `ApiRequestServiceImpl.java:468` |
| AI 生成用例 | `ApiDetailPanel.vue:24/39` → `AiGenerateChatModal.vue:148/152` | `api/MyApi/aiApiCase.ts` | `POST /api/ai/apiCase/generate`（SSE）<br>`POST /api/ai/apiCase/append`（SSE）<br>`POST /api/ai/apiCase/adopt`<br>`GET /api/ai/apiCase/records`<br>`GET /api/ai/apiCase/stream`<br>`POST /api/ai/apiCase/stop`<br>`POST /api/ai/apiCase/regenerate`<br>`POST /api/ai/apiCase/deleteRecord` | `ai/controller/AiApiCaseController.java:30`（`:38/56/72/85/94/106/116/134`）<br>→ `ai/service/AiApiCaseService.java` |

> 用例与接口同表：用例通过 `sourceDratId` 指回源接口；SQL 接口无「用例列表」Tab（`ApiDetailPanel.vue` 里 `v-if="!isSqlMode"`）。

---

## 七、页面内嵌的环境 / Mock / 导入能力

| 功能 | 前端 | 前端 API 封装 | 后端接口 | 后端实现 |
|---|---|---|---|---|
| 环境下拉加载 | `ApiDebugForm.vue:604`、`index.vue:157` | `getEnvList` | `GET /api/env/getEnvList?teamId=` | `EnvironmentController.java:47`<br>→ `EnvironmentServiceImpl` |
| 环境配置弹窗（页内打开） | `components/env-config/index.vue:558-561` | `saveOrUpdate` / `deleteEnvById` / `copyEnv` / `getEnvList` | `POST /api/env/saveOrUpdate`<br>`GET /api/env/delete`<br>`GET /api/env/copy`<br>`GET /api/env/getEnvList` | `EnvironmentController.java:37/57/67/47` |
| 数据库连接测试 | `env-config/index.vue:729`、`ApiDebugForm.vue` 测试连接按钮 | `testDbConnectionApi` | `POST /api/env/db/testConnection?envId=` | `EnvironmentController.java:79`<br>→ `EnvironmentServiceImpl.java:129`、`ConnectionPoolManager.java:54` |
| 全局参数（环境弹窗内） | `env-config/index.vue:548-554` | `getGlobalArgList` / `saveOrUpdateGlobalVar` / `deleteGlobalVarById` | `GET /api/globalVar/getGlobalArgList`<br>`POST /api/globalVar/saveOrUpdate`<br>`GET /api/globalVar/deleteById` | `GlobalEnvController.java:44/34/54` |
| 导入 Swagger / OpenAPI | `ApiListSide.vue:36-43` + `SwaggerImportModal.vue:101` | `importSwagger` | `POST /api/interface/importSwagger`（file 或 url） | `APIController.java:114`（含 URL 安全校验）<br>→ `ApiRequestServiceImpl.java:730` |
| 参数 FILE 类型上传 | `ParameterTable.vue:624` | `uploadFile` | `POST /api/file/upload` | `FileUploadController.java:46` |
| Mock 响应预览（含响应定义反推） | `MockConfigPanel.vue:159` | `previewResponseSchema` | `POST /api/mock/previewSchema` | `MockController.java:41` |

---

## 八、权限对照（`frontEnd/src/constants/permissions.ts`）

| 权限码 | 控制点 |
|---|---|
| `auto:api:view` | 树与用例查看、Mock 生成、所有 GET 查询接口 |
| `auto:api:create` | 新建目录/接口、复制接口、导入 Swagger、保存为用例 |
| `auto:api:update` | 保存接口/目录、编辑用例、拖拽排序 |
| `auto:api:delete` | 删除接口/目录/用例 |
| `auto:api:execute` | 调试 / 保存并调试 / 发送 / 尝试数据库连接 |
| `auto:env:*` | 环境配置弹窗（页面内嵌） |
| `auto:globalvar:*` | 全局参数 |
| `auto:function:view` | 自定义函数联想 |
| `auto:template:view` | 数据模板联想 |

后端全部通过 `@SaCheckPermission` 声明，团队上下文由请求头 `X-Team-Id`、项目上下文由 `X-Project-Id` 解析（`frontEnd/src/api/interceptor.ts:62-85`）。

---

## 九、关键目录索引

**前端**

```
frontEnd/src/views/apiManager/
├── index.vue                       页面容器：标签页、保存/调试编排、结果分发
├── component/
│   ├── ApiListSide.vue             左侧目录+接口树、拖拽、右键菜单
│   ├── ApiTabs.vue                 多标签页（含右侧关闭/右键菜单）
│   ├── ApiDetailPanel.vue          外层「调试 / 用例列表」Tab、用例抽屉、AI 生成入口
│   ├── ApiDebugForm.vue            请求编辑主表单（HTTP / SQL 双模式）
│   ├── ApiDebugResult.vue          调试结果面板
│   ├── ParameterTable.vue          Header/Cookie/Query/Form 通用参数表
│   ├── ExtractionTable.vue         HTTP 提取规则
│   ├── AssertionTable.vue          HTTP 断言
│   ├── SqlExtractionTable.vue      SQL 提取规则
│   ├── SqlAssertionTable.vue       SQL 断言
│   ├── ScriptListPanel.vue         前置/后置脚本列表
│   ├── ScriptEditor.vue            单条脚本编辑（函数联想）
│   ├── MockConfigPanel.vue         Mock 配置 + 预览
│   ├── MockFieldTreeNode.vue 等    响应字段树 / 规则编辑
│   ├── ResponseSchemaPanel.vue     响应定义
│   ├── ApiResponseExamplesPanel.vue 响应示例
│   ├── ResponseViewer.vue          响应体渲染（JSON/HTML/图片/下载）
│   ├── BodyCodeEditor.vue          Body / SQL 代码编辑器
│   ├── ExprSuggestInput.vue        ${} / @ / fn. 表达式联想输入
│   ├── ApiCaseList.vue             用例列表
│   └── SwaggerImportModal.vue      Swagger 导入
└── locale/zh-CN.ts, en-US.ts
frontEnd/src/api/MyApi/apiInterface.ts   接口/目录/用例/调试的 axios 封装
frontEnd/src/types/domain/api/            ApiRequest、SqlConfig、MockResponse 等类型
```

**后端**（`backEnd/platform-automation/src/main/java/com/mokatest/platform/demos/`）

```
api/controller/
├── APIController.java              /interface/*（页面主入口，全部 CRUD + 调试 + 用例 + 导入）
├── EnvironmentController.java      /env/*
├── GlobalEnvController.java        /globalVar/*
├── MockController.java             /mock/*
├── CustomFunctionController.java   /customFunction/*
├── DataTemplateController.java     /dataTemplate/*
├── FileUploadController.java       /file/*
└── ApiSceneController.java         /apiScene/debug（场景调试，非本页但复用执行器）
api/service/
├── ApiRequestService.java / impl/ApiRequestServiceImpl.java   API 全部业务编排
├── EnvironmentService.java / impl/EnvironmentServiceImpl.java
├── GlobalVarService.java / GlobalVarSupport.java              全局参数合并
├── MockService.java / impl/MockServiceImpl.java
├── ConnectionPoolManager.java                                 数据源池 + 连库测试
├── ApiStepExecutor.java                                       单步执行（场景复用）
└── ApiSceneDebugService.java                                  场景调试（含 SQL 步骤）
api/http/
├── executor/RequestExecutor.java + RequestExecutorFactory.java
├── executor/impl/AbstractRequestExecutor.java                 HTTP 执行主干（约 1500 行）
├── executor/impl/{Get,Post,Put,Delete,Patch}RequestExecutor.java
├── executor/impl/SqlRequestExecutor.java                      SQL 执行（JDBC）
├── extraction/impl/DefaultExtractionExecutor.java             提取
├── assertion/impl/DefaultApiAssertExecutor.java               断言
├── validation/SchemaValidator.java                            响应定义校验
├── config/OkHttpConfig.java                                   HTTP 客户端（代理/SSL/重试）
└── model/TestHttpResponse.java、VariableTrack.java            结果模型
api/script/ScriptExecutor.java, ScriptUtils.java               前后置脚本沙箱
api/domain/                                                     ApiRequest、SqlConfig、MockResponse…
api/mapper/                                                     MyBatis-Plus Mapper
util/VariableReplacer.java                                      ${var} 替换
ai/controller/AiApiCaseController.java                          AI 生成用例（SSE）
ai/service/AiApiCaseService.java
```

---

## 十、几点实现要点（便于对照阅读）

1. **一张表存目录、接口、用例**：`ApiRequest` 用 `apiNode`（`FOLDER`/`INTERFACE`）与 `sourceDratId`（用例指回源接口）区分三种角色，因此新建目录与新建接口共用一个 `/save`。
2. **双执行器分派**：`ApiRequestServiceImpl.debug()` 与 `debugByConfig()` 开头按 `apiType == SQL` 二选一，HTTP 走 `RequestExecutorFactory` 的 5 个执行器，SQL 走 `SqlRequestExecutor`。结果统一装进 `TestHttpResponse`，所以前端结果面板可以一套组件通吃。
3. **优先级链**：全局参数 < 环境变量 < 接口/步骤变量 < 提取变量，落地在 `GlobalVarSupport.mergeIntoRequest()` → `mergeEnvironmentConfig()` → `buildVariableContext()`。
4. **SQL 安全边界**：语句白名单 + 多语句拒绝 + DDL 前端红色按钮二次确认，拦截 `GRANT/REVOKE/CALL/LOCK/KILL/SHUTDOWN` 等。
5. **「调试」与「按配置调试」的区别**：`/debug` 先查库再执行，`/debugByConfig` 直接用前端传来的 `ApiRequest` 执行（不落库），后者被场景步骤编辑器和用例抽屉复用。
6. **保存 ≠ 发送**：`ApiDebugForm.vue:1414` `sendData()` 故意不重置 `originalData`、不清变更标记，避免「发送后直接关标签」导致改动静默丢失。
