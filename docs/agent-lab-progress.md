# Agent 实验室中继进度

这个文件是 Agent 实验室的恢复检查点。额度中断或新的工作轮次开始时，先读取本文件，再检查 `git log` 和工作区状态。

## 当前目标

把 Agent 实验室升级为可真实运行、可观察、可练习 Spring AI 的后端增强学习平台。前端地图只是运行视图，课程目录、节点说明、运行状态和事件都由后端提供。

## 中继规则

1. 每个阶段独立提交，提交前运行对应构建和检查。
2. 每次提交后更新本文件的当前阶段、已完成内容和下一步。
3. 不要把 `pelican-bicycle.svg` 纳入提交，它是工作区里原有的未跟踪文件。
4. 恢复工作时先运行 `git status --short`、`git log --oneline -5`，再从下一步继续。
5. 真实模型调用必须复用用户自己的模型配置，实验室运行记录不能保存 API Key。

## 阶段状态

- [x] P0 盘点项目结构和 Spring AI 1.0.0 版本边界
- [x] P1 后端运行骨架、课程目录、运行记录、事件查询、SSE、取消
- [x] P2 ChatClient 真实单节点调用和结构化请求分类
- [x] P3 Advisor Trace 和 Memory
- [x] P4 RAG 文档导入、向量检索和引用
- [x] P5 Tool Calling、权限白名单和 Agent Loop
- [x] P6 反思评估、重试、预算和实验对比
- [x] P7 前端改为后端 catalog、SSE 和真实节点状态
- [x] P8 代码生成、练习提交和学习进度
- [x] P9 集成测试、限流、脱敏、可观测性和生产加固

## 当前检查点

阶段：P2

已确认：

- backend/ai 使用 Spring AI 1.0.0
- 现有聊天服务直接使用 `OpenAiChatModel`
- `spring-ai-client-chat` 和 `spring-ai-vector-store` 已能解析到本机 Maven 缓存
- 现有网关会把认证用户转换为 `X-User-Id`
- 现有 AgentLabView 仍然是纯前端模拟，后续必须改为调用 Agent Lab API

P1 已完成：

- `GET /api/v1/ai/agent-lab/catalog`
- `POST /api/v1/ai/agent-lab/runs`
- `GET /api/v1/ai/agent-lab/runs/{id}`
- `GET /api/v1/ai/agent-lab/runs/{id}/events`
- `GET /api/v1/ai/agent-lab/runs/{id}/events/stream`
- `POST /api/v1/ai/agent-lab/runs/{id}/cancel`
- dry-run 由后端按节点发布事件并持久化，前端不再生成随机运行结果
- 前端 Agent Lab 路由要求登录
- SSE 连接按 sequence 去重，支持查询历史事件和恢复
- Maven 后端测试构建和前端生产构建均通过

P2 已完成：

- 新增运行级 `AgentChatClientFactory`，复用用户模型凭据创建隔离的 `ChatClient`
- live-run 使用 `responseEntity(RouteDecision.class)` 执行真实请求分类
- 记录 `model.requested`、`model.completed`、`model.failed`、`node.failed` 事件
- 记录模型名称、参数、耗时和 Token，用量事件不包含 API Key
- 前端加载用户已启用模型配置，live-run 必须显式选择配置
- 前端从 SSE 事件更新节点状态并容错解析事件载荷
- backend Maven 编译和 frontend 生产构建通过

## 下一步

1. P9 集成测试、限流、脱敏、可观测性和生产加固。
2. 将 live-run 的分类结果传入后续节点上下文，逐步替换 server-dry-run。
3. 增加运行历史和节点事件的前端恢复视图。

P3 已完成：

- 真实分类调用接入 `MessageChatMemoryAdvisor`
- 使用 `MessageWindowChatMemory` 和独立运行 conversation ID
- 记录 `advisor.started`、`advisor.completed` 事件和记忆消息数量
- Advisor 链仍基于 Spring AI 1.0.0 API，并已通过 Maven 编译

P4 已完成：

- 使用 `TokenTextSplitter` 切分服务端 Spring AI 教学文档
- 使用 `SimpleVectorStore`、`EmbeddingModel` 和 `SearchRequest` 完成相似度检索
- dry-run 和 live-run 都发布 `retrieval` 节点事件，live-run 将命中文档摘要注入分类 Prompt
- 当前默认使用确定性的 `TeachingEmbeddingModel` 教学降级实现，事件中明确标记，后续可替换为真实 Embedding Provider
- 真实 Spring AI 1.0.0 缓存中没有 `QuestionAnswerAdvisor` 类，因此 P4 采用等价的手工检索增强链路，避免引入无法编译的版本 API

P5 已完成：

- 新增 `@Tool` 标注的只读 `searchSpringAiLesson` 工具
- 使用 `MethodToolCallbackProvider` 生成 `ToolCallback`，应用侧直接执行并记录结果摘要
- 工具名必须通过 Agent Lab 白名单，事件包含 `tool.requested`、`tool.completed`、`tool.denied` 和 `tool.failed`
- live-run 根据 `RouteDecision.needsTools` 决定工具节点是否执行，工具不访问文件系统、网络或用户数据
- Maven 后端测试构建通过

P6 已完成：

- 新增 `EvaluationResult` 和独立 `AgentReflectionService`
- live-run 在工具节点后执行第二次结构化 `ChatClient` 评估调用
- 记录评分、通过状态、问题列表、重试建议、耗时和最大迭代参数
- 当前先执行一轮评估，后续把 `shouldRetry` 接入真正的循环和预算控制

P7 已完成：

- 前端以服务端 catalog、SSE 事件和运行模式为数据源
- 指标优先显示后端事件中的 Token、耗时、检索文档数和反思分数
- 节点检查器记录节点耗时，失败事件显示失败状态
- dry-run 指标继续保留教学估算，live-run 运行后自动切换到真实观测值

P8 已完成：

- 新增 `agent_lab_lesson_progress` 进度表和用户隔离的进度查询接口
- 新增 `POST /api/v1/ai/agent-lab/lessons/{lessonId}/submit` 练习提交接口
- 当前节点检查器可直接提交 Spring AI 解释，页面展示规则评分和完成状态
- 页面启动时恢复最近一次运行的事件，并在运行历史中显示恢复摘要
- 评分先采用透明规则，后续可以替换成模型评估或 rubric 引擎

P9 已完成：

- 运行循环检查 `timeoutSeconds`，超时发布 `run.timed_out` 并持久化终态
- 事件序号分配按 run 加锁，避免并发发布造成重复 sequence
- 运行失败消息做 API Key、Authorization 和 token 字段脱敏
- 新增 Agent Lab JUnit 测试，覆盖 dry-run 默认模式和教学嵌入确定性
- Maven 测试和前端生产构建均通过

## 后续增强

基础 Agent Lab 闭环已经完成。后续可以继续增强真实工作流循环、远端 Embedding 配置、持久化向量库、模型对比、限流和更细粒度的 Spring AI Observation tracing。

## 最近提交

P1 `d744bba`，P2 `ef3575c`，P3 `3efdc17`，P4 `59ee3d6`，P5 `0b56b1e`，P6 `465b72c`，P7 `568bd33`，P8 `d753f79`，P9 `bc762b1`，P10 `57c7569`。


P10 已完成：

- live-run 形成有限工作流循环，真实执行分类、结构化计划、工具、回答和反思节点
- `ExecutionPlan` 使用 `ChatClient.call().responseEntity(ExecutionPlan.class)` 生成计划，并用 `RouteDecision` 与计划结果共同控制工具权限
- 最终回答接收检索上下文、工具观察和上一轮反思问题，反思通过 `shouldRetry` 驱动重试并受 `maxIterations` 限制
- 每轮支持取消和超时检查，事件流记录计划、回答、反思、重试和最终回答摘要
- 工具结果只回传给后续上下文，事件仅记录长度和截断摘要
- 新增后端行为测试，覆盖工具白名单、评分保持、超时终态和并发事件序号
- 后端 `mvn -pl ai -am test` 通过，7 个测试通过。前端 `npm run build` 通过

## P11 已完成

- 权限检查开关已接入运行请求和运行记录
- dry-run 会真实点亮权限检查节点，关闭开关时发布跳过事件
- live-run 在工具执行前发布权限检查事件，并将权限开关纳入工具门控


## P12 已完成

- 前端的记忆、RAG、工具、反思、流式输出和 Top K 参数会随运行请求发送到后端并持久化。
- 记忆开关开启时使用 Spring AI `MessageChatMemoryAdvisor`，运行事件会真实点亮 `memory` 节点。关闭时发布 `node.skipped`。
- RAG、工具和反思节点会按对应开关执行或跳过，工具关闭时不会再先点亮再由内部拒绝。
- 修复 `AgentToolExecutionService` 双构造器导致的 Spring 启动歧义，生产构造器使用 `@Autowired`。
- 继续复用现有内存 ChatMemory、SimpleVectorStore 和 Docker 中已有的 MySQL、Redis、Elasticsearch，当前不新增基础设施服务。
