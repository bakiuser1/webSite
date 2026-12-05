# Docker 语法速查手册

> 定位：**案头参考书**，不是教程。忘了语法就来翻。
> 用法：按"你想干什么"找到对应章节，命令里的注释就是语法说明。
> 配套：`docs/k8s-handbook.md` 的阶段 0 是练手任务，这本是查阅用的。

---

## 目录

- 1. 心中的地图：Docker 只管四样东西
- 2. `docker run` 参数全解（最核心的一章）
- 3. 容器的日常操作
- 4. 镜像操作
- 5. Dockerfile 语法
- 6. 数据卷
- 7. 网络
- 8. Docker Compose
- 9. 磁盘清理
- 10. 排错流程与退出码
- 11. 与 K8s 的概念对照
- 12. 高频易错清单

---

# 1. 心中的地图：Docker 只管四样东西

所有命令都是同一个句式：**`docker <对象> <动作>`**。忘了语法时先问自己"我在操作哪个对象"：

| 对象 | 是什么 | 动作 |
|---|---|---|
| 镜像 image | 只读模板（类比：类） | `pull` `build` `rmi` `tag` `save` |
| 容器 container | 运行中的进程（类比：实例） | `run` `stop` `rm` `logs` `exec` |
| 卷 volume | 持久化数据 | `volume create/ls/rm/inspect` |
| 网络 network | 容器互联 | `network create/ls/rm/inspect` |

例：`docker image ls` = `docker images`（新旧两种写法，等价）。

---

# 2. `docker run` 参数全解

句式：**`docker run [选项] 镜像名[:tag] [要执行的命令]`**

镜像后面可以跟命令，**覆盖镜像默认的启动命令**——这是很多人用了一年都没意识到的语法：

```bash
docker run --rm mysql:8.4 mysql -h db2 -uroot -e "select 1"
#                        ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^ 这整段是"命令"，不是镜像的一部分
# 镜像默认跑 MySQL 服务端；这里改成跑一次客户端
```

## 2.1 参数速查表

| 参数 | 含义 | 例子 | 坑 |
|---|---|---|---|
| `-d` | 后台运行 | `docker run -d nginx` | 后台了不等于成功了，要 `logs` 确认 |
| `--name <名>` | 给容器起名 | `--name web` | 同名容器已存在会报错；不起名会给随机名 |
| `-p <宿主>:<容器>` | 端口映射 | `-p 8080:80` | **方向是宿主:容器**，写反是第一大坑 |
| `-p <宿主IP>:宿主:容器` | 绑定到指定网卡 | `-p 127.0.0.1:8080:80` | 默认绑 0.0.0.0（所有网卡） |
| `-v <卷名或路径>:<容器路径>` | 挂载数据 | `-v dbdata:/var/lib/mysql` | 见第 6 章，坑很多 |
| `-e <K=V>` | 环境变量 | `-e MYSQL_ROOT_PASSWORD=root` | 值有空格要加引号 |
| `--env-file <文件>` | 批量注入 | `--env-file .env` | 每行一个 `K=V` |
| `--network <网络名>` | 加入网络 | `--network lab` | 不指定就在默认 bridge（没有 DNS） |
| `-it` | 交互式终端 | `-it ubuntu bash` | `-i` 交互 + `-t` 终端，调试必备 |
| `--rm` | 退出后自动删容器 | `--rm` | 一次性工具的标准配法 |
| `--restart <策略>` | 重启策略 | `--restart unless-stopped` | 见下表 |
| `-m <内存>` | 内存上限 | `-m 512m` | 超了会被 OOMKill（退出码 137） |
| `--cpus <数>` | CPU 上限 | `--cpus 1.5` | 1.5 表示最多一个半核 |
| `-w <路径>` | 工作目录 | `-w /app` | 相当于先 cd 再执行 |
| `-u <用户>` | 以什么用户跑 | `-u 1000` | 省略就用镜像里的默认用户（常是 root） |
| `--entrypoint <命令>` | 覆盖入口点 | `--entrypoint sh` | 见 5.3 ENTRYPOINT vs CMD |
| `--pull <策略>` | 拉镜像策略 | `--pull missing` | `always` = 每次都检查远程更新 |
| `-h <主机名>` | 容器主机名 | `-h db1` | 少用；容器名本身就是主机名 |
| `--link <容器名>` | 连接另一容器 | （已过时） | **别用**，用自定义网络代替 |

## 2.2 重启策略

| 值 | 行为 |
|---|---|
| `no` | 默认。挂了就挂了 |
| `on-failure[:最多N次]` | 非零退出码才重启 |
| `always` | 总是重启，包括手动 stop 后（daemon 重启时会再拉起） |
| `unless-stopped` | 总是重启，但**你手动 stop 的不会再拉起**（个人开发推荐这个） |

## 2.3 三种常见配方（记住这三套就够日常）

```bash
# 配方一：后台常驻服务
docker run -d --name db --restart unless-stopped \
  -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root \
  -v dbdata:/var/lib/mysql \
  mysql:8.4

# 配方二：一次性交互调试（进去看看）
docker run --rm -it --network lab mysql:8.4 sh

# 配方三：一次性执行命令（探针/工具）
docker run --rm --network lab mysql:8.4 \
  mysql -h db2 -uroot -proot -e "select 1;"
```

---

# 3. 容器的日常操作

```bash
# 查看容器
docker ps                        # 只看运行中的
docker ps -a                     # 包含已退出的（排错必用）
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"   # 干净的表格
docker ps -q                     # 只输出 ID（配合 xargs 批量操作）

# 日志
docker logs web                  # 全部日志
docker logs -f web               # 跟随输出（类似 tail -f）
docker logs --tail 100 web       # 只看最后 100 行
docker logs -t web               # 带时间戳
docker logs web 2>&1 | grep -i error   # 程序报错常在 stderr，2>&1 别忘

# 进容器
docker exec -it web sh           # 开一个新 shell（推荐，退出不影响容器）
docker exec web ls /app          # 不进交互，直接执行一条命令

# 拷文件（双向）
docker cp web:/etc/nginx/nginx.conf ./      # 容器 → 宿主机
docker cp ./app.jar web:/app/               # 宿主机 → 容器

# 生命周期
docker stop web && docker rm web  # 温和停止（发 SIGTERM）再删
docker rm -f web                  # 强制删（SIGKILL），数据卷不会删
docker start web                  # 重新启动已停止的容器（配置不变）
docker restart web

# 看状态
docker stats --no-stream          # 所有容器的 CPU/内存快照
docker top web                    # 容器里跑的进程
docker inspect web                # 全部元数据（JSON，很长）
```

## 3.1 `inspect` 常用取值模板

`docker inspect` 输出巨长，用 `--format` 直取你要的字段：

```bash
# 容器 IP（注意用 range，新版 docker 单 IP 字段可能是空的）
docker inspect web --format '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}'

# 在哪些网络里
docker inspect web --format '{{range $k, $v := .NetworkSettings.Networks}}{{$k}} {{end}}'

# 完整启动命令
docker inspect web --format '{{.Config.Cmd}}'

# 退出码和退出时间
docker inspect web --format '{{.State.ExitCode}} {{.State.FinishedAt}}'

# 挂载了什么
docker inspect web --format '{{range .Mounts}}{{.Source}} -> {{.Destination}}{{"\n"}}{{end}}'
```

## 3.2 `exec` 和 `attach` 的区别（坑）

| | `exec -it` | `attach` |
|---|---|---|
| 做什么 | 在容器里**新开**一个进程 | 附着到**主进程**的输入输出 |
| 退出后容器 | 继续活着 | **跟着死**（exit 会发给主进程） |

**日常 99% 用 `exec`**。`attach` 基本是历史遗留，忘了它。

---

# 4. 镜像操作

```bash
docker images                        # 列出本地镜像
docker images --format "table {{.Repository}}\t{{.Tag}}\t{{.Size}}"
docker pull nginx:1.27-alpine        # 拉镜像（不写 tag 默认 latest）
docker rmi nginx:1.26-alpine         # 删镜像（有容器在用时会被拒绝）
docker rmi -f nginx:1.26-alpine      # 强删（对应容器还在跑就别删）

docker tag kb-demo:1.0 myrepo/kb-demo:1.0   # 改名/打标签
docker push myrepo/kb-demo:1.0              # 推到仓库（需要先 docker login）

docker history kb-demo:1.0 --no-trunc       # 看镜像每一层是怎么来的

# 离线搬运（不走网络）
docker save -o kb.tar kb-demo:1.0 nginx:alpine   # 导出成 tar（可多个）
docker load -i kb.tar                            # 在另一台机器导入
```

**`save/load` 和 `pull/push` 的适用场景**：

- `pull/push`：走网络走仓库，两台机器都能上网时用
- `save/load`：打成文件搬——离线环境、U 盘拷贝、WSL 和宿主机之间倒腾

---

# 5. Dockerfile 语法

## 5.1 指令速查表

| 指令 | 作用 | 例子 |
|---|---|---|
| `FROM` | 基础镜像（必须是第一条） | `FROM eclipse-temurin:21-jre-alpine` |
| `WORKDIR` | 设置工作目录 | `WORKDIR /app`（目录不存在会自动建） |
| `COPY` | 从构建上下文拷文件进镜像 | `COPY target/app.jar app.jar` |
| `ADD` | COPY 的增强版（能解 tar、能下 URL） | **别用，统一用 COPY** |
| `RUN` | 构建时执行命令（产生新层） | `RUN mvn package -DskipTests` |
| `ENV` | 写死环境变量（进镜像，运行时可覆盖） | `ENV TZ=Asia/Shanghai` |
| `ARG` | 构建期参数（不进镜像） | `ARG VERSION=1.0` |
| `EXPOSE` | **声明**容器监听的端口（纯文档，不开端口） | `EXPOSE 8080` |
| `USER` | 以什么用户运行 | `USER 1000` |
| `VOLUME` | 声明匿名卷挂载点 | `VOLUME /data` |
| `ENTRYPOINT` | 容器固定的入口命令 | 见 5.3 |
| `CMD` | 容器默认命令（可被覆盖） | 见 5.3 |
| `HEALTHCHECK` | 健康检查 | 见 5.4 |

**`ENV` 和 `ARG` 的区别**：`ARG` 只在构建时存在（`docker build --build-arg VERSION=2.0` 传入），`ENV` 会固化到镜像里、容器运行时能读到。

## 5.2 一个带注释的完整示例（Java 多阶段构建）

```dockerfile
# ========== 第一阶段：构建 ==========
FROM maven:3.9-eclipse-temurin-25 AS build     # AS build 给这个阶段起名
WORKDIR /build
COPY pom.xml .                                 # 先只拷 pom
RUN mvn -B -q dependency:go-offline            # 装依赖（这层在代码不变时永远命中缓存）
COPY src ./src                                 # 再拷源码
RUN mvn -B -q clean package -DskipTests

# ========== 第二阶段：运行 ==========
FROM eclipse-temurin:25-jre-alpine             # 换一个更小的运行时镜像
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar  # 从第一阶段拷产物
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70"
EXPOSE 8080                                    # 纯声明，真正开端口靠 docker run -p
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
```

**分层缓存规则（构建提速的关键）**：Dockerfile 从上往下执行，**任何一层变了，它和它下面的所有层全部重建**。所以：

- 变化少的放上面（`COPY pom.xml` + 装依赖）
- 变化多的放下面（`COPY src` + 编译）

顺序写反的代价：改一行代码 = 重下所有 Maven 依赖。

## 5.3 ENTRYPOINT vs CMD（最经典的混淆）

| | ENTRYPOINT | CMD |
|---|---|---|
| 角色 | 固定的入口 | 默认的参数/命令 |
| `docker run 镜像 附加参数` 时 | 附加参数**追加**给它 | 被**替换**掉 |
| 覆盖方式 | `--entrypoint sh` | 镜像名后写新命令 |

三种典型组合：

```dockerfile
# 组合 1：ENTRYPOINT 定死命令，CMD 提供默认参数（最常用、最稳）
ENTRYPOINT ["java", "-jar", "app.jar"]
CMD ["--spring.profiles.active=prod"]
# docker run img                      → java -jar app.jar --spring.profiles.active=prod
# docker run img --spring.profiles.active=dev   → 参数被替换成 dev

# 组合 2：只有 CMD（灵活，适合通用镜像）
CMD ["nginx", "-g", "daemon off;"]
# docker run img sh                   → 整个换成 sh

# 组合 3：只有 ENTRYPOINT（命令绝不允许被覆盖，如 CLI 工具）
ENTRYPOINT ["curl"]
# docker run img https://example.com  → curl https://example.com
```

**另外注意 shell 形式和 exec 形式**：

```dockerfile
ENTRYPOINT java -jar app.jar          # shell 形式：包装成 sh -c，收不到 SIGTERM，PID 1 是 sh
ENTRYPOINT ["java", "-jar", "app.jar"]  # exec 形式：java 直接是 PID 1，能正常收信号
```

**统一用 exec 形式**（JSON 数组写法）。shell 形式的容器 `docker stop` 要等 10 秒才被强杀，就是因为信号传不到真正的进程。

## 5.4 HEALTHCHECK

```dockerfile
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD curl -fs http://localhost:8080/health || exit 1
```

| 参数 | 含义 |
|---|---|
| `--interval` | 每多久查一次 |
| `--timeout` | 单次超过几秒算失败 |
| `--start-period` | 启动宽限期（这段时间内失败不计入 retries） |
| `--retries` | 连续失败几次算 unhealthy |

状态在 `docker ps` 的 STATUS 列能看到：`Up 2 minutes (healthy)`。这是 Compose `depends_on: condition: service_healthy` 的前提。

## 5.5 .dockerignore（建在 Dockerfile 同目录）

```
target/
node_modules/
*.log
.git
.env          # 密钥类文件千万别进镜像
```

作用有两个：构建快（上下文小）、**防泄密**（`.env` 不写进去就进不了镜像）。

---

# 6. 数据卷

## 6.1 三种挂载方式

| 方式 | 写法 | 数据实际存放 | 性能 | 用途 |
|---|---|---|---|---|
| 命名卷 | `-v mydata:/var/lib/mysql` | Docker 管理的目录 | 快 | **数据库等持久数据（默认选它）** |
| 绑定挂载 | `-v /home/zhaoh/html:/usr/share/nginx/html` | 你指定的目录 | 慢（尤其 WSL 挂 /mnt/d） | 开发时改代码即时生效 |
| 匿名卷 | `-v /var/lib/mysql`（只写容器路径） | Docker 随机分配 | 快 | 少用，删容器后成孤儿 |

**大坑：挂载会覆盖容器内目录**。`-v myconf:/etc/nginx` 会把镜像里 `/etc/nginx` 原有的文件全部"盖住"（看起来像丢了）。正确做法是挂到专用子目录，或先准备完整目录再挂。

## 6.2 卷的操作

```bash
docker volume ls                        # 列出所有卷
docker volume inspect dbdata            # 看某个卷的详情（真实路径在 Mountpoint）
docker volume rm dbdata                 # 删卷（有容器在用会被拒绝）
docker volume prune                     # 删掉所有没人用的卷（匿名卷重灾区）
```

## 6.3 备份与恢复（记住这个套路）

```bash
# 备份：起一个一次性容器，同时挂卷和当前目录，打包
docker run --rm -v dbdata:/data -v $(pwd):/backup alpine \
  tar czf /backup/dbdata-backup.tar.gz -C /data .

# 恢复：反向操作
docker run --rm -v dbdata:/data -v $(pwd):/backup alpine \
  tar xzf /backup/dbdata-backup.tar.gz -C /data
```

套路就是"一次性容器 + 同时挂源和目标"。这个模式在 K8s 时代照样用（Job + 两个挂载）。

## 6.4 WSL 环境的特别提醒

在 WSL 里用 Docker 时，绑定挂载 Windows 的盘要写 `/mnt/d/...`：

```bash
docker run --rm -v /mnt/d/code/html:/usr/share/nginx/html nginx:alpine
```

**能用，但慢 5–10 倍**（跨文件系统）。正式项目代码放 WSL 内部（`~/code`），只把 `/mnt/d` 用于临时倒文件。

---

# 7. 网络

## 7.1 三种内置网络

| 网络 | 特点 | 用途 |
|---|---|---|
| `bridge`（默认） | 有 NAT，**没有 DNS** | 单个容器对外服务 |
| `host` | 直接用宿主机网络栈，无隔离、性能好 | 特殊性能场景 |
| `none` | 完全没网络 | 构建镜像、安全测试 |

## 7.2 自定义网络（容器互联的正确姿势）

```bash
docker network create lab              # 建网络（自动带 DNS）
docker network inspect lab             # 看里面有谁（名字 + IP）
docker network connect lab web         # 把已在跑的容器加进来
docker network disconnect lab web      # 移出
docker network rm lab                  # 删（里面还有容器时会被拒绝）
```

规则一句话：**同一自定义网络里，容器名 = 主机名**。默认 bridge 里这条不成立。

一个容器可以同时在多个网络里（`connect` 可多次），相当于一块网卡接多个交换机。

## 7.3 端口发布和 `EXPOSE` 的关系

- `EXPOSE`（Dockerfile 里）：纯声明，什么也不做
- `-p 8080:80`（run 时）：真正把宿主机 8080 转发到容器 80，**没写 -p 外面就进不来**

数据库类容器建议**不写 -p**，只在网络内部互访，更安全。

---

# 8. Docker Compose

定位：**把多容器 + 网络关系写进一个 YAML**，一条命令起停整套。

## 8.1 命令

```bash
docker compose up -d          # 后台起整套
docker compose up -d db       # 只起一个服务（及其依赖）
docker compose down           # 停掉并删容器（默认保留卷）
docker compose down -v        # 连卷一起删（数据也没了，慎用）
docker compose ps             # 看这套服务
docker compose logs -f db     # 跟某个服务的日志
docker compose exec db sh     # 进容器（等价 docker exec -it）
docker compose restart db     # 重启一个服务
docker compose build          # 重新构建有 build: 的服务
docker compose up -d --build  # 改完代码重新构建并滚动替换（最常用）
```

## 8.2 services 字段速查

```yaml
services:
  app:
    image: kb-demo:1.0              # 用现成镜像
    build: ./services/demo          # 或者：现场构建（二者选一）
    ports:
      - "8080:8080"                 # 宿主:容器
    environment:
      - SPRING_PROFILES_ACTIVE=docker
      - DB_HOST=${DB_HOST}          # ${} 从 .env 文件或环境变量来
    volumes:
      - ./config:/app/config        # 绑定挂载（相对路径只能这里能用）
      - appdata:/app/data           # 命名卷（对应下面顶层 volumes）
    depends_on:
      db:
        condition: service_healthy  # 不写 condition 只保证启动顺序，不保证可用
    networks:
      - backend
    restart: unless-stopped
    command: ["--spring.profiles.active=prod"]   # 覆盖 CMD
    healthcheck:                    # service_healthy 的判断依据
      test: ["CMD", "curl", "-fs", "http://localhost:8080/health"]
      interval: 5s
      retries: 10

  db:
    image: mysql:8.4
    environment:
      MYSQL_ROOT_PASSWORD: root
    volumes:
      - dbdata:/var/lib/mysql
    networks:
      - backend

networks:
  backend:                          # 所有列在这的服务同名同网，可互访

volumes:
  dbdata:                           # 声明命名卷
  appdata:
```

`.env` 文件（和 compose.yaml 同目录）：

```
DB_HOST=db
```

## 8.3 两个高频坑

1. **`depends_on` 不带 `condition: service_healthy` 等于没等**。你的应用还是会比数据库就绪早。
2. **`down -v` 会删掉命名卷**。测试环境图省事用它，**但凡有真实数据就绝对别敲**。

---

# 9. 磁盘清理

先看再删，按危险等级递增：

```bash
docker system df                              # 看各类对象占了多少空间

docker container prune                        # 删已停止的容器        （安全）
docker network prune                          # 删没人用的网络        （安全）
docker image prune                            # 删悬空镜像（无 tag）  （安全）
docker image prune -a                         # 删所有未被容器使用的镜像（会删掉你 build 的！）
docker volume prune                           # 删没人用的卷          （数据没了！）
docker system prune                           # 上面前四条的组合      （不含卷）
docker system prune -a --volumes              # 全清                  （核弹，慎用）
```

个人建议：**卷永远手动删**（`docker volume rm 指定名字`），从来不用 `prune --volumes`。磁盘满了 99% 是镜像层堆的，清镜像就够。

---

# 10. 排错流程与退出码

## 10.1 容器一启动就退出（最高频问题）

```bash
docker ps -a                              # 找到它，看 STATUS 和 EXIT CODE
docker logs <容器名>                       # 看它死前说了什么
docker inspect <容器名> --format '{{.State.ExitCode}} {{.State.Error}}'
```

退出码含义：

| 退出码 | 含义 | 常见原因 |
|---|---|---|
| 0 | 正常退出 | 一次性任务跑完了（job 类容器这是对的） |
| 1 | 应用报错 | 看日志：配置错、依赖连不上、代码异常 |
| 126 | 命令不可执行 | 权限问题、入口命令写错 |
| 127 | 命令找不到 | ENTRYPOINT/CMD 里的程序名拼错 |
| 137 | 被 SIGKILL | **内存超限（-m 设小了）或 docker kill** |
| 125 | docker 自己的错 | 参数错、名字冲突等 |

**看到 137 先查内存**：`docker inspect x --format '{{.HostConfig.Memory}}'`（0 表示没限制）。

## 10.2 连不上容器里的服务（第二高频）

按顺序查，八成停在第 2 步：

```bash
# 1. 容器活着吗？
docker ps --filter name=web

# 2. 进容器里自己能通吗？（绕过端口映射和防火墙）
docker exec -it web curl -s http://localhost:80

# 3. 映射方向对吗？
docker port web            # 输出 "80/tcp -> 0.0.0.0:8080" 表示宿主 8080 → 容器 80

# 4. 另一个容器能通吗？（测网络）
docker run --rm --network lab curlimages/curl -s http://web:80
```

第 2 步通、第 4 步不通 → 网络选错了（不在同一个自定义网络）。
第 2 步就不通 → 应用自己的问题（没监听、监听在 127.0.0.1 而不是 0.0.0.0）。

**"监听 127.0.0.1" 是个隐形坑**：容器里的 127.0.0.1 是容器自己，从外面进来的连接到不了它。应用要监听 0.0.0.0。

## 10.3 删不掉的容器/镜像

```bash
docker rm -f <容器名>                       # 容器删不掉九成是还在跑
docker rmi -f <镜像>                        # 镜像删不掉九成是有容器（包括停止的）在用
```

---

# 11. 与 K8s 的概念对照（为学习 K8s 铺路）

| Docker 世界 | K8s 世界 | 差别 |
|---|---|---|
| `docker run -d --restart unless-stopped` | Deployment | K8s 保证副本数；docker 只管单容器自愈 |
| 自定义网络 + 容器名互访 | Service + DNS | 同一套思想；K8s 多了负载均衡到多副本 |
| `-p 8080:80` | Service NodePort / Ingress | K8s 不在"容器"上打洞，而是独立的转发层 |
| `-v dbdata:/var/lib/mysql` | PV / PVC | K8s 把"卷"和"申请卷"分成两个对象 |
| Dockerfile HEALTHCHECK | 探针（liveness/readiness） | K8s 拆成三种，语义更细 |
| `docker compose up` | `kubectl apply` + 声明式 | compose 是命令式；K8s 是"声明期望状态" |
| `--env-file` | ConfigMap / Secret | K8s 把配置也做成了 API 对象 |
| `docker rm -f` 后容器没了 | Pod 删了会被重建 | **最大思维差异**：K8s 的 Pod 是耗材 |

**迁移期最容易犯的错**：把"运维单个容器"的习惯带进 K8s——手动进 Pod 改文件、手动重启某个"容器"。K8s 的世界是"改声明，让控制器帮你做"。

---

# 12. 高频易错清单（最后过一遍）

1. **`-p` 方向反了**：`-p 80:8080` 是宿主 80 → 容器 8080。症状：服务起了但浏览器打不开。
2. **用 `latest` 标签**：回滚不了、缓存陷阱（本地有 latest 就不拉新的）。**个人镜像永远打具体版本号**。
3. **挂载覆盖目录**：`-v conf:/etc/nginx` 盖掉镜像原有配置。挂到专用子目录。
4. **删容器 = 数据没了**（没挂卷）。数据库必须 `-v`。
5. **`exec` 和 `attach` 混用**：`attach` 退出会带死容器。用 `exec`。
6. **默认 bridge 里用容器名互访**：解析不了。要 `network create`。
7. **应用监听 127.0.0.1**：外部永远连不上，要监听 0.0.0.0。
8. **Dockerfile 层顺序写反**：源码 COPY 放前面，改一行代码重装全部依赖。
9. **ENTRYPOINT 用 shell 形式**：`docker stop` 要干等 10 秒。用 JSON 数组形式。
10. **`down -v` 手滑**：命名卷数据全没。手别快。
11. **WSL 里挂 `/mnt/d` 跑正式项目**：慢 5–10 倍。代码放 WSL 内部。
12. **看到 137 就去翻日志**：日志里什么都没有（进程是被内核杀的）。先查内存限制。
