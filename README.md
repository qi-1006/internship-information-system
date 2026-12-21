# 职遇 Campus

面向校园实习的岗位发布、审核与投递系统。学生可以按方向和城市找岗位，企业处理本公司的申请，管理员负责岗位上架与账号管理。

[在线体验](https://qi-1006.github.io/internship-information-system/) · [接口速查](docs/API.md) · [数据表](sql/internship_system.sql) · [流程测试](backend/src/test/java/dev/campus/WorkflowTest.java)

![岗位发现](docs/home.png)

## 3 分钟走完一次投递

1. 在线体验中选择「学生」，打开云栈科技的 Java 开发实习生，点击「申请实习」并使用预填的虚构资料提交。
2. 切换「企业」，在「收到申请」中选择「开始审核」和「录用」。
3. 切回「学生」，在「申请记录」中查看结果。
4. 切换「管理员」，在「岗位审核」中通过待审的后端研发实习生，再用学生身份搜索洛阳岗位。

GitHub Pages 仅在当前标签页内模拟上述流程，刷新即可重置。请勿输入真实资料。企业角色对应云栈科技。真实注册、持久化、权限校验、上传与账号管理需要启动完整应用。

| 企业工作台 | 管理员数据概览 |
| --- | --- |
| ![企业工作台](docs/enterprise.png) | ![管理概览](docs/dashboard.png) |

## 本地运行

准备 JDK 17、Maven 3.9 和 Node.js 22。在仓库根目录运行以下命令，先构建 Vue，再由 Maven 将静态资源放入 JAR。

```sh
cd frontend
npm ci
npm run build
cd ..
mvn -f backend/pom.xml clean verify
java -jar backend/target/campus-1.0.0.jar
```

访问 [本地应用](http://127.0.0.1:8080)。默认 demo 仅监听本机，使用 H2 内存库和虚构数据。重启后数据库重置，上传文件单独存放在工作目录的 uploads 文件夹。开发前端时可在 frontend 目录运行 npm run dev，Vite 将 /api 转发至 8080。

| 角色 | 演示账号 | 仅用于本机 demo 的密码 |
| --- | --- | --- |
| 学生 | student | Campus123 |
| 企业 | company | Campus123 |
| 管理员 | admin | Campus123 |

## 切换到 MySQL 8

在独立空库中使用 MySQL 客户端执行以下语句，示例假定从仓库根目录启动客户端。使用支持 CHECK 的 MySQL 8.0.16 或更高 8.0 版本。

```sql
CREATE DATABASE internship CHARACTER SET utf8mb4;
USE internship;
SOURCE sql/internship_system.sql
```

创建仅有该库读写权限的应用用户。在 IDEA 运行配置或宿主机密钥管理中提供以下环境变量。不要向仓库提交凭证。

| 变量 | 用途 |
| --- | --- |
| DB_USER / DB_PASSWORD | 数据库账号与密码 |
| DB_URL | 可选，默认连接本机 3306 的 internship 库 |
| JWT_SECRET | 至少 32 字节的随机密钥 |
| ADMIN_PASSWORD | 空库首次启动时创建 admin，使用独立强密码，初始化后可移除 |

```sh
java -jar backend/target/campus-1.0.0.jar --spring.profiles.active=mysql
```

MySQL 模式不会插入演示数据。首次进入管理员后台，先创建分类、企业账号，再登录企业创建岗位并提交审核。学生自行注册。可在 IDEA 导入 backend/pom.xml，运行 dev.campus.Campus 并指定 mysql 配置。

## 实现要点与边界

- Spring MVC Controller 接收请求，Service 校验角色、资源归属和状态，MyBatis-Plus Mapper 负责分页和持久化。
- 岗位按草稿、待审核、已上架、已下架流转。驳回需要原因，编辑后回到草稿。过期岗位停止展示。
- 收藏与申请各自按学生和岗位建立唯一键。撤回后复用原行，处理时对照状态与版本号。申请与日志在同一事务内写入。
- BCrypt 密码哈希，JWT 有效期两小时。有效会话跟随单实例进程，重启需要重新登录。图片保存到本地。对外部署前需配置 HTTPS、限流、持久卷及备份，不要公开 demo 服务。

## 验证与发布

- Maven verify 运行基于 MockMvc 的集成测试，包括重复申请、跨企业访问、撤回重投、版本冲突及退出失效。
- 数据库约束测试请在另一个已建表的临时库内执行 `SOURCE sql/tests/schema_smoke.sql`。测试需要存储过程权限，数据回滚后自增编号仍会前移。
- 在 frontend 目录运行 `npm run pages` 生成静态体验版。将 dist-pages 的内容发布到 gh-pages 分支根目录。main 分支的源码更新后，需要重新构建并发布静态文件。
