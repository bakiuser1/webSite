# 我的网站

这是一个前后端分离的个人网站，当前包含登录、个人中心、工具、AI 助手和笔记模块；后端采用 Spring Cloud 多模块工程。

> 本地开发环境中，MinIO 位于 `D:\Applications\minio`，其余基础组件由 Docker 提供。

## 项目结构

```
webSite/
├── backend/                 # Spring Cloud 多模块（父 POM 在这里）
│   ├── pom.xml              # 父 POM：统一管理版本（Spring Boot / Cloud / 模块版本）
│   ├── common/              # 公共模块（纯 Java 库，不依赖 Spring）
│   │   └── src/main/java/com/website/common/
│   │       ├── result/      # Result、ResultCode（统一响应）
│   │       ├── exception/   # BizException（业务异常）
│   │       ├── entity/      # SysUser（共享实体）
│   │       ├── dto/         # LoginRequest / RegisterRequest / LoginResponse / UserVO / 改密码·头像 DTO
│   │       └── util/        # RsaUtil（RSA 加密）
│   ├── gateway/             # 网关（Spring Cloud Gateway，端口 8080）
│   │   └── ... filter/AuthGlobalFilter.java（登录凭证校验过滤器，读 Redis）
│   ├── auth/                # 登录 + 个人中心模块（Spring Boot + JPA，端口 8081）
│   │   └── ... controller/AuthController.java（/login、/register、/me、/change-password、/avatar）
│   ├── file/                # 图床模块（Spring Boot + MinIO，端口 8082）
│   │   └── ... controller/FileController.java（/api/v1/file/upload）
│   └── ai/                  # AI 助手 + 笔记模块（Spring AI / JPA / Elasticsearch，端口 8083）
└── frontend/                # Vue3 + Vite + TS + Pinia + Router + axios（端口 5173）
    └── src/
        ├── views/           # HomeView、LoginView、RegisterView、ProfileView（个人中心）
        ├── api/             # http.ts（axios 封装）、auth.ts
        ├── stores/          # user.ts（Pinia）
        └── router/          # index.ts
```

## 技术栈与版本

- Java 25、Spring Boot 3.5.6、Spring Cloud 2025.0.1、Spring Cloud Gateway
- Spring Data JPA + MySQL 8、Redis（登录凭证存储）、RSA 加密 + BCrypt 密码加密、MinIO（图床与 AI 文件）
- Spring AI（OpenAI 兼容协议）+ Elasticsearch（对话检索）
- Vue 3 + Vite 6 + TypeScript + Pinia + Vue Router + axios

> 依赖版本统一在 `backend/pom.xml` 的 `<dependencyManagement>` 里管理，子模块不写版本号。

## 环境要求

- JDK 25（`D:\App\java\java25`）、Maven 3.9+、Node 18+、MySQL 8、Redis、Elasticsearch（Docker）、MinIO（Windows 二进制）

## 启动步骤

### 1. 建数据库

先确保本地 MySQL 在跑，然后建库（库名 `website`，可自行改，改完同步 `auth` 的 `application.yml`）：

```bash
docker exec mysql mysql -uroot -proot \
  -e "CREATE DATABASE IF NOT EXISTS website DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

### 2. 启动后端（按模块分别启动）

```bash
cd backend

# 先装 common 到本地仓库（父工程一起 install 也行）
mvn -pl common install -DskipTests

# 起 auth（8081）
mvn -pl auth spring-boot:run

# 另开终端，起 gateway（8080）
mvn -pl gateway spring-boot:run

# file（8082）和 ai（8083）也分别启动；或先打包后使用 scripts/start-all.ps1
```

如果各模块 jar 已经准备好，推荐直接使用 PowerShell 一键启动：

```powershell
cd D:\workBuddyCache\webSite\backend
mvn clean install -DskipTests
powershell -ExecutionPolicy Bypass -File D:\workBuddyCache\webSite\scripts\start-all.ps1
```

`start-all.ps1` 会复用已经监听的 MySQL、Redis、Elasticsearch 和 MinIO，不会重复启动它们。

> 注意：Maven 默认用 `JAVA_HOME`。你机器上 `JAVA_HOME` 指向 Java 8，需临时切到 25：
> `export JAVA_HOME=/mnt/d/App/java/java25`（WSL）或 PowerShell `$env:JAVA_HOME='D:\App\java\java25'`。
> 首次会下载依赖，需要联网、耗时几分钟。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

浏览器打开 `http://localhost:5173`。首页右上角有「登录」按钮，点击进入登录页。

### 工具箱

只启动前端即可访问 [工具箱](http://localhost:5173/tools)。工具无需登录，输入和图片均在浏览器中处理。切换工具会保留当前输入，刷新或离开工具箱后清空。可以收藏带 `tool` 参数的地址直接打开某个工具。

| 工具 | 用法 |
|---|---|
| [JSON 格式化](http://localhost:5173/tools?tool=json) | 校验、缩进或压缩，保留长整数和字段顺序。大段输出自动切换为纯文本显示 |
| [编码转换](http://localhost:5173/tools?tool=encoding) | 转换 UTF-8 文本与 Base64，或对单个 URL 参数值进行编解码 |
| [文本整理](http://localhost:5173/tools?tool=text) | 统计字符、汉字和行数，按行去空白、去重或排序 |
| [图片压缩](http://localhost:5173/tools?tool=image) | 拖入、粘贴或选择 JPG、PNG、WebP，调整画质和最长边后导出 WebP 或白底 JPEG。动图只保留首帧 |
| [Cron 转换](http://localhost:5173/tools?tool=cron) | 解读或生成定时表达式 |
| [时间计算器](http://localhost:5173/tools?tool=time) | 时间加减、秒级或毫秒级时间戳互转 |

在 `frontend` 目录运行 `npm test` 可验证 JSON、编码和文本处理逻辑。测试使用 Node.js 22.6+ 的原生 TypeScript 支持。

### 4. 先注册再登录（或用 curl 验证）

```bash
# 注册
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"test","password":"123456","nickname":"测试"}'

# 登录（返回 token）
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"test","password":"123456"}'
```

> 接口走网关 `8080`（`/api/v1/auth/**` 由网关转发到 auth 服务 8081），不是直连 8081。
>
> **Windows PowerShell 注意**：上面的 `curl -d '{"username":...}'` 是 bash 写法。PowerShell 5.1 里单引号内的双引号会被吞掉导致 JSON 变形（报 40000），请改用：
> ```powershell
> Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/v1/auth/login `
>   -ContentType 'application/json' -Body (@{username='test';password='123456'} | ConvertTo-Json)
> ```

## 接口约定

| 方法 | 路径 | 说明 | 是否鉴权 |
|---|---|---|---|
| POST | `/api/v1/auth/register` | 注册 | 否 |
| POST | `/api/v1/auth/login` | 登录，返回登录凭证（RSA 加密的用户信息） | 否 |
| POST | `/api/v1/auth/logout` | 注销当前登录凭证 | 是 |
| POST | `/api/v1/auth/refresh` | 刷新令牌（预留） | 否 |
| GET | `/api/v1/auth/me` | 当前用户资料 | 是 |
| POST | `/api/v1/auth/change-password` | 修改密码 | 是 |
| POST | `/api/v1/auth/avatar` | 更新头像 URL | 是 |
| POST | `/api/v1/file/upload` | 上传图片（图床），multipart | 是 |

AI 模块接口统一以 `/api/v1/ai` 开头，包含模型配置、会话与流式聊天、附件、文件生成、笔记/分组、笔记提炼和对话重建索引。

统一响应结构：`{ "code": 0, "message": "成功", "data": { ... } }`，`code != 0` 即为失败。

认证方案：登录时把用户实体序列化后经 **RSA 加密**得到登录凭证（token），并以 `token → 用户JSON` 存入 **Redis**（TTL 24h）；网关的 `AuthGlobalFilter` 对白名单之外的所有路径从 Redis 读取并校验凭证，命中后把 `X-User-Id`、`X-User-Name` 透传给下游。注销接口会删除 Redis 中的当前凭证。

图床方案：`file` 模块用 MinIO 存储图片，`/api/v1/file/upload` 上传后返回可公开访问的 URL；头像上传走「前端 → file 拿 URL → auth 存 URL」两步。

## 关键配置

| 项 | 位置 | 说明 |
|---|---|---|
| 端口 | `gateway` 8080 / `auth` 8081 / `file` 8082 / `ai` 8083 / `frontend` 5173 | 各自 `application.yml` / `vite.config.ts` |
| 数据库 | `auth` 的 `spring.datasource` | 默认 `root/root`，库 `website`；**端口 3307**（本机原生 MySQL 占用 3306） |
| Redis | `spring.data.redis`（gateway 与 auth 连同一个实例） | 登录凭证存储，默认 `localhost:6379` |
| MinIO | `file` 的 `minio.*` 配置 | 默认 `localhost:9000`，账号 `minioadmin/minioadmin`，桶 `website`（公共读）；**以 Windows 二进制运行**（Docker 镜像源拉不到，二进制位于 `D:\Applications\minio\minio.exe`，数据在 `D:\minio-data`） |
| AI 文件存储 | `ai` 的 `minio.*` 配置 | 默认使用 MinIO 的 `ai-files` 桶 |
| Elasticsearch | `ai` 的 `spring.elasticsearch.uris` | 默认 `http://localhost:9200`，用于对话全文检索 |
| 凭证有效期 | `auth.token.ttl` | 默认 24h（毫秒）；RSA 密钥每次启动生成 |
| 建表 | `ddl-auto: update` | 仅开发期；上线改 `validate` + Flyway/Liquibase |

## 第二阶段（可选，尚未实现）

- 接入注册中心（Nacos），网关路由从写死 `uri` 改为 `lb://website-auth`
- `/api/v1/auth/refresh` 的刷新令牌逻辑（access + refresh 双令牌）

## 常见问题

1. **auth 报 `Access denied for user 'root'@'localhost'`** —— 本机原生 MySQL 占了 3306，应用连到它了；确认 `spring.datasource.url` 端口是 **3307**（Docker MySQL），且原生 MySQL 未被误用。
2. **网关启动报 `Consider defining a bean of type 'com.website.common.util.RsaUtil'`** —— 检查 `AuthConfig` 里 `rsaUtil` Bean 是否在扫描路径内、`spring-boot-starter-data-redis-reactive` 依赖是否已加。
2. **auth 启动连不上数据库** —— 确认 MySQL 已起、库 `website` 已建、账号密码正确。
3. **前端登录报 401** —— 凭证过期（Redis TTL 已到）或 Redis 里凭证不存在；注意 Redis 重启会导致所有已签发凭证失效。
4. **`mvn` 报 Java 版本错** —— 见上文「启动步骤」里切 `JAVA_HOME` 到 25 的说明。
