# Kubernetes 动手手册（跟着敲版）

> 环境：Windows 11 + WSL2 + Docker Desktop + kind
> 用法：**从任务 0.1 开始，一条一条敲，一条一条对**。看完不敲等于没学。
> 全文所有命令都假设你在 WSL 终端里执行（不是 PowerShell）。

---

## 怎么用这本手册

每个任务都是同一个格式，四行看完就动手：

```
任务 x.y  标题（预计耗时）
  敲 →  复制这段命令
  看 →  你的屏幕应该出现这些内容（示例，数字会不一样）
  卡 →  不对劲时翻到附录 A 对应编号
  记 →  一句话原理，做完再看
```

**三条纪律**：

1. 每个任务都要真的敲一遍，包括那些"看起来很简单的"。
2. 「看」这一栏的示例输出要和你的真实输出对一下。对不上别往下走，后面会连环错。
3. 卡住超过 10 分钟，去附录 A 查，别自己瞎试。

## 进度表

| 阶段 | 内容 | 耗时 | 完成 |
|---|---|---|---|
| **-1** | **装环境（WSL2 / Docker / 镜像加速 / JDK）** | **65 分钟 + 1 次重启** | ☐ |
| 0 | Docker 热身（4 个任务） | 50 分钟 | ☐ |
| 1 | 起一个 3 节点集群（6 个任务） | 40 分钟 | ☐ |
| 2 | 第一个应用跑起来（7 个任务） | 45 分钟 | ☐ |
| 3 | 升级、回滚、制造故障（5 个任务） | 50 分钟 | ☐ |
| 4 | 让外部访问进来（5 个任务） | 40 分钟 | ☐ |
| 5 | 把自己的 Java 服务搬上去（6 个任务） | 90 分钟 | ☐ |
| 6 | 有状态数据（3 个任务） | 40 分钟 | ☐ |
| 7 | 一键重建（1 个任务） | 20 分钟 | ☐ |

建议分 4 天：阶段 -1 单独一天（要重启），阶段 0–1 一天，2–3 一天，4–7 一天。

---

# 阶段 -1 装环境（只需做一次）

**你机器现在的真实状态**：

| 东西 | 状态 |
|---|---|
| Docker / Docker Desktop | **未安装** |
| WSL Linux 发行版 | **未安装** |
| 虚拟化（VT-x / Hyper-V） | 已开启（可以直接装） |
| JDK | 已有 25.0.5 LTS 和 27，但 `JAVA_HOME` 指向 Java 8 |
| Node / Maven | 已安装 |

做完这一阶段，`docker run` 才有的跑。

## 任务 -1.1 确认虚拟化（2 分钟）

**敲**（PowerShell）

```powershell
(Get-CimInstance Win32_ComputerSystem).HypervisorPresent
```

**看**：`True`。

`False` 的话要去 BIOS 开 VT-x / SVM，否则 WSL2 装不上。

## 任务 -1.2 装 WSL2 和 Ubuntu（20 分钟，中途要重启）

**敲**（**以管理员身份**打开 PowerShell：开始菜单搜 PowerShell → 右键 → 以管理员身份运行）

```powershell
wsl --install -d Ubuntu
```

**看**：开始下载并提示"即将重启"。**重启电脑**。

重启后 Ubuntu 会自动弹出一个窗口，让你设置用户名和密码：

- 用户名：全小写，比如 `zhaoh`
- 密码：输入时不显示任何字符，这是正常的，输完按回车

**验证**（PowerShell）

```powershell
wsl -l -v
```

```
  NAME      STATE           VERSION
* Ubuntu    Running         2
```

**`VERSION` 必须是 2**。是 1 的话执行 `wsl --set-version Ubuntu 2`。

**卡** → 附录 A-0

**记**：WSL2 的内存和 Windows 是共享的，装完 Docker 后要回去做任务 1.2 限制上限。

## 任务 -1.3 装 Docker Desktop（20 分钟）

**敲**：浏览器打开

```
https://www.docker.com/products/docker-desktop/
```

点 **Download for Windows**，下载 `Docker Desktop Installer.exe`，双击安装。

安装时**勾选 "Use WSL 2 instead of Hyper-V"**（默认就是勾上的）。

装完重启电脑，然后打开 Docker Desktop，接受协议、跳过登录（可以不登录），等左下角鲸鱼图标变绿。

**开启 WSL 集成**：右上角齿轮 → Resources → WSL Integration → 打开 `Ubuntu` 的开关 → Apply & restart。

**验证**（在 **WSL 终端**里执行，不是 PowerShell）

```bash
docker version
docker run --rm hello-world
```

**看**：`docker version` 末尾有 `Server: Docker Engine - Community`；`hello-world` 打印 `Hello from Docker!`。

**卡** → 附录 A-2

> **关于安装路径**：Docker Desktop 默认装到 `C:\Program Files\Docker`（约 1.5G）。按你"应用装 D 盘"的习惯本该改，但 Docker Desktop 改安装目录容易出兼容问题，官方也不建议。**我的建议是保留默认路径**，把真正占空间的镜像数据挪到 D 盘（下一个任务）。如果你坚持要装 D 盘，告诉我，我给你换一种装法（用 WSL 里直接装 docker engine，不用 Docker Desktop 图形界面）。

## 任务 -1.4 把镜像数据挪到 D 盘（5 分钟）

镜像和容器数据默认在 `C:\Users\zhaoh\AppData\Local\Docker\wsl`，跑几个镜像就几个 G。你 C 盘只剩 81G，必须挪。

**敲**：Docker Desktop → 右上角齿轮 **Settings** → **Resources** → **Advanced** → **Disk image location** → 改成

```
D:\docker
```

点 **Apply & restart**。

**看**：`D:\docker` 下出现 `DockerDesktopWSL` 目录；Docker 重启后 `docker run --rm hello-world` 仍然正常。

**卡** → 附录 A-14

## 任务 -1.5 认得你的 JDK（5 分钟）

你机器上有三个 JDK，但命令行一直用的是 8：

```powershell
Get-ChildItem D:\App\java              # java8 / java25 / java27
java -version                          # 显示 1.8，因为 JAVA_HOME 指向 java8
```

**不要改系统 `JAVA_HOME`**——你那个 Java 8 的老项目会崩。按项目单独指定：

- **IDEA**：File → Project Structure → SDKs → `+` → Add JDK → 选 `D:\App\java\java25`
- **命令行临时切换**（WSL 里）：`export JAVA_HOME=/mnt/d/App/java/java25`

**记**：Java 25 是 LTS，用它足够，不需要再装 JDK 21。后面 Spring Boot 项目统一用 25。

## 任务 -1.6 给 Docker 配镜像加速（5 分钟，必做）

Docker Hub 在无代理环境下**拉不动镜像**。不配这个，阶段 0 的第一个 `docker run nginx` 就会卡死在拉镜像上。

**敲**：Docker Desktop → 右上角齿轮 **Settings** → **Docker Engine**，把 JSON 改成（在已有内容上追加 `registry-mirrors` 一项，别整段替换掉原有配置）：

```json
{
  "builder": {
    "gc": {
      "defaultKeepStorage": "20GB",
      "enabled": true
    }
  },
  "experimental": false,
  "registry-mirrors": [
    "https://docker.1panel.live",
    "https://docker.m.daocloud.io"
  ]
}
```

点 **Apply & restart**。

**看**（WSL 里验证）

```bash
docker info | grep -A3 "Registry Mirrors"
docker run --rm hello-world
```

**看**：`Registry Mirrors` 列出两个地址；`hello-world` 几秒内跑完。

**卡** → 附录 D-2（镜像仓全挂了怎么办）

**记**：`registry-mirrors` 只是 Docker Hub 的拉取代理，不影响 `kind load` 加载本地镜像，也不影响 ghproxy 下载 YAML。

## 任务 -1.7 阶段验收

全部打勾才进阶段 0：

- [ ] `wsl -l -v` 显示 Ubuntu，VERSION 是 2
- [ ] WSL 里 `docker run --rm hello-world` 成功
- [ ] `docker info` 能看到 Registry Mirrors 两行地址
- [ ] `D:\docker` 目录已生成（镜像数据在 D 盘）
- [ ] 知道自己的 JDK 25 在 `D:\App\java\java25`
- [ ] 打开过 Docker Desktop 并让它处于运行状态

**下一步**：先去阶段 1 的**任务 1.2** 把 WSL 内存上限设了（不然 WSL 会吃掉一半内存），再回来做阶段 0。

---

# 阶段 0 Docker 热身

Docker 忘干净也没关系，这四个任务做完全想起来。

## 任务 0.1 跑起第一个容器（5 分钟）

**敲**

```bash
docker run -d --name web -p 8080:80 nginx:alpine
docker ps
```

**看**

```
CONTAINER ID   IMAGE          COMMAND                  STATUS         PORTS                  NAMES
a1b2c3d4e5f6   nginx:alpine   "/docker-entrypoint.…"   Up 3 seconds   0.0.0.0:8080->80/tcp   web
```

浏览器打开 `http://localhost:8080`，看到 "Welcome to nginx!"。

**卡** → 附录 A-1（打不开）

**记**：`-p 宿主端口:容器端口`，方向写反是新手第一个坑。

## 任务 0.2 改掉页面内容（5 分钟）

**敲**

```bash
docker exec -it web sh
echo "<h1>hello kb</h1>" > /usr/share/nginx/html/index.html
exit
```

**看**：刷新浏览器，页面变成 hello kb。

接着把容器删了重起：

```bash
docker rm -f web
docker run -d --name web -p 8080:80 nginx:alpine
```

**看**：刷新浏览器，**又变回 Welcome to nginx 了**。

**记**：容器里的改动只在可写层，删容器就没了。这是后面"数据必须挂卷"的原因。

## 任务 0.3 让数据活过容器（10 分钟）

**敲**

```bash
docker volume create dbdata
docker run -d --name db -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=kb \
  -v dbdata:/var/lib/mysql mysql:8.4
sleep 30 && docker logs --tail 5 db
```

**看**：日志最后出现 `ready for connections`。

现在建一张表，然后杀掉容器重建：

```bash
docker exec -it db mysql -uroot -proot kb -e "create table t(id int); insert into t values(1);"
docker rm -f db
docker run -d --name db -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root \
  -v dbdata:/var/lib/mysql mysql:8.4
sleep 30
docker exec -it db mysql -uroot -proot kb -e "select * from t;"
```

**看**：还能查到 `1`。数据活下来了。

**记**：卷在宿主机上，容器只是挂载它。容器是"一次性"的，卷不是。

## 任务 0.4 让两个容器互相访问（10 分钟）

**敲**

```bash
docker network create lab
docker run -d --name db2 --network lab -e MYSQL_ROOT_PASSWORD=root mysql:8.4
sleep 30
docker run --rm --network lab mysql:8.4 \
  mysql -h db2 -uroot -proot -e "select 'connected' as result;"
```

**看**

```
+-----------+
| result    |
+-----------+
| connected |
+-----------+
```

注意 `-h db2` —— 用的是**容器名**，不是 IP。

再试一下不在同一网络里：

```bash
docker run --rm mysql:8.4 mysql -h db2 -uroot -proot -e "select 1;"
```

**看**：报 `Unknown MySQL server host 'db2'`。

**记**：同一个自定义网络里，容器名就是主机名。这条规则就是后面 K8s Service 的雏形。

## 阶段 0 过关检查

- [ ] 能说清 `-p 8080:80` 哪个是宿主、哪个是容器
- [ ] 亲手验证过"删容器数据会丢"和"挂卷数据不丢"
- [ ] 亲手验证过"同网络能用容器名互访，跨网络不行"

三条都做过了再往下。没做的话，后面所有报错你都会误判成 K8s 的问题。

---

# 阶段 1 起一个 3 节点集群

## 任务 1.1 确认 Docker 能用（2 分钟）

**敲**

```bash
docker version
docker run --rm hello-world
free -g
nproc
```

**看**

- `docker version` 末尾有 `Server: Docker Engine - Community`
- `hello-world` 打印 `Hello from Docker!`
- `free -g` 的 total 至少 10
- `nproc` 至少 8

**卡** → 附录 A-2（连不上 daemon）

## 任务 1.2 给 WSL 设内存上限（5 分钟）

不设的话 WSL 会吃掉一半内存，后面和 IDEA、浏览器抢资源，表现为"莫名其妙卡死"。

**敲**（在 PowerShell 里，不是 WSL）

```powershell
notepad C:\Users\zhaoh\.wslconfig
```

粘贴：

```ini
[wsl2]
memory=12GB
processors=10
swap=8GB
swapFile=D:\\wsl\\swap.vhdx
```

保存后在 **PowerShell** 执行：

```powershell
wsl --shutdown
```

等 10 秒，重新打开 WSL 终端。

**看**

```bash
free -g
```

total 变成 11 或 12（不是 16 或 31）就对了。

**卡** → 附录 A-3（配置不生效）

## 任务 1.3 装三个命令行工具（10 分钟）

> 本手册已按"无代理环境"改写过下载地址（2026-11 实测）。为什么改、怎么换别的源，见附录 D。

**敲**

```bash
# kubectl（dl.k8s.io 国内直连可达，不用换）
KUBECTL_VERSION=$(curl -L -s https://dl.k8s.io/release/stable.txt)
curl -LO "https://dl.k8s.io/release/${KUBECTL_VERSION}/bin/linux/amd64/kubectl"
sudo install -o root -g root -m 0755 kubectl /usr/local/bin/kubectl

# kind（官方下载站被墙，套一层 ghproxy 中转）
curl -Lo ./kind https://ghproxy.net/https://github.com/kubernetes-sigs/kind/releases/download/v0.27.0/kind-linux-amd64
chmod +x ./kind && sudo mv ./kind /usr/local/bin/kind

# helm（官方安装脚本在被墙的 raw.githubusercontent 上，别用；
# 直接从 get.helm.sh 下二进制，它是 Azure CDN，国内可达）
curl -fsSL -o /tmp/helm.tgz https://get.helm.sh/helm-v3.16.3-linux-amd64.tar.gz
tar -zxf /tmp/helm.tgz -C /tmp
sudo mv /tmp/linux-amd64/helm /usr/local/bin/helm
```

**看**

```bash
kubectl version --client   # 有 Client Version 即可
kind --version             # kind version 0.27.0
helm version               # v3.16.3
```

**卡** → 附录 A-4（下载失败）、附录 D（换中转源）

**记**：`kubectl` 只是客户端，它连的是集群的 API Server，本身不跑任何东西。

## 任务 1.4 起集群（10 分钟）

先确认 80 端口没被占（Windows 上 IIS、迅雷、某些游戏会占）。

**敲**（PowerShell）

```powershell
Get-NetTCPConnection -LocalPort 80 -State Listen -ErrorAction SilentlyContinue
```

**看**：没有任何输出 = 空闲，直接进行下一步。

有输出（会显示 LocalAddress、OwningProcess）说明真被占了：

```powershell
# 看 PID 1234 是谁
Get-Process -Id 1234
# 确认是不需要的进程后关掉
Stop-Process -Id 1234 -Force
```

> **别用 `netstat -ano | findstr :80`**：它会把"你连出去访问别人网站"的出站连接也匹配进来（那些行的远程地址是 :80），看起来一大片全是误报。判断占用只看**本地端口** 80 且状态 LISTENING，`Get-NetTCPConnection -LocalPort 80` 就是精确按本地端口查的。

**敲**（回到 WSL，在项目根目录 `~/code/webSite` 或你放代码的地方）

```bash
mkdir -p infra/k8s
cat > infra/k8s/kind-cluster.yaml <<'EOF'
kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
name: kb
nodes:
  - role: control-plane
    kubeadmConfigPatches:
      - |
        kind: InitConfiguration
        nodeRegistration:
          kubeletExtraArgs:
            node-labels: "ingress-ready=true"
    extraPortMappings:
      - containerPort: 80
        hostPort: 80
        protocol: TCP
      - containerPort: 443
        hostPort: 443
        protocol: TCP
  - role: worker
  - role: worker
EOF

kind create cluster --config infra/k8s/kind-cluster.yaml
```

**看**（第一次要拉镜像，2–5 分钟）

```
Creating cluster "kb" ...
 ✓ Ensuring node image (kindest/node:v1.32.x) 🖼
 ✓ Preparing nodes 📦 📦 📦
 ✓ Writing configuration 📜
 ✓ Starting control-plane 🕹️
 ✓ Installing CNI 🔌
 ✓ Installing StorageClass 💾
Set kubectl context to "kind-kb"
```

验证：

```bash
kubectl get nodes
```

```
NAME                STATUS   ROLES           AGE   VERSION
kb-control-plane    Ready    control-plane   60s   v1.32.x
kb-worker           Ready    <none>          40s   v1.32.x
kb-worker2          Ready    <none>          38s   v1.32.x
```

**三个都 Ready 才继续。** 有一个 NotReady 就等 30 秒再看。

**卡** → 附录 A-5（起不来）

## 任务 1.5 装两个必备组件（10 分钟）

> 2026-11-26 修正：kind 自带 StorageClass（`standard`）和 local-path provisioner，**不需要手动装**。本手册早先版本的"装 local-path-provisioner"步骤是错的——装了反而会造成双默认 StorageClass + 镜像拉不动卡死，已在实战中踩过。

**敲**

```bash
# 地址套了 ghproxy.net 中转（原始地址在被墙的 GitHub 上）。
# 如果某个 ghproxy 突然失效，去附录 D 换一个中转源，把前缀换掉即可。

# 1) Ingress Controller：没有它，Ingress 写了也没人干活
kubectl apply -f https://ghproxy.net/https://raw.githubusercontent.com/kubernetes/ingress-nginx/main/deploy/static/provider/kind/deploy.yaml

# 2) metrics-server：kubectl top 和 HPA 需要
kubectl apply -f https://ghproxy.net/https://github.com/kubernetes-sigs/metrics-server/releases/latest/download/components.yaml
kubectl -n kube-system patch deployment metrics-server --type=json \
  -p='[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'
```

**看**

```bash
kubectl get pods -n ingress-nginx     # controller Running
kubectl get sc                        # standard (default)——kind 自带的
sleep 60 && kubectl top nodes         # 有 CPU/MEMORY 两列数字
```

`kubectl top` 第一次可能要等 1 分钟才出数据，正常。

**卡** → 附录 A-6（Pod 状态不对）；Pod 是 `ImagePullBackOff` 的话直接看 **附录 D-4**（集群内拉镜像不走宿主机的加速，要用 pull-image.sh 搬）

## 任务 1.6 删掉重建一次（15 分钟，必做）

这不是浪费时间，这是**确认你真的会装，而不是碰巧装上了**。这一步把任务 1.5 也一起做完——一条脚本从零到全绿，以后集群搞乱就用它一键重来。

**敲**（整段粘贴，在 `infra/` 所在目录执行）

```bash
cat > infra/rebuild.sh <<'EOF'
#!/usr/bin/env bash
set -e
GH=https://ghproxy.net/
CLUSTER=kb

map_mirror() {
  case "$1" in
    registry.k8s.io/*) echo "k8s.m.daocloud.io/${1#registry.k8s.io/}" ;;
    quay.io/*)         echo "quay.m.daocloud.io/${1#quay.io/}" ;;
    *)                 echo "docker.m.daocloud.io/${1#docker.io/}" ;;
  esac
}

echo "==> 1/6 删除旧集群"
kind delete cluster --name "$CLUSTER" || true

echo "==> 2/6 创建新集群"
kind create cluster --config infra/k8s/kind-cluster.yaml
kubectl wait --for=condition=Ready nodes --all --timeout=300s

echo "==> 3/6 装两个组件（清单走中转；StorageClass kind 自带，不用装）"
kubectl apply -f "${GH}https://raw.githubusercontent.com/kubernetes/ingress-nginx/main/deploy/static/provider/kind/deploy.yaml"
kubectl apply -f "${GH}https://github.com/kubernetes-sigs/metrics-server/releases/latest/download/components.yaml"
kubectl -n kube-system patch deployment metrics-server --type=json \
  -p='[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'

echo "==> 4/6 镜像：宿主机只下载一次，再导入每个节点（3 倍提速）"
for IMG in $(kubectl get pods -A -o jsonpath='{range .items[*]}{range .spec.containers[*]}{.image}{"\n"}{end}{end}' | sort -u); do
  M=$(map_mirror "$IMG")
  echo "镜像：$IMG"
  docker pull "$M" >/dev/null
  docker tag "$M" "$IMG"
  for N in $(kind get nodes --name "$CLUSTER"); do
    docker save "$IMG" | docker exec --privileged -i "$N" \
      ctr --namespace=k8s.io images import - >/dev/null
  done
done

echo "==> 5/6 删掉卡在 Pending 的 Pod，让它们用本地镜像重新调度"
kubectl delete pods -A --field-selector=status.phase=Pending || true

echo "==> 6/6 等一分钟，验证"
sleep 60
kubectl get nodes
kubectl top nodes
EOF
chmod +x infra/rebuild.sh
./infra/rebuild.sh
```

**看**：一路绿到 `kubectl top nodes` 出 CPU/MEMORY 两列数字。耗时主要在第 4 步镜像下载（网络高峰会慢，走的是 DaoCloud 镜像）。

**卡** → 附录 A-6 / D-4 / D-5

**记**：集群是可抛弃的。搞乱了就 `./infra/rebuild.sh`，不要试图修复一个你已经看不懂的集群。

## 补充：重启电脑后连不上集群（connection refused）

kind 的"节点"是 Docker 容器，**电脑重启后 Docker Desktop 不自动启动**的话，集群就整个不存在了，`kubectl` 会报 `connection refused 127.0.0.1:xxxxx`。

处理顺序：

```bash
# 1. 启动 Docker Desktop（开始菜单），等左下角鲸鱼变绿
# 2. 看 kind 容器回来了没有（它们会随 Docker 自动重启）
docker ps -a | grep kb-
# 3. 有 Up 的容器 → 集群还在，等 1 分钟后 kubectl get nodes
#    没有容器   → 集群被删了，./infra/rebuild.sh 重建
```

**一劳永逸**：Docker Desktop → Settings → General → 勾上 **Start Docker Desktop when you sign in**，以后开机它自己起，集群随 Docker 自动恢复（约 1 分钟）。

## 阶段 1 过关检查

- [ ] `kubectl get nodes` 三个 Ready
- [ ] `kubectl get pods -n ingress-nginx` 有 Running 的 controller
- [ ] `kubectl get sc` 里 `standard` 带 `(default)`（kind 自带，不用手动装）
- [ ] 自己删过并重建过一次集群

---

# 阶段 2 第一个应用跑起来

## 任务 2.1 一行命令起个 Pod（3 分钟）

**敲**

```bash
kubectl run web --image=nginx:1.27-alpine --port=80
kubectl get pods
```

**看**

```
NAME   READY   STATUS    RESTARTS   AGE
web    1/1     Running   0          8s
```

**记**：`kubectl run` 是命令式创建，和 `docker run` 一个思路。生产不用它，但调试很方便。

## 任务 2.2 看它到底跑在哪（5 分钟）

**敲**

```bash
kubectl get pod web -o wide
kubectl get pod web -o yaml | head -40
```

**看**：`-o wide` 多出 IP 和 NODE 两列，比如 `10.244.1.5  kb-worker`。

**记**：Pod 有 IP，但这个 IP 会随 Pod 重建而变。所以后面要用 Service。

## 任务 2.3 进容器里看看（3 分钟）

**敲**

```bash
kubectl exec -it web -- sh
ls /usr/share/nginx/html
exit
```

**看**

```
50x.html  index.html
```

**卡** → 附录 A-7（exec 报错）

**记**：`kubectl exec` 和 `docker exec` 完全一样，只是前面多了个"找到这个 Pod 在哪个节点、哪个容器"的过程。

## 任务 2.4 让浏览器访问到它（3 分钟）

**敲**

```bash
kubectl port-forward pod/web 8080:80
```

**看**

```
Forwarding from 127.0.0.1:8080 -> 80
```

**另开一个终端**，浏览器打开 `http://localhost:8080`，看到 nginx 欢迎页。

按 Ctrl+C 停止转发。

**记**：`port-forward` 走的是 kubectl 到 apiserver 再到 kubelet 的隧道，只在你本机有效，适合调试，不是正式对外方式。

## 任务 2.5 删了它，看会发生什么（3 分钟）

**敲**

```bash
kubectl delete pod web
kubectl get pods
```

**看**：`No resources found`。**它没回来。**

**记**：裸 Pod 没人管，删了就没了。这是它和 Deployment 的根本区别。

## 任务 2.6 用 Deployment 起 3 个（5 分钟）

**敲**

```bash
cat > web.yaml <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata:
  name: web
spec:
  replicas: 3
  selector:
    matchLabels:
      app: web
  template:
    metadata:
      labels:
        app: web
    spec:
      containers:
        - name: nginx
          image: nginx:1.27-alpine
          ports:
            - containerPort: 80
          resources:
            requests: { cpu: 50m, memory: 64Mi }
            limits:   { cpu: 200m, memory: 128Mi }
EOF

kubectl apply -f web.yaml
kubectl get pods -l app=web
```

**看**

```
NAME                   READY   STATUS    RESTARTS   AGE
web-6b7c8d9f4a-2xj9k   1/1     Running   0          10s
web-6b7c8d9f4a-8m2lp   1/1     Running   0          10s
web-6b7c8d9f4a-qz7vt   1/1     Running   0          10s
```

**卡** → 附录 A-8（`selector does not match template labels`）

**记**：Pod 名字里那串乱码是 ReplicaSet 的哈希。`Deployment → ReplicaSet → Pod` 三层，你只写最上面一层。

## 任务 2.7 杀掉一个，看它自己回来（5 分钟）

这个任务要**开两个终端**，一个看，一个动手。

**敲**（终端 A：一直挂着观察）

```bash
kubectl get pods -l app=web -w
```

**敲**（终端 B：删掉一个）

```bash
# 先看一眼现在有哪三个，把其中任意一个名字复制下来
kubectl get pods -l app=web
```

然后删（把 `<粘贴一个Pod名>` 换成你复制的那个，例如 `web-6b7c8d9f4a-2xj9k`）：

```bash
kubectl delete pod <粘贴一个Pod名>
```


**看**：终端 A 里那个 Pod 变成 `Terminating` 消失，**紧接着冒出一个新名字的 Pod**，状态 `ContainerCreating → Running`。总数永远是 3。

看完在终端 A 按 Ctrl+C 退出 `-w`。

**记**：这就是"控制器循环"。它在不停地比较"我要 3 个"和"实际几个"，差一个就补一个。你删的不是"服务"，是"一个副本"。

## 阶段 2 过关检查

- [ ] 能解释为什么删裸 Pod 它不回来，删 Deployment 的 Pod 会回来
- [ ] 用过 `port-forward` 在浏览器里看到服务
- [ ] 亲眼见过 `-w` 窗口里 Pod 被替换的过程

---

# 阶段 3 升级、回滚、制造故障

这四个任务做完，你对 K8s 的信任和怀疑都会建立起来。

## 任务 3.1 升级版本（5 分钟）

**先做一步**：新版本的镜像要先搬进集群（否则新 Pod 卡在 ImagePull，rollout 十分钟后报 `exceeded its progress deadline`）：

```bash
./infra/pull-image.sh nginx:1.26-alpine
```

**敲**

```bash
kubectl set image deployment/web nginx=nginx:1.26-alpine
kubectl rollout status deployment/web
```

**看**

```
Waiting for deployment "web" rollout to finish: 1 out of 3 new replicas have been updated...
...
deployment "web" successfully rolled out
```

**卡** → 报 `exceeded its progress deadline`：滚动更新卡住了，**第一反应看新 Pod 状态**（`kubectl get pods -l app=web`，九成是 ImagePullBackOff，镜像没搬）。搬完镜像后删掉 Pending 的 Pod，更新会自动续上：

```bash
kubectl delete pod -l app=web --field-selector=status.phase=Pending
kubectl rollout status deployment/web
```

**记**：滚动更新是默认行为——新 Pod 起来一个，旧 Pod 才走一个，服务不断。以后**每次 `set image` 换新版本前，先把镜像 `pull-image.sh` 进集群**——这是受限网络环境的固定仪式。

## 任务 3.2 回滚（5 分钟）

**敲**

```bash
kubectl rollout history deployment/web
kubectl rollout undo deployment/web
kubectl rollout status deployment/web
```

**看**：`history` 里有两行 revision，`undo` 之后回到 1.27。

**记**：能回滚的前提是**镜像有明确的版本号**。用 `latest` 就回滚不了——K8s 分不清两个 latest 是不是同一个东西。

## 任务 3.3 制造 CrashLoopBackOff（8 分钟）

**敲**

```bash
kubectl run crash --image=busybox --restart=Always -- sh -c 'echo 我要挂了; exit 1'
sleep 45
kubectl get pod crash
```

**看**

```
NAME    READY   STATUS             RESTARTS      AGE
crash   0/1     CrashLoopBackOff   3 (20s ago)   45s
```

现在学会看"上一个死掉的容器"：

```bash
kubectl logs crash --previous
kubectl describe pod crash | tail -15
```

**看**：`--previous` 打印出 `我要挂了`；`describe` 的 Events 里有 `Back-off restarting failed container`。

**记**：`CrashLoopBackOff` 不是错误类型，是**重启策略的退避**（重启间隔越来越长）。真正的错误在 `--previous` 的日志里。

清理：

```bash
kubectl delete pod crash
```

## 任务 3.4 制造 OOMKilled（8 分钟）

**敲**

```bash
kubectl run oom --image=busybox --restart=Never --limits=memory=32Mi -- \
  sh -c 'dd if=/dev/zero of=/dev/shm/fill bs=1M count=100'
sleep 20
kubectl get pod oom
kubectl describe pod oom | grep -A3 "Last State"
```

**看**

```
    Last State:     Terminated
      Reason:       OOMKilled
      Exit Code:    137
```

**记**：**看到 137 就是被 SIGKILL 杀的，优先怀疑内存**。容器内存有 Cgroup 硬上限，超了内核直接杀，应用日志里不会有任何提示——所以"日志正常但进程消失"时，先查 `describe` 而不是翻日志。

清理：

```bash
kubectl delete pod oom
```

## 任务 3.5 制造探针失败（8 分钟）

**敲**

```bash
kubectl patch deployment web --type=json -p='[
  {"op":"add","path":"/spec/template/spec/containers/0/readinessProbe",
   "value":{"httpGet":{"path":"/not-exist","port":80},"periodSeconds":5}}
]'
sleep 20
kubectl get pods -l app=web
```

**看**：Pod 状态是 `Running`，但 `READY` 列变成 `0/1`。

```
NAME                   READY   STATUS    RESTARTS
web-xxx-2xj9k          0/1     Running   0
```

**记**：`Running` 不等于"能用"。**只有 Ready 的 Pod 才会被 Service 转发流量**。这个区别是后面"服务 502"的最常见原因。

恢复：

```bash
kubectl patch deployment web --type=json -p='[
  {"op":"remove","path":"/spec/template/spec/containers/0/readinessProbe"}
]'
sleep 20 && kubectl get pods -l app=web
```

## 阶段 3 过关检查

- [ ] 做过一次滚动更新并成功回滚
- [ ] 见过 `CrashLoopBackOff` 并用 `--previous` 看到真实日志
- [ ] 见过 `OOMKilled` + 退出码 137
- [ ] 见过 `0/1 Running`（探针失败但进程没死）

---

# 阶段 4 让外部访问进来

## 任务 4.1 建一个 Service（5 分钟）

**敲**

```bash
cat > svc.yaml <<'EOF'
apiVersion: v1
kind: Service
metadata:
  name: web-svc
spec:
  selector:
    app: web
  ports:
    - port: 80
      targetPort: 80
EOF

kubectl apply -f svc.yaml
kubectl get svc web-svc
kubectl get endpoints web-svc
```

**看**

```
NAME      TYPE        CLUSTER-IP     PORT(S)   AGE
web-svc   ClusterIP   10.96.12.34    80/TCP    5s

NAME      ENDPOINTS                                AGE
web-svc   10.244.1.5:80,10.244.2.6:80,10.244.2.7:80   5s
```

**关键**：`endpoints` 里必须有 3 个 IP。**空的就说明没接上**，后面所有"访问不通"都从这里开始查。

**卡** → 附录 A-9（endpoints 为空）

**记**：`selector` 匹配的是 **Pod 的 label**，不是 Deployment 的名字。这两个东西经常长得一样，所以容易混。

## 任务 4.2 故意写错 selector（5 分钟）

**敲**

```bash
kubectl create service clusterip broken --tcp=80:80
kubectl set selector svc/broken app=nope
kubectl get endpoints broken
```

**看**

```
NAME     ENDPOINTS   AGE
broken   <none>      10s
```

**记**：`<none>` 就是"这个 Service 找不到任何后端"。这是 K8s 里最高频的故障，也是最好排查的——`kubectl get endpoints` 一条命令就能确认。

清理：

```bash
kubectl delete svc broken
```

## 任务 4.3 用 NodePort 从外面访问（5 分钟）

**敲**

```bash
kubectl patch svc web-svc -p '{"spec":{"type":"NodePort"}}'
kubectl get svc web-svc
```

**看**：`PORT(S)` 变成 `80:31xxx/TCP`。

在集群内部验证（kind 的节点是 Docker 容器，所以不能直接用 localhost:31xxx）：

```bash
kubectl run tmp --rm -it --image=curlimages/curl --restart=Never -- \
  curl -s http://web-svc:80/ | head -3
```

**看**：输出 `<!DOCTYPE html>` 开头的 nginx 页面。

**记**：`ClusterIP` 只在集群内可达，`NodePort` 在每个节点上开一个高位端口。`port` 是 Service 的端口，`targetPort` 是容器的端口，`nodePort` 是节点上的端口——三个别混。

## 任务 4.4 建 Ingress（7 分钟）

**敲**

```bash
cat > ing.yaml <<'EOF'
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: web-ing
spec:
  ingressClassName: nginx
  rules:
    - host: web.local
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: web-svc
                port:
                  number: 80
EOF

kubectl apply -f ing.yaml
kubectl get ingress
```

**看**

```
NAME      CLASS   HOSTS       ADDRESS     PORTS   AGE
web-ing   nginx   web.local   localhost   80      5s
```

`ADDRESS` 有值才说明 Controller 接管了。

**敲**

```bash
curl -H "Host: web.local" http://localhost/
```

**看**：nginx 欢迎页的 HTML。

**卡** → 附录 A-10（Ingress 404 / ADDRESS 为空）

**记**：Ingress 只是一段路由配置，**真正干活的是 ingress-nginx 那个 Controller**。没装它，Ingress 资源写了也只是躺在 etcd 里。

## 任务 4.5 让浏览器也能打开（3 分钟）

**敲**（PowerShell，需要管理员）

```powershell
notepad C:\Windows\System32\drivers\etc\hosts
```

加一行：

```
127.0.0.1 web.local
```

保存后浏览器打开 `http://web.local`。

**记**：Ingress 按 `Host` 头路由，所以要么改 hosts，要么用 `curl -H`。

## 阶段 4 过关检查

- [ ] 会看 `endpoints` 判断 Service 有没有后端
- [ ] 见过空 endpoints 的样子，知道怎么修
- [ ] 用 Ingress 域名访问成功
- [ ] 能说清 `port` / `targetPort` / `nodePort` 三个的区别

---

# 阶段 5 把自己的 Java 服务搬上去

前面都是拿 nginx 练手，这一阶段换成你自己的东西。

## 任务 5.1 准备一个能打包的项目（10 分钟）

如果手头没有现成的项目，就从零生成一个。**不要手写 pom**，版本对不上会浪费你半小时。

浏览器打开 `https://start.spring.io`，这样选：

| 选项 | 值 |
|---|---|
| Project | Maven |
| Language | Java |
| Spring Boot | 最上面的稳定版（**不要选带 SNAPSHOT / M 的**） |
| Java | **25**（你机器上装的就是这个 LTS） |
| Dependencies | 只加 **Spring Web** |

点 **GENERATE** 下载 zip，解压后把整个目录放到 `services/demo`。

`DemoApplication.java` 加两个接口：

```java
@RestController
public class DemoController {
    @Value("${app.name:local}")
    private String appName;

    @GetMapping("/")       public String home()   { return "hello from " + appName; }
    @GetMapping("/health") public String health() { return "UP"; }
}
```

`application.yml`：

```yaml
server:
  port: 8080
app:
  name: ${APP_NAME:local}
```

**注意**：你的 `JAVA_HOME` 指向 Java 8，直接跑 `./mvnw` 会报版本错。先在项目目录里验一下：

```bash
export JAVA_HOME=/mnt/d/App/java/java25
./mvnw -v
```

**看**：输出里 `Java version: 25` 才对。是 8 的话就是 `JAVA_HOME` 没生效。

**卡** → 附录 A-11（Java 版本不对）

## 任务 5.2 打成镜像（10 分钟）

**敲**（在 `services/demo` 目录下）

```bash
cat > Dockerfile <<'EOF'
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseG1GC"
EXPOSE 8080
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar app.jar"]
EOF

docker build -t kb-demo:1.0 .
docker images | grep kb-demo
```

**看**：镜像大小应该在 200–300MB 之间。

**卡** → 如果报 `manifest unknown` 或 `no matching manifest`，说明 `-25` 这个 tag 还没发布，把 Dockerfile 里两个 `25` 都改成 `21` 即可（镜像里自带 JDK，和你本机的 JDK 版本无关，不影响运行）。

**记**：`COPY pom.xml` 在 `COPY src` 之前，所以改代码不会重装依赖。构建从 3 分钟变 10 秒，就靠这个顺序。

## 任务 5.3 把镜像送进集群（3 分钟，最容易漏的一步）

**敲**

```bash
kind load docker-image kb-demo:1.0 --name kb
```

**看**

```
Image: "kb-demo:1.0" with ID "sha256:..." not yet present on node "kb-worker", loading...
```

**卡** → 报 `ctr: rpc error: code = NotFound desc = content digest ...: not found` 的话，是 Docker Desktop 的 containerd 镜像存储和 kind 的兼容问题（**不是你操作错**），用这条代替：

```bash
docker save kb-demo:1.0 | docker exec --privileged -i kb-control-plane \
  ctr --namespace=k8s.io images import -
```

详见附录 D-5。

**记**：kind 的"节点"是 Docker 容器，它们的镜像列表和你宿主机**是两套**。不 load 的话，Pod 会一直 `ErrImagePull`，而你在宿主机 `docker images` 里明明看得到——这个现象特别容易让人怀疑人生。

## 任务 5.4 一键部署（10 分钟）

**敲**

```bash
cat > app.yaml <<'EOF'
apiVersion: v1
kind: ConfigMap
metadata:
  name: demo-config
data:
  APP_NAME: "kb-demo"
---
apiVersion: apps/v1
kind: Deployment
metadata:
  name: demo
spec:
  replicas: 2
  selector:
    matchLabels: { app: demo }
  template:
    metadata:
      labels: { app: demo }
    spec:
      containers:
        - name: app
          image: kb-demo:1.0
          imagePullPolicy: IfNotPresent
          ports: [{ containerPort: 8080 }]
          envFrom:
            - configMapRef: { name: demo-config }
          resources:
            requests: { cpu: 100m, memory: 384Mi }
            limits:   { cpu: 500m, memory: 512Mi }
          startupProbe:
            httpGet: { path: /health, port: 8080 }
            failureThreshold: 30
            periodSeconds: 2
          readinessProbe:
            httpGet: { path: /health, port: 8080 }
            periodSeconds: 5
          livenessProbe:
            httpGet: { path: /health, port: 8080 }
            periodSeconds: 10
---
apiVersion: v1
kind: Service
metadata:
  name: demo-svc
spec:
  selector: { app: demo }
  ports:
    - port: 80
      targetPort: 8080
---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: demo-ing
spec:
  ingressClassName: nginx
  rules:
    - host: demo.local
      http:
        paths:
          - path: /
            pathType: Prefix
            backend:
              service:
                name: demo-svc
                port: { number: 80 }
EOF

kubectl apply -f app.yaml
kubectl get pods -l app=demo -w
```

**看**：两个 Pod 依次 `ContainerCreating → Running`，READY 先 `0/1`（Java 启动中）再变 `1/1`。

**第一次启动会比较慢**（20–40 秒），因为 JVM 要预热。这就是为什么要 `startupProbe`——它给慢启动一个宽限期，成功之前不跑 liveness，避免被误杀。

**验证**

```bash
curl -H "Host: demo.local" http://localhost/
```

**看**

```
hello from kb-demo
```

注意：`kb-demo` 这个值来自 ConfigMap，不是你写死在代码里的。改 ConfigMap 能改输出，说明配置注入生效了。

**卡** → 附录 A-12（Java 应用起不来）

## 任务 5.5 改配置看效果（5 分钟）

**敲**

```bash
kubectl patch configmap demo-config -p '{"data":{"APP_NAME":"changed"}}'
kubectl rollout restart deployment/demo
sleep 30
curl -H "Host: demo.local" http://localhost/
```

**看**：`hello from changed`。

**记**：改 ConfigMap **不会自动重启 Pod**（环境变量的情况）。必须 `rollout restart`，或者在生产上用 checksum 注解触发滚动更新。这是新手常见的"我改了配置怎么没生效"。

## 任务 5.6 制造一次真实事故（10 分钟）

把内存上限改小，模拟线上 OOM：

**敲**

```bash
kubectl set resources deployment/demo --limits=memory=200Mi
kubectl get pods -l app=demo -w
```

**看**：Pod 反复重启，`RESTARTS` 增长，最终 `CrashLoopBackOff`。

```bash
kubectl describe pod -l app=demo | grep -A3 "Last State"
```

**看**：`Reason: OOMKilled, Exit Code: 137`。

**为什么**：JVM 的堆是按 `MaxRAMPercentage=70` 算的，但元空间、线程栈、直接内存还要在堆外占一块。limit 200Mi 时堆只有 140Mi，加堆外直接超。

恢复：

```bash
kubectl set resources deployment/demo --limits=memory=512Mi
kubectl get pods -l app=demo
```

**记**：Java 上容器，`limits.memory` 要留出 30% 给堆外。`-Xmx` 写死等于埋雷。

## 阶段 5 过关检查

- [ ] 自己的 jar 成功打成镜像并 load 进集群
- [ ] 通过 Ingress 访问到自己的接口
- [ ] ConfigMap 改动能生效
- [ ] 亲手制造并看懂了一次 OOMKilled

---

# 阶段 6 有状态数据

## 任务 6.1 申请一块存储（10 分钟）

**敲**

```bash
cat > pvc.yaml <<'EOF'
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: mysql-data
spec:
  accessModes: [ReadWriteOnce]
  resources:
    requests:
      storage: 2Gi
EOF

kubectl apply -f pvc.yaml
kubectl get pvc
```

**看**

```
NAME         STATUS   VOLUME       CAPACITY   ACCESS MODES   STORAGECLASS
mysql-data   Bound    pvc-xxxx     2Gi        RWO            standard
```

**`Bound` 才对**。`Pending` 说明没有 StorageClass。

**卡** → 附录 A-13（PVC Pending）

## 任务 6.2 用 StatefulSet 起 MySQL（15 分钟）

**敲**

```bash
cat > mysql.yaml <<'EOF'
apiVersion: v1
kind: Secret
metadata:
  name: mysql-secret
type: Opaque
stringData:
  password: "root123"
---
apiVersion: v1
kind: Service
metadata:
  name: mysql-headless
spec:
  clusterIP: None
  selector: { app: mysql }
  ports: [{ port: 3306 }]
---
apiVersion: apps/v1
kind: StatefulSet
metadata:
  name: mysql
spec:
  serviceName: mysql-headless
  replicas: 1
  selector: { matchLabels: { app: mysql } }
  template:
    metadata:
      labels: { app: mysql }
    spec:
      containers:
        - name: mysql
          image: mysql:8.4
          env:
            - name: MYSQL_ROOT_PASSWORD
              valueFrom:
                secretKeyRef: { name: mysql-secret, key: password }
            - name: MYSQL_DATABASE
              value: kb
          ports: [{ containerPort: 3306 }]
          volumeMounts:
            - { name: data, mountPath: /var/lib/mysql }
          resources:
            requests: { cpu: 200m, memory: 512Mi }
            limits:   { cpu: 1000m, memory: 1Gi }
  volumeClaimTemplates:
    - metadata: { name: data }
      spec:
        accessModes: [ReadWriteOnce]
        resources: { requests: { storage: 2Gi } }
EOF

kubectl apply -f mysql.yaml
kubectl get pods -l app=mysql -w
```

**看**：Pod 名叫 `mysql-0`（固定，没有随机后缀），最终 `1/1 Running`。

**验证连接**

```bash
kubectl run tmp --rm -it --image=mysql:8.4 --restart=Never -- \
  mysql -h mysql-0.mysql-headless -uroot -proot123 -e "select 'ok';"
```

**看**：输出 `ok`。注意主机名是 `mysql-0.mysql-headless` —— 这是 StatefulSet 才有的稳定 DNS。

**记**：Deployment 的 Pod 是"可互换的"，StatefulSet 的 Pod 有**固定名字 + 固定 DNS + 独立磁盘**。数据库、Kafka、ZK 这类必须有身份的服务才用它。

## 任务 6.3 验证数据真的持久（10 分钟）

**敲**

```bash
kubectl exec -it mysql-0 -- mysql -uroot -proot123 kb -e \
  "create table t(id int); insert into t values(42);"

kubectl delete pod mysql-0
kubectl get pods -l app=mysql -w     # 等它重新起来
```

**看**：新 Pod **还叫 `mysql-0`**（这一点和 Deployment 完全不同），起来后查数据：

```bash
sleep 40
kubectl exec -it mysql-0 -- mysql -uroot -proot123 kb -e "select * from t;"
```

**看**：`42` 还在。

**记**：`volumeClaimTemplates` 给每个副本生成独立 PVC（`data-mysql-0`），Pod 重建时会挂回同一块盘。所以数据活着，身份也活着。

## 阶段 6 过关检查

- [ ] PVC 状态是 Bound
- [ ] 用 `mysql-0.mysql-headless` 这个域名连上数据库
- [ ] 删掉 mysql-0 后数据还在，且新 Pod 名字没变

---

# 阶段 7 一键重建

## 任务 7.1 把整套环境写成一个脚本（20 分钟）

**目标**：`kind delete cluster` 之后，一条命令能全部重建。

**敲**

```bash
cat > infra/up.sh <<'EOF'
#!/usr/bin/env bash
set -e
CLUSTER=kb
# 中转前缀：ghproxy 挂了就换（候选见附录 D），只改这一行
GH=https://ghproxy.net/

echo "==> 1/5 创建集群"
kind get clusters | grep -qx "$CLUSTER" || kind create cluster --config infra/k8s/kind-cluster.yaml

echo "==> 2/5 Ingress Controller"
kubectl apply -f "${GH}https://raw.githubusercontent.com/kubernetes/ingress-nginx/main/deploy/static/provider/kind/deploy.yaml"
kubectl -n ingress-nginx wait --for=condition=Ready pod \
  -l app.kubernetes.io/component=controller --timeout=180s

echo "==> 3/5 StorageClass（kind 自带 standard，仅确认）"
kubectl get sc

echo "==> 4/5 metrics-server"
kubectl apply -f "${GH}https://github.com/kubernetes-sigs/metrics-server/releases/latest/download/components.yaml"
kubectl -n kube-system patch deployment metrics-server --type=json \
  -p='[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'

echo "==> 5/5 加载本地镜像"
if docker image inspect kb-demo:1.0 >/dev/null 2>&1; then
  kind load docker-image kb-demo:1.0 --name "$CLUSTER" 2>/dev/null || \
    docker save kb-demo:1.0 | docker exec --privileged -i kb-control-plane \
      ctr --namespace=k8s.io images import -   # kind load 失败时的兜底（D-5）
else
  echo "跳过：镜像不存在"
fi

kubectl get nodes
echo "完成"
EOF
chmod +x infra/up.sh
```

**验证**（真的删了重建一次）：

```bash
kind delete cluster --name kb
./infra/up.sh
kubectl get nodes
```

**看**：三次 Ready，最后打印"完成"。

**记**：这一条命令就是 Helm 想解决的问题的雏形。等你觉得手动 apply 越来越烦，再去学 Helm 才有意义。

---

# 附录 A 卡住了查这里

> 编号说明：A-0、A-14 是装环境阶段（阶段 -1）的，A-1 ~ A-13 是出问题时的。

## A-0 WSL 装不上 / 装了但不对

| 现象 | 原因 | 处理 |
|---|---|---|
| `wsl --install` 报"无法解析服务器名称"或卡在下载 | 微软服务器在国内慢 | 加 `--web-download` 参数：`wsl --install -d Ubuntu --web-download`；或去 Microsoft Store 搜 Ubuntu 安装 |
| 提示"WSL 已安装"但 `wsl -l -v` 是空的 | 只装了内核没装发行版 | `wsl --install -d Ubuntu` |
| `wsl -l -v` 里 VERSION 是 1 | 默认版本是 1 | `wsl --set-default-version 2` 然后 `wsl --set-version Ubuntu 2` |
| 报 `WslRegisterDistribution failed with error: 0x80370102` | 虚拟化没开 | BIOS 里开 VT-x / SVM，或 Windows 功能里勾"虚拟机平台" |
| 报 `0x8007019e` | Linux 子系统功能没启用 | 管理员 PowerShell：`dism.exe /online /enable-feature /featurename:Microsoft-Windows-Subsystem-Linux /all /norestart`，重启 |
| Ubuntu 打开就闪退 | 系统组件版本旧 | `wsl --update`，重启 |

装完一定要确认：`wsl -l -v` 的 VERSION 列是 **2**。是 1 的话 Docker Desktop 用不了。

### A-0.1 装完重启了，但 `wsl -l -v` 说"没有已安装的分发"

**这个报错的意思是：WSL 内核装好了，但 Linux 发行版一个都没装上。** `wsl --install` 分两步——先启用 Windows 功能并装内核，再去下载发行版。第二步走的是 Microsoft Store，网络不通时会**静默失败**，不给你任何错误提示，于是你以为装完了。

**先确认是不是这个原因**（管理员 PowerShell）：

```powershell
wsl --list --online
```

如果报这个错：

```
未能从"https://raw.githubusercontent.com/microsoft/WSL/master/distributions/DistributionInfo.json"提取分发列表
错误代码：Wsl/WININET_E_CONNECTION_RESET
```

**那么所有 `wsl --install -d xxx` 都会失败**，包括加了 `--web-download` 的——因为 WSL 要先从这个被墙的 GitHub 地址拿到"发行版清单"，才知道该下载什么。这种情况下方案一、方案二都不可用，**直接用方案三（导入 rootfs），它完全不依赖 GitHub 和 Store**。

如果不报错、能列出列表，再按方案一往下走。

**方案一：指定发行版 + 走微软服务器直连**

```powershell
wsl --set-default-version 2
wsl --install -d Ubuntu --web-download
```

`--web-download` 是关键，它绕开 Store 直接从微软 CDN 下载。

**方案二：手动装 Appx 包**

```powershell
Invoke-WebRequest -Uri https://aka.ms/wslubuntu2404 -OutFile "$env:TEMP\Ubuntu.appx" -UseBasicParsing
Add-AppxPackage "$env:TEMP\Ubuntu.appx"
```

装完在开始菜单搜 "Ubuntu" 打开，按提示设用户名密码。

**方案三：彻底绕开 Store，直接下载 `.wsl` 文件安装（推荐，最不容易失败）**

Ubuntu 官方已把 WSL 镜像改成 `.wsl` 文件格式（旧的 `.tar.gz` 地址全部 404，别再用了）。先确认 WSL 版本支持：

```powershell
wsl --version        # 需要预览版 2.4.4 以上，2025 年后装的都满足
```

下载 + 安装：

```powershell
# 1. 下载（约 388MB，不走 GitHub、不走 Store）
mkdir D:\wsl -Force
curl.exe -L -o D:\wsl\ubuntu.wsl https://cdimages.ubuntu.com/ubuntu-wsl/noble/daily-live/current/noble-wsl-amd64.wsl

# 2. 校验（值对不上说明文件不完整，删掉重下）
Get-FileHash D:\wsl\ubuntu.wsl -Algorithm SHA256
# 应该等于：bb415d824822c4b878125729af451a5d18fb13d1cf5cbed9a7393ad64ac6039e

# 3. 从本地文件安装
wsl --install --from-file D:\wsl\ubuntu.wsl

# 4. 验证
wsl -l -v
```

安装完会自动进入首次配置，让你设用户名（小写）和密码。

**装完把发行版挪到 D 盘**（`--from-file` 默认装在 C 盘）：

```powershell
# 先看发行版叫什么名字（大概率叫 Ubuntu-24.04）
wsl -l -v

# 挪到 D 盘（名字换成你上一步看到的）
wsl --manage Ubuntu-24.04 --move D:\wsl\Ubuntu
```

> 如果 `wsl --version` 低于 2.4.4、`--from-file` 报"无效选项"，就先 `wsl --update` 升级 WSL 本体再试。

**旧做法（已失效，仅存档）**：`wsl --import Ubuntu D:\wsl\Ubuntu ubuntu.tar.gz --version 2` 依赖的 `cloud-images.ubuntu.com/wsl/noble/current/*.rootfs.tar.gz` 已 404。如果你手头有别的 rootfs tar 包（比如从 Docker 镜像导出的），`--import` 依然可用，且装出来默认以 root 登录。

**最后一步（三种方案都要做）**：确认默认版本是 2，然后关掉重开：

```powershell
wsl --set-default-version 2
wsl --shutdown
wsl -l -v
```

## A-1 浏览器打不开 localhost:8080

```bash
docker ps                    # 容器在不在？STATUS 是不是 Up
docker logs web              # 有没有报错
Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue  # 看本地 8080 有没有人监听
```

最常见：`-p` 方向写反了（写成 `-p 80:8080`）。

## A-2 docker 连不上 daemon

1. 打开 Docker Desktop，等左下角变绿
2. 设置 → Resources → WSL Integration → 打开你的发行版
3. WSL 里 `docker context ls`，确认是 `desktop-linux`
4. 还不行：`wsl --shutdown`，重开终端

## A-3 .wslconfig 不生效

- 文件必须在 `C:\Users\<你的用户名>\.wslconfig`，不是 WSL 里面
- 改完必须 `wsl --shutdown`（PowerShell 执行），只关终端窗口没用
- `free -g` 还是显示 31G → 说明没读到配置，检查文件名是不是变成了 `.wslconfig.txt`

## A-4 kubectl / kind 下载失败

先分清楚是哪个源挂了（实测结论见附录 D）：

```bash
curl -I https://dl.k8s.io/release/stable.txt          # kubectl 官方源，国内可达
curl -I https://get.helm.sh/helm-v3.16.3-linux-amd64.tar.gz   # helm 源，可达
curl -I https://ghproxy.net/                          # kind 用的中转
```

- kubectl / helm 下载失败 → 多半是 DNS 或临时网络问题，等 1 分钟重试
- ghproxy.net 挂了 → 换附录 D 里的其他中转前缀，比如把 `https://ghproxy.net/` 整体替换成新的前缀
- kind 也可以先在**能上网的浏览器**里下载好（GitHub release 页面），把文件拖进 WSL：

```bash
mv /mnt/c/Users/zhaoh/Downloads/kind-linux-amd64 ./kind
chmod +x ./kind && sudo mv ./kind /usr/local/bin/kind
```

## A-5 kind create 失败

| 报错 | 原因 | 处理 |
|---|---|---|
| `port 80 already allocated` | 80 被占 | 改 extraPortMappings 到 8088，或关掉占用进程 |
| 卡在 `Ensuring node image` 很久 | 拉镜像慢 | 确认任务 -1.6 的 registry-mirrors 配了（`docker info | grep -A2 Mirrors`）；镜像仓全挂的话见附录 D-2 |
| `failed to create cluster: node(s) already exist` | 有同名残留 | `kind delete cluster --name kb` |
| 起完 `kubectl get nodes` 空 | context 不对 | `kubectl config use-context kind-kb` |

## A-6 组件装完不 Ready

```bash
kubectl get pods -n ingress-nginx
kubectl describe pod -n ingress-nginx <pod名> | tail -20
kubectl logs -n ingress-nginx <pod名>
```

`kubectl top nodes` 报 `error: Metrics API not available` → 按顺序查：Pod 是不是 `ImagePullBackOff`（是 → **附录 D-4**，集群内拉镜像不走 Docker Desktop 的加速，要用 pull + kind load）；Pod 在跑但等了几分钟还不行 → 看 `kubectl -n kube-system logs -l k8s-app=metrics-server`，有 `x509` 报错说明 `--kubelet-insecure-tls` 的 patch 没加上；刚装完 1 分钟内报 → 正常，等一会重试。

## A-7 kubectl exec 报错

| 报错 | 原因 |
|---|---|
| `pod not found` | 名字错了，`kubectl get pods` 复制完整名字 |
| `container not running` | Pod 在 CrashLoop，没有可 exec 的进程 |
| `unable to upgrade connection` | apiserver 到 kubelet 不通，重启 Docker Desktop |
| `executable file not found` | 镜像里没有 sh/bash，试 `-- /bin/sh` |

## A-8 selector does not match template labels

`spec.selector.matchLabels` 和 `spec.template.metadata.labels` 必须**完全一致**。改 YAML 时只改了一边。

## A-9 Service 的 endpoints 为空

按顺序查：

```bash
kubectl get pods -l app=web -o wide      # 1. Pod 存在吗？Ready 吗？
kubectl get svc web-svc -o yaml | grep -A3 selector   # 2. selector 是什么
kubectl get pods --show-labels           # 3. Pod 的 label 真的匹配吗
```

八成是 label 和 selector 对不上，或者 Pod 没 Ready（`0/1` 的 Pod 不会被加入 endpoints）。

## A-10 Ingress 404 或 ADDRESS 为空

| 现象 | 原因 |
|---|---|
| `ADDRESS` 为空 | ingress-nginx Controller 没起，`kubectl get pods -n ingress-nginx` |
| 404 | `ingressClassName: nginx` 漏了；或 `host` 和请求头不一致 |
| 502 / 503 | 后端 endpoints 为空，或 `port.number` 写错 |
| 一直 404 但配置看着对 | 请求没带 Host 头，用 `curl -H "Host: xxx"` 测 |

## A-11 Java 版本不对

```
invalid target release: 25
```

或 Maven 报 `Source option 25 is no longer supported`。

```bash
java -version        # 如果显示 1.8，就是 JAVA_HOME 还指着 java8
echo $JAVA_HOME
```

你机器上有 `D:\App\java\java25`（25.0.5 LTS），不需要装新的。按项目指定就行：

```bash
export JAVA_HOME=/mnt/d/App/java/java25
./mvnw -v            # 确认 Java version 是 25
```

IDEA 里：File → Project Structure → SDKs → Add JDK → `D:\App\java\java25`。

**不要改系统 `JAVA_HOME`**，否则你那个 Java 8 的老项目会崩。

## A-12 Java 应用起不来

```bash
kubectl logs -l app=demo --tail=50           # 当前容器
kubectl logs -l app=demo --previous --tail=50 # 上一个死掉的
kubectl describe pod -l app=demo | tail -20
```

| 现象 | 原因 |
|---|---|
| `ErrImagePull` / `ImagePullBackOff` | 镜像没 `kind load` 进去，或 tag 写错 |
| `0/1 Running` 很久不变 | 应用启动慢或探针路径错，`exec` 进去 `curl localhost:8080/health` |
| 反复重启 + `OOMKilled` | limit 太小，Java 要留 30% 堆外 |
| `CrashLoopBackOff` | 配置错（数据库连不上最常见），看 `--previous` |

## A-13 PVC 一直 Pending

```bash
kubectl get sc                           # kind 自带 standard (default)，正常应该直接有
kubectl describe pvc mysql-data          # Events 里会说原因
```

kind 自带 StorageClass，所以 Pending 大概率不是 SC 的问题，而是：没有可用节点（资源不足）、节点上的 provisioner Pod 挂了（`kubectl -n local-path-storage get pods` 确认，挂了多半是镜像问题 → D-4）。

## A-14 Docker 镜像数据挪不动

在 Settings → Resources → Advanced 里改 Disk image location 时报错，或者卡住不动：

1. 先 `docker system prune -a -f` 清掉不用的大镜像（**注意：这会删掉所有未使用的镜像，包括你 build 的 kb-demo，之后重新 build 即可**）
2. Docker Desktop → Troubleshoot（右上角虫子图标）→ **Clean / Purge data**，然后重新设置路径
3. 还是不行：`wsl --shutdown`，手动把 `C:\Users\zhaoh\AppData\Local\Docker\wsl` 整个目录剪切到 `D:\docker`，再在设置里指向新位置

设置前先看一眼现在占多少：

```powershell
Get-ChildItem "C:\Users\zhaoh\AppData\Local\Docker\wsl" -Recurse -ErrorAction SilentlyContinue |
  Measure-Object -Property Length -Sum | ForEach-Object { "{0:N1} GB" -f ($_.Sum/1GB) }
```

---

# 附录 B 命令速查

```bash
# 看
kubectl get pods -o wide --show-labels
kubectl get pods -w                        # 实时盯
kubectl get all
kubectl get endpoints <svc>                # 排查服务不通第一站
kubectl describe pod <name> | tail -20     # 看 Events
kubectl logs <name> --previous             # 看上次死掉的
kubectl top pod / node

# 动
kubectl apply -f x.yaml
kubectl delete -f x.yaml
kubectl scale deployment/web --replicas=5
kubectl set image deployment/web nginx=nginx:1.26
kubectl rollout status / history / undo deployment/web
kubectl rollout restart deployment/web     # 改了 ConfigMap 后用

# 调试
kubectl exec -it <pod> -- sh
kubectl port-forward svc/web-svc 8080:80
kubectl run tmp --rm -it --image=curlimages/curl --restart=Never -- sh
kubectl get events --sort-by=.lastTimestamp | tail -20

# 集群
kind create / delete cluster --name kb
kind load docker-image img:tag --name kb
kubectl config use-context kind-kb
```

---

# 附录 C 一句话概念（做完再看）

| 名词 | 一句话 |
|---|---|
| Pod | 最小调度单位，里面是一个或多个共享网络的容器 |
| Deployment | 保证"N 个副本在跑"，并管版本升级/回滚 |
| Service | 给一组 Pod 一个固定 IP 和域名，因为 Pod IP 会变 |
| Ingress | 按域名/路径把外部 HTTP 流量分给不同 Service |
| ConfigMap | 配置外置，改了不会自动重启 Pod |
| Secret | 也是配置，只是加了 base64 和 RBAC 隔离，**不是加密** |
| requests | 调度依据：至少要给我这么多 |
| limits | 运行上限：超了 CPU 被限流、内存被 OOMKilled |
| readiness | 决定要不要把流量给我（失败不重启） |
| liveness | 决定要不要把我杀掉重来（失败会重启） |
| PVC | "我要 2G 存储"的申请单，绑定到 PV 才能用 |
| StatefulSet | 有固定名字、固定域名、独立磁盘的 Pod 集合 |
| kind | 用 Docker 容器假装成 K8s 节点的本地集群工具 |

---

# 三条心态提醒

1. **集群搞坏了就删掉重建**，不要修。`kind delete cluster` 是你的安全网，30 秒的事。
2. **不要背 YAML**。用 `kubectl create deployment x --image=y --dry-run=client -o yaml` 生成骨架再改。
3. **不要一上来装 Helm Chart 全家桶**。先手写一遍裸 YAML，知道每个字段干嘛，再用 Helm 才有意义——否则你只是在做配置填空题。

---

# 附录 D 受限网络替代清单（2026-11 实测）

本手册按**无代理环境**编写。以下结论是在你的网络环境下逐个实测的，不是抄来的。

## D-1 哪些通、哪些不通

| 地址 | 用途 | 实测 | 手册里的做法 |
|---|---|---|---|
| `dl.k8s.io` | kubectl | 通 | 直连 |
| `get.helm.sh` | helm 二进制 | 通 | 直连（**别用官方安装脚本**，它在被墙的 raw 上） |
| `cdimages.ubuntu.com` | Ubuntu WSL 镜像 | 通 | 直连（见附录 A-0.1 方案三） |
| `ghproxy.net` | GitHub 中转 | 通 | 套在 kind 二进制、三个组件清单前面 |
| `kind.sigs.k8s.io` | kind 官方下载 | **不通** | 走 ghproxy |
| `raw.githubusercontent.com` | 各类 YAML 清单 | **不通** | 走 ghproxy |
| `github.com`（release 下载） | metrics-server 等 | **不通** | 走 ghproxy |
| `registry-1.docker.io` | Docker Hub | **不通** | 用 registry-mirrors（任务 -1.6） |

## D-2 ghproxy 或镜像仓挂了怎么办

这类公共中转服务**会不定期失效**（这是常态，不是你的问题）。症状是原来能下的命令突然 `curl: (7) Failed to connect` 或超时。

**换前缀**。把命令里的 `https://ghproxy.net/` 整体替换成下面任意一个（测通了再用）：

```bash
# 先测候选通不通（返回 200 或 3xx 就能用）
curl -sL -o /dev/null -m 10 -w "%{http_code}\n" https://ghproxy.net/
```

常见候选：`https://ghproxy.net/`、`https://ghfast.top/`、`https://gh.ddlc.top/`（以实测为准，用浏览器搜 "github 加速" 也能找到当月活着的）。

**镜像仓候选**（配到任务 -1.6 的 `registry-mirrors` 里，按顺序试）：

```json
"registry-mirrors": [
  "https://docker.1panel.live",
  "https://docker.m.daocloud.io"
]
```

验证方式：

```bash
docker info | grep -A3 "Registry Mirrors"
docker pull nginx:alpine       # 几秒内开始下载即通
```

**终极兜底**（所有中转都挂时）：在能上网的浏览器里手动下载文件/镜像包，然后：

```bash
# 文件：从 Windows 下载目录拖进 WSL
mv /mnt/c/Users/zhaoh/Downloads/<文件名> .

# 镜像：导出/导入 tar 包
docker save -o x.tar nginx:alpine     # 在有网的机器上
docker load -i x.tar                  # 在你的机器上
```

## D-3 以后判断"是不是网络问题"的三板斧

遇到任何下载卡住，按顺序跑这三条，基本能定位：

```bash
curl -sL -o /dev/null -m 10 -w "%{http_code} dl.k8s.io\n" https://dl.k8s.io/
curl -sL -o /dev/null -m 10 -w "%{http_code} ghproxy\n" https://ghproxy.net/
docker pull hello-world 2>&1 | tail -1
```

前两个有数字、第三个成功 → 不是网络问题，回去查命令本身。
前两个超时 → 中转挂了，换 D-2 的候选。
第三个报 `timeout` / `EOF` → 镜像仓问题，查任务 -1.6 的配置。

**一个原则**：报错信息里出现 `raw.githubusercontent.com`、`registry-1.docker.io`、`Connection reset`、`i/o timeout`，第一反应都应该是"这是网络问题，别去改自己的命令"。

## D-4 集群内 Pod 拉不动镜像（重要，和 D-2 不是一回事）

**先建立一个认知**：任务 -1.6 给 Docker Desktop 配的 `registry-mirrors`，只对**宿主机上的 `docker pull`** 生效。kind 的每个"节点"是 Docker 容器，里面跑着独立的 containerd，**Pod 拉镜像走的是节点内部的 containerd，不经过 Docker Desktop 的配置**。

所以会出现这个看似矛盾的现象：宿主机 `docker pull nginx` 秒下，集群里 Pod 却 `ImagePullBackOff`。这不是配置错了，是两条完全独立的拉取路径：

```
宿主机 docker pull ──→ Docker Desktop daemon ──→ registry-mirrors 生效
集群内 Pod 拉镜像  ──→ kind 节点内的 containerd ──→ 直连原仓库 ──→ 被墙
```

**统一的解决套路：宿主机代拉 + kind load 进集群**。

先记一个 DaoCloud 的规则（实测）：**它的加速域名按"上游仓库"分家**，不是统一前缀：

| 原镜像 | 加速地址 |
|---|---|
| `nginx:alpine`、`rancher/xxx`（Docker Hub） | `docker.m.daocloud.io/...` |
| `registry.k8s.io/...` | **`k8s.m.daocloud.io/...`**（去掉 `registry.k8s.io/` 前缀） |
| `quay.io/...` | `quay.m.daocloud.io/...` |
| `gcr.io/...` / `ghcr.io/...` | `gcr.m.daocloud.io` / `ghcr.m.daocloud.io` |

写成脚本（自动做前缀映射）：

```bash
cat > infra/pull-image.sh <<'EOF'
#!/usr/bin/env bash
# 用法：./infra/pull-image.sh <完整镜像名>
# 例：  ./infra/pull-image.sh registry.k8s.io/metrics-server/metrics-server:v0.9.1
#       ./infra/pull-image.sh nginx:alpine
set -e
IMG="$1"
[ -z "$IMG" ] && { echo "用法: $0 <镜像名:tag>"; exit 1; }

# 按上游仓库映射到对应的 DaoCloud 加速域名
case "$IMG" in
  registry.k8s.io/*) MIRROR="k8s.m.daocloud.io/${IMG#registry.k8s.io/}" ;;
  quay.io/*)         MIRROR="quay.m.daocloud.io/${IMG#quay.io/}" ;;
  gcr.io/*)          MIRROR="gcr.m.daocloud.io/${IMG#gcr.io/}" ;;
  ghcr.io/*)         MIRROR="ghcr.m.daocloud.io/${IMG#ghcr.io/}" ;;
  docker.io/*)       MIRROR="docker.m.daocloud.io/${IMG#docker.io/}" ;;
  */*)               MIRROR="docker.m.daocloud.io/$IMG" ;;
  *)                 MIRROR="docker.m.daocloud.io/library/$IMG" ;;
esac

echo "==> 直拉进每个 kind 节点（不走 kind load，绕开 Docker Desktop 兼容问题，见 D-5）"
for N in $(kind get nodes --name kb); do
  echo "  -> $N"
  docker exec --privileged "$N" ctr --namespace=k8s.io images pull "$MIRROR"
  docker exec --privileged "$N" ctr --namespace=k8s.io images tag "$MIRROR" "$IMG"
done
echo "完成：$IMG"
EOF
chmod +x infra/pull-image.sh
```

用的时候三步：

```bash
# 1. 看 Pod 要什么镜像（任选一个卡住的 Deployment）
kubectl -n kube-system get deploy metrics-server \
  -o jsonpath='{.spec.template.spec.containers[0].image}'; echo

# 2. 代拉 + 载入（一条命令搞定）
./infra/pull-image.sh registry.k8s.io/metrics-server/metrics-server:v0.9.1

# 3. 删掉卡住的 Pod 让它重新调度
kubectl -n kube-system delete pod -l k8s-app=metrics-server
```

**本手册后续会遇到的集群内镜像清单**（哪个 ImagePullBackOff 就搬哪个）：

| 镜像 | 出现在 |
|---|---|
| `registry.k8s.io/metrics-server/metrics-server` | 任务 1.5 |
| `registry.k8s.io/ingress-nginx/controller` | 任务 1.5 |
| `registry.k8s.io/ingress-nginx/kube-webhook-certgen` | 任务 1.5（Job 用） |
| `nginx:1.27-alpine` / `nginx:alpine` | 阶段 2、4 |
| `busybox` | 阶段 3 |
| `curlimages/curl` | 阶段 4 排障 |
| `mysql:8.4` | 阶段 6 |
| `kb-demo`（自建） | 阶段 5，本来就靠 `kind load` |

> 注意：镜像进节点后就是本地可用的，但 Pod 默认的 `imagePullPolicy` 若是 `Always`（latest 标签时默认如此），还是会去远程拉。**给学习镜像打具体 tag**（如 `nginx:alpine` 也算具体 tag，`nginx:latest` 才是问题），或显式写 `imagePullPolicy: IfNotPresent`。

## D-5 `kind load` 报 `content digest not found`（Docker Desktop 兼容问题）

**症状**：

```
ERROR: failed to load image: command "docker exec --privileged -i <节点> ctr ... images import --all-platforms ..." failed
ctr: rpc error: code = NotFound desc = content digest sha256:...: not found
```

**原因**：Docker Desktop 新版默认启用了 "Use containerd for pulling and storing images"（containerd 镜像存储）。它保存的镜像带**全平台清单**（amd64、arm64 都列在 manifest 里），而 `kind load` 导入时用 `--all-platforms`，要求所有平台的内容都在本地——你实际只拉了 amd64，缺的那些就报 not found。这是 kind 与 Docker Desktop 的已知兼容问题，**不是你操作错**。

**处理（推荐：绕开，别去改 Docker Desktop 设置）**：

1. **远程镜像** → 用 `infra/pull-image.sh`（D-4），它已经改成"在节点里直接 `ctr pull`"，完全不经过 kind load。
2. **本地构建的镜像**（阶段 5 的 `kb-demo`，没法从仓库拉）→ 用 `docker save` 管道导入：

```bash
docker save kb-demo:1.0 | docker exec --privileged -i kb-control-plane \
  ctr --namespace=k8s.io images import -
```

要给所有节点就用循环（`kind get nodes --name kb` 列出节点名）：

```bash
for N in $(kind get nodes --name kb); do
  docker save kb-demo:1.0 | docker exec --privileged -i "$N" ctr --namespace=k8s.io images import -
done
```

**为什么不建议关掉 containerd 存储**：Settings → General 里确实可以关掉 "Use containerd..."，但切换镜像存储会让你已拉的所有镜像（包括 900MB 的 kindest/node）从 `docker images` 里消失，全部要重拉，代价远大于绕开。

**验证镜像是否已在节点上**：

```bash
docker exec kb-control-plane crictl images | grep metrics-server
```
