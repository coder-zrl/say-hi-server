<!-- OPENSPEC:START -->
# OpenSpec Instructions

These instructions are for AI assistants working in this project.

Always open `@/openspec/AGENTS.md` when the request:
- Mentions planning or proposals (words like proposal, spec, change, plan)
- Introduces new capabilities, breaking changes, architecture shifts, or big performance/security work
- Sounds ambiguous and you need the authoritative spec before coding

Use `@/openspec/AGENTS.md` to learn:
- How to create and apply change proposals
- Spec format and conventions
- Project structure and guidelines

Keep this managed block so 'openspec update' can refresh the instructions.

<!-- OPENSPEC:END -->

# Say Hi Server 项目概述文档

## 1. 项目简介

Say Hi Server 是一个基于 Spring Boot 的即时通讯系统后端服务，采用**单体多模块架构**设计，包含多个功能模块，主要提供用户管理、聊天、消息处理等功能。

## 2. 技术栈

- Java 21
- Spring Boot 3.3.2
- Maven 项目管理
- Protocol Buffers 数据序列化（用于定义数据结构）
- WebSocket 实时通信
- Redis 缓存
- MySQL 数据库
- MyBatis-Plus ORM 框架
- Sa-Token 权限认证
- Knife4j API 文档工具
- Nacos 服务发现和配置中心

## 3. 项目结构

### 3.1 整体项目结构

```
say-hi-server/
├── say-hi-application      # 应用启动模块（唯一入口）
├── say-hi-common           # 公共模块，包含通用配置和工具类
├── say-hi-gateway          # 网关模块，对外提供HTTP API接口、WebSocket服务
├── say-hi-im-chat          # 会话服务模块
├── say-hi-im-group         # 群组服务模块
├── say-hi-im-message       # 消息服务模块
├── say-hi-interaction      # 互动服务模块
├── say-hi-sdk              # SDK模块，包含Protocol Buffers定义
└── say-hi-user             # 用户服务模块
```

### 3.2 模块依赖关系

```
say-hi-application (启动入口)
    ├── say-hi-gateway (依赖 user、im-message、common)
    │       ├── say-hi-user
    │       ├── say-hi-im-message
    │       └── say-hi-common
    ├── say-hi-im-chat
    ├── say-hi-im-group
    ├── say-hi-interaction
    └── say-hi-common
            └── say-hi-sdk
```

### 3.3 单个业务模块结构

```
src/main/
├── java/
│   └── com.bird....im.message
│       ├── controller      # Controller层（仅测试使用）
│       ├── entity          # 与DB交互的实体层
│       ├── mapper          # Mapper层，直接操作DB
│       └── service         # Service层，实现业务逻辑
└── resources/
    └── mapper              # xml格式的mapper具体实现（可选）
```

## 4. 核心模块详解

### 4.1 say-hi-application (应用启动模块)

**唯一的应用启动入口**，负责初始化所有模块的 Bean。

主要职责：
- 统一启动所有功能模块
- 扫描和注册所有组件（`@ComponentScan`）
- 扫描和注册所有 Mapper（`@MapperScan`）
- 集中管理所有配置

启动类：`SayHiApplication.java`
```java
@SpringBootApplication
@ComponentScan(basePackages = {"com.bird.say.hi"})
@MapperScan(basePackages = {"com.bird.say.hi.**.mapper"})
@EnableDiscoveryClient
public class SayHiApplication {
    public static void main(String[] args) {
        SpringApplication.run(SayHiApplication.class, args);
    }
}
```

### 4.2 say-hi-gateway (网关模块)

作为系统的唯一入口，负责对外提供 HTTP RESTful API 接口，并处理 WebSocket 长连接。

主要功能：
1. 接收客户端的 HTTP 请求
2. 维护 WebSocket 长连接，实现实时消息推送
3. 用户认证和权限验证（Sa-Token）
4. 参数校验和结果封装
5. API 文档生成（Knife4j）

**模块特点**：
- 依赖 `say-hi-user` 和 `say-hi-im-message` 模块
- 直接注入业务模块的 Service，无需中间层
- 统一的异常处理和响应封装

### 4.3 say-hi-common (公共模块)

包含所有模块共享的基础组件和工具类：

- Redis 配置和工具类
- MyBatis-Plus 数据库访问配置
- Protobuf 工具类
- 通用常量和工具函数
- Nacos 配置

**注意**：common 模块不依赖任何业务模块，保持独立性。

### 4.4 say-hi-sdk (协议定义模块)

定义所有业务数据的结构规范，使用 Protocol Buffers：

- 消息相关协议
- 聊天相关协议
- 用户相关协议
- 错误码定义
- WebSocket 长连接协议

**用途**：
- 提供统一的数据结构定义
- 便于生成 API 文档
- 为未来可能的微服务拆分保留协议

### 4.5 业务模块

以下模块代表系统中的业务领域，每个模块专注于特定领域：

- **say-hi-im-message**: 消息服务，负责消息的存储、查询等
- **say-hi-im-chat**: 会话服务，管理聊天会话相关信息
- **say-hi-im-group**: 群组服务，处理群聊相关功能
- **say-hi-user**: 用户服务，管理用户信息和认证
- **say-hi-interaction**: 互动服务，处理用户间互动相关功能

**模块特点**：
- 只依赖 `say-hi-common`，不依赖其他业务模块
- 不包含启动类和配置文件
- 通过 Service 层暴露业务逻辑

## 5. 通信方式

### 5.1 内部通信

- **直接方法调用**：gateway 模块直接注入业务模块的 Service
- 无需 gRPC 或其他远程调用框架
- 利用 Spring 的依赖注入实现模块间通信

### 5.2 外部通信

- **HTTP RESTful API**：通过 gateway 模块提供
- **WebSocket**：用于实时消息推送

## 6. 部署架构

```
客户端 <-> Gateway网关 <-> 业务Service层 <-> 数据存储(Redis/MySQL)
```

**部署方式**：
- 单体应用部署，只需启动 `say-hi-application` 模块
- 所有模块在同一进程内运行
- 通过 Nacos 进行服务发现和配置管理

## 7. 开发注意事项

每次开发时都要参考 `@/docs/开发规范.md` 文件内的具体要求。

### 7.1 模块开发规范

1. **业务模块**（如 say-hi-user、say-hi-im-message）：
   - 只依赖 `say-hi-common`
   - 不创建启动类
   - 不创建配置文件
   - Service 层使用 Protobuf 定义的类型作为参数和返回值

2. **Gateway 模块**：
   - 可依赖需要的业务模块
   - 提供 Controller 层对外接口
   - 负责参数校验和异常处理

3. **Common 模块**：
   - 保持独立性，不依赖业务模块
   - 只包含通用工具和配置

### 7.2 代码组织建议

- Controller 层：接收请求，参数校验
- Service 层：业务逻辑处理
- Mapper 层：数据库操作
- Entity 层：数据库实体映射

### 7.3 包扫描配置

所有 Bean 统一由 `say-hi-application` 模块扫描：
- `@ComponentScan(basePackages = {"com.bird.say.hi"})` 扫描所有组件
- `@MapperScan(basePackages = {"com.bird.say.hi.**.mapper"})` 扫描所有 Mapper
