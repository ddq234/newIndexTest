# ============================================
# Mokatest 前端 - Docker 构建文件
# 多阶段构建：Node 构建 → Nginx 托管静态文件
# 使用 yarn 安装依赖，配置国内镜像
# ============================================

# ---- 阶段 1：构建 ----
# 使用 slim 而非 alpine，避免 gifsicle/vite-plugin-imagemin 等原生依赖在 alpine 下编译失败
FROM node:22-slim AS builder

WORKDIR /app

# 配置国内 npm/yarn 镜像，加速依赖下载
RUN npm config set registry https://registry.npmmirror.com && \
    yarn config set registry https://registry.npmmirror.com

# 先复制 package.json 和 yarn.lock
COPY package.json yarn.lock ./

# 安装依赖（使用 yarn 锁定版本）
RUN yarn install --frozen-lockfile

# 复制完整源码（包含 config/ 目录）
COPY . .

# 构建生产包
# 堆上限必须低于容器内存上限，否则 V8 分配失败直接 abort（exit 134）。
# 可用 --build-arg NODE_HEAP_MB=4096 覆盖；未指定时按 cgroup 实际配额取 3/4。
# 注意：buildkit 构建容器常常读不到 memory.max（cgroup 命名空间隔离），
# 此时退回 NODE_HEAP_MB（默认 3072MB）。2C4G 机器直接给 2048 会在 vite
# transforming 阶段吃满堆（exit 134），所以默认值调高，并要求宿主有 swap 兜底。
ARG NODE_HEAP_MB=3072
RUN LIMIT=$( (cat /sys/fs/cgroup/memory/memory.limit_in_bytes 2>/dev/null; \
              cat /sys/fs/cgroup/memory.max 2>/dev/null) | grep -E '^[0-9]+$' | sort -n | head -1 ); \
    MB=$(( ${LIMIT:-0} / 1048576 )); \
    [ "$MB" -eq 0 ] && MB=${NODE_HEAP_MB}; \
    [ "$MB" -lt 1024 ] && MB=2048; \
    [ "$MB" -gt 4096 ] && MB=3072; \
    echo "cgroup mem limit: ${LIMIT:-unknown} bytes, heap ${MB}MB"; \
    NODE_OPTIONS="--max-old-space-size=${MB}" yarn build

# ---- 阶段 2：运行 ----
FROM nginx:alpine

# 复制构建产物
COPY --from=builder /app/dist /usr/share/nginx/html

# 复制 Nginx 配置
COPY nginx.conf /etc/nginx/conf.d/default.conf

# 确保时区正确
RUN apk add --no-cache tzdata && \
    cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime && \
    echo "Asia/Shanghai" > /etc/timezone

EXPOSE 80

# 必须用 127.0.0.1 而不是 localhost：nginx 默认只监听 IPv4，
# 容器内 localhost 会先解析到 ::1，busybox wget 直接 Connection refused
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1/ || exit 1

CMD ["nginx", "-g", "daemon off;"]
