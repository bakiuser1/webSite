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
- [ ] P2 ChatClient 真实单节点调用和结构化请求分类
- [ ] P3 Advisor Trace 和 Memory
- [ ] P4 RAG 文档导入、向量检索和引用
- [ ] P5 Tool Calling、权限白名单和 Agent Loop
- [ ] P6 反思评估、重试、预算和实验对比
- [ ] P7 前端改为后端 catalog、SSE 和真实节点状态
- [ ] P8 代码生成、练习提交和学习进度
- [ ] P9 集成测试、限流、脱敏、可观测性和生产加固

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

## 下一步

1. P2 新增 `AgentChatClientFactory`，复用 `ModelConfigService.resolve(...)` 创建运行级 ChatClient。
2. 先实现请求分类节点，用 `.call().entity(RouteDecision.class)` 做真实模型调用。
3. 记录模型请求、结构化响应、Token 和错误事件。
4. 运行 `mvn -pl ai -am test` 和 `npm run build`，提交 P2。

## 最近提交

P1 提交前待写入。
