# ppl-erp

ppl ERP 后端服务，前后端分离架构中的后端部分（前端 Vue 项目另行创建）。

## 技术栈

| 组件 | 版本 | 说明 |
|---|---|---|
| Java | 17 | 编译目标 17，更高版本 JDK 也可编译运行 |
| Spring Boot | 3.5.x | Web / Validation / Actuator |
| MyBatis-Plus | 3.5.x | 持久层，已配置分页插件 |
| Flyway | Boot 管理版本 | 数据库版本管理，`db/migration` 目录 |
| Knife4j | 4.4.x | 接口文档，`/doc.html`（4.5.0 与 springdoc 2.8 二进制不兼容，暂不升级） |
| MySQL | 8.4 | 本地通过 Docker 运行，容器名 `ppl` |

## 目录结构

```
ppl-erp/
├── docker-compose.yml              MySQL 容器（容器名 ppl，三库三用户）
├── docker/mysql/init/01-init.sql   建库建用户脚本，仅首次初始化执行
├── src/main/java/com/ppl/erp/
│   ├── PplErpApplication.java
│   ├── common/                     R 统一响应、BizException、GlobalExceptionHandler
│   ├── config/                     MybatisPlusConfig、Knife4jConfig
│   ├── controller/                 Controller 层，路径统一以 /api 开头
│   ├── service/                    Service 层（待实现）
│   ├── mapper/                     Mapper 层（待实现）
│   ├── entity/                     数据库实体（待实现）
│   ├── dto/                        请求参数（待实现）
│   └── vo/                         响应视图（待实现）
├── src/main/resources/
│   ├── application.yml             公共配置，默认激活 dev
│   ├── application-dev.yml         本地 Docker 数据源，打印 SQL
│   ├── application-prod.yml        全部通过环境变量注入
│   ├── logback-spring.xml          控制台 + ./logs 滚动文件
│   └── db/migration/               Flyway 迁移脚本，命名 V{n}__{描述}.sql
└── src/test/java/com/ppl/erp/      contextLoads、Ping 与异常处理测试
```

## 快速开始

环境要求：JDK 17、Maven 3.9+、Docker。

```bash
# 1. 启动 MySQL（首次会自动建库建用户）
docker compose up -d

# 2. 启动后端（IDEA 中请把 Project SDK 设为 17）
JAVA_HOME=$(/usr/libexec/java_home -v 17) mvn spring-boot:run

# 3. 验证
curl http://localhost:8080/api/ping          # {"code":0,"message":"ok","data":"pong"}
curl http://localhost:8080/actuator/health   # {"status":"UP", ...}
```

- 接口文档：http://localhost:8080/doc.html
- OpenAPI JSON：http://localhost:8080/v3/api-docs

## 登录与权限

首次启动新版后端前，在服务运行环境设置 `ERP_BOOTSTRAP_PASSWORD=123456` 初始化管理员。
用户名默认为 `admin`，可通过 `ERP_BOOTSTRAP_USERNAME` 指定。Flyway 会先创建账号和会话表，
随后仅在用户表为空时初始化管理员。管理员须在首次登录时修改密码。
后续在 **系统管理 → 权限配置** 中管理用户、角色、用户组和会话。

新建账号和管理员重置后的账号使用初始密码 `123456`，并在进入工作台前强制改密。
首次改密填写新密码和确认密码。日常可在右上角账号菜单改密，并校验当前密码。
新密码须为 9 至 128 个字符，包含英文字母和数字。改密完成后使用新密码重新登录。

- 本地登录使用 Spring Security。密码以带随机盐的 PBKDF2 哈希存储，会话由 Spring Session JDBC
  保存到 MySQL，浏览器保存 HttpOnly Cookie。会话空闲 30 分钟后过期，写请求需要 CSRF Token。
  同一账号仅保留一个有效会话，会话绑定浏览器设备 Cookie 和登录 IP。换设备或 IP 登录成功后，
  原会话失效并提示重新登录。首次升级到设备绑定版本后，已有会话需重新登录。
- 生产环境将 Web 与 `/api/` 部署在同一 HTTPS 站点，使用 `prod` 配置启用 Secure Cookie。
  在生产入口对 `POST /api/auth/login` 配置速率限制。会话页显示服务收到的客户端 IP，
  反向代理需覆盖 `X-ERP-Client-IP` 为真实客户端 IP，例如 Nginx 使用
  `proxy_set_header X-ERP-Client-IP $remote_addr;`。后端默认信任回环地址上的代理，其他代理地址
  可通过 `ERP_TRUSTED_PROXY_PATTERN` 配置。
- `admin` 为超级管理员，可分配管理员权限并管理普通管理员。普通管理员可管理普通用户和安全配置。
  超级管理员通过自己的账号菜单修改密码。普通用户的多个角色权限取并集，当前国家/地区、货币、度量单位支持
  查看和导出、查看和编辑两档。用户组另行保存文档类型、访问级别和默认组，供文档业务接入。
- 接入企业 SSO 时，由身份提供方校验外部身份，再按 `erp_external_identity` 的 `issuer + subject`
  查找本地用户，建立同一种 ERP 会话。采用 OIDC 的提供方可接入 Spring Security OAuth2 Client。
  钉钉按实际应用开放的认证协议接入。绑定由可信的组织流程完成，账号邮箱和显示名仅用于资料展示。

## 账号创建邮件

在 **系统管理 → 权限配置** 新建用户并填写电子邮件后，后端会在账号和权限提交成功时向该邮箱发送通知。邮件包含用户名和首次登录改密提示。

在后端运行环境设置 `SPRING_MAIL_HOST`、`SPRING_MAIL_USERNAME` 和 `SPRING_MAIL_PASSWORD`。默认使用 587 端口、SMTP 认证和 STARTTLS。可通过 `SPRING_MAIL_PORT` 指定端口，并按邮件中继要求通过 `ERP_MAIL_SMTP_AUTH`、`ERP_MAIL_STARTTLS` 调整认证和 STARTTLS。发件地址默认使用 SMTP 用户名，可通过 `ERP_MAIL_FROM` 指定服务商允许的发件地址。

邮箱为空时跳过发送。邮件服务未配置或发送失败时，账号仍会创建成功，后端日志会记录原因。

## 数据库账号

容器 `ppl` 内有三个库，每个库一个同名账号，各自只能访问自己的库：

| 库 | 用户 | 密码（仅本地开发） | 用途 |
|---|---|---|---|
| ppl_sso | sso | sso123 | 单点登录系统 |
| ppl_erp | erp | erp123 | 本服务 |
| ppl_oa | oa | oa123 | OA 系统 |

root 密码默认 `ppl_root`，可在启动前通过环境变量 `MYSQL_ROOT_PASSWORD` 覆盖。
初始化脚本只在没有数据卷时执行；重建方式：`docker compose down -v && docker compose up -d`（会清空数据）。

本服务数据库密码默认取 `PPL_DB_PASSWORD`，未设置时为 `erp123`。

## 约定

### 统一响应

所有接口返回 `R<T>`：

```json
{ "code": 0, "message": "ok", "data": {} }
```

| 场景 | HTTP 状态 | code |
|---|---|---|
| 成功 | 200 | 0 |
| 业务异常（`throw new BizException("...")`） | 200 | 1，或自定义 |
| 参数校验失败（`@Valid`） | 400 | 400 |
| 路由不存在 / 方法不支持等框架错误 | 对应状态码 | 对应状态码 |
| 未捕获异常 | 500 | 500 |

### 常用命令

```bash
mvn test                       # 运行测试（需要本地 MySQL 已启动）
mvn spring-boot:run            # 启动
mvn spring-boot:run -Dspring-boot.run.profiles=prod
mvn clean package              # 打包 target/ppl-erp-0.0.1-SNAPSHOT.jar
```
