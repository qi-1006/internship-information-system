# 职遇 Campus 接口与数据设计

根地址 `/api/v1`。除文件上传外，请求体使用 JSON。带身份的请求使用 `Authorization: Bearer <token>`。正常写入返回 HTTP 200，部分写操作不返回正文。失败时优先读取 `message`。400 表示字段或状态不合法，401 要求登录，403 拒绝越权，404 记录不存在或失效，409 表示约束或版本冲突。

## 账号与公开浏览

| 方法与资源 | 输入或返回 |
| --- | --- |
| POST /auth/register | username、password、realName。角色固定为学生 |
| POST /auth/login | username、password。返回 token 和 user |
| POST /auth/logout | 撤销当前会话 |
| GET /users/me | 当前用户，不含密码哈希 |
| PUT /users/me | realName、phone、avatar |
| PUT /users/me/password | oldPassword、newPassword。所有会话失效 |
| GET /categories | 已启用分类 |
| GET /enterprises/{id} | 公开企业资料，隐藏联系人和电话 |
| GET /jobs | keyword、categoryId、city、sort、page、size。sort=salary 按最高日薪降序，size 上限 100 |
| GET /jobs/{id} | 公开岗位详情 |
| POST /images | 管理员或企业，multipart/form-data 的 file 字段，JPEG 或 PNG，最大 2 MB |
| GET /images/{name} | 读取上传后生成的 PNG |

## 学生

| 方法与资源 | 规则 |
| --- | --- |
| GET /favorites | 当前学生收藏的岗位 |
| PUT /favorites/{jobId} | 已收藏时重复调用仍保留一条 |
| DELETE /favorites/{jobId} | 删除本人关联 |
| POST /applications | jobId、contactPhone、selfIntroduction |
| GET /applications | 申请列表，每项含 application、title、studentName |
| PATCH /applications/{id}/withdraw | version。仅允许撤回本人待处理申请 |

## 企业与平台

下表的 S 表示 enterprise 或 admin，服务端核对路径与真实角色。岗位草稿必须有 title，管理员代建还要指定 enterpriseId。保存和列表返回版本号，修改、审核、删除均使用读取到的最新 version，禁止客户端自行递增。

| 方法与资源 | 规则 |
| --- | --- |
| GET /S/jobs | 支持公开列表的参数和 status，企业限本人 |
| POST /S/jobs | 创建草稿 |
| PUT /S/jobs/{id} | 完整表单与 version，保存为草稿 |
| DELETE /S/jobs/{id}?version=1 | 逻辑删除草稿、已下架或驳回岗位 |
| POST /S/jobs/{id}/submit | version，提交审核 |
| POST /S/jobs/{id}/offline | version，下架已发布岗位 |
| POST /admin/jobs/{id}/approve | version，通过并发布 |
| POST /admin/jobs/{id}/reject | version、reason，驳回 |
| GET /enterprise/profile | 查询本企业资料 |
| PUT /enterprise/profile | companyName、industry、address、contactName、contactPhone、introduction |
| GET /enterprise/applications | 仅本企业岗位且未撤回的申请 |
| PATCH /enterprise/applications/{id} | version、status、enterpriseRemark。PENDING → REVIEWING → ACCEPTED 或 REJECTED |
| GET /admin/dashboard | 角色及岗位统计，counts 按分类聚合 |
| GET /admin/users | 账号列表 |
| PATCH /admin/users/{id}/status | status 为 ENABLED 或 DISABLED |
| GET /admin/enterprises | 企业列表 |
| POST /admin/enterprises | username、password、companyName |
| GET /admin/categories | 含停用分类 |
| POST /admin/categories | name、sortOrder、status |
| PUT /admin/categories/{id} | 修改分类 |
| DELETE /admin/categories/{id} | 有岗位引用时禁止删除 |
| GET /admin/logs | 最近 100 条操作日志 |

岗位表单示例

```json
{
  "title": "Java 开发实习生",
  "city": "洛阳",
  "categoryId": 1,
  "salaryMin": 160,
  "salaryMax": 220,
  "workType": "每周 3 天",
  "education": "本科",
  "description": "开发业务接口与自动化测试",
  "requirements": "熟悉 Java 和关系型数据库",
  "deadline": "2099-01-01"
}
```

## 数据关系

```mermaid
erDiagram
    sys_user ||--o| enterprise_profile : owns
    enterprise_profile ||--o{ internship_job : publishes
    job_category o|--o{ internship_job : groups
    sys_user ||--o{ job_favorite : saves
    internship_job ||--o{ job_favorite : attracts
    sys_user ||--o{ job_application : submits
    internship_job ||--o{ job_application : receives
    sys_user ||--o{ operation_log : performs
```

企业归属沿 job_application.job_id → internship_job.enterprise_id → enterprise_profile.user_id 判断。学生编号直接来自登录会话。一个学生在同一岗位只能保有一行申请记录，撤回再投刷新提交时间并递增版本。
