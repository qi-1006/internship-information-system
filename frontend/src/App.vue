<script setup>
import { ref, computed, onMounted } from "vue";
import { ElDialog, ElMessage, ElMessageBox, ElPagination } from "element-plus";
import {
  Send,
  Search,
  MapPin,
  Bookmark,
  ArrowUpRight,
  ArrowRight,
  BriefcaseBusiness,
  LogOut,
  UserRound,
  Plus,
  Layers,
  Compass,
  GraduationCap,
  Cloud,
  Orbit,
  Leaf,
  Hexagon,
  Cherry,
  Box,
  LayoutGrid,
  Check,
  Menu,
} from "lucide-vue-next";
import { api, pages } from "./api";
const user = ref(null),
  tab = ref("发现实习"),
  modal = ref(""),
  form = ref({}),
  items = ref([]),
  cats = ref([]),
  companies = ref([]),
  fav = ref([]),
  stats = ref({}),
  busy = ref(false);
const admin = computed(() => user.value?.role === "ADMIN"),
  company = computed(() => user.value?.role === "ENTERPRISE");
const prefix = computed(() => (admin.value ? "/admin" : "/enterprise"));
const tabs = computed(() =>
  admin.value
    ? ["数据概览", "岗位审核", "分类管理", "用户管理", "操作日志"]
    : company.value
      ? ["岗位管理", "收到申请", "企业资料"]
      : ["发现实习", "我的收藏", "申请记录"],
);
const q = ref({
    page: 1,
    size: 6,
    keyword: "",
    city: "",
    categoryId: "",
    sort: "",
    status: "",
  }),
  total = ref(0);
const names = {
  STUDENT: "学生",
  ENTERPRISE: "企业",
  ADMIN: "管理员",
  DRAFT: "草稿",
  PENDING: "待处理",
  PUBLISHED: "已上架",
  OFFLINE: "已下架",
  REJECTED: "已驳回",
  REVIEWING: "审核中",
  ACCEPTED: "已通过",
  WITHDRAWN: "已撤回",
  ENABLED: "正常",
  DISABLED: "已禁用",
};
const labels = {
  users: "注册用户",
  students: "学生",
  companies: "企业",
  jobs: "全部岗位",
  pending: "待审核",
  applications: "收到申请",
};
const icons = [Cloud, Orbit, Leaf, Hexagon, Layers, Cherry, Box];
const gov = computed(() => ["岗位审核", "岗位管理"].includes(tab.value));
const selected = ref({}),
  isFav = (j) => fav.value.some((x) => x.id === j.id);
const money = (j) =>
  j.salaryMin == null ? "薪资面议" : j.salaryMin + "–" + j.salaryMax + " 元/天";
const cat = (id) => cats.value.find((c) => c.id === id)?.name || "未分类";
const fail = (e) => {
  if (e?.message) ElMessage.error(e.message);
};
const editor = (title, data = {}) => {
  form.value = { ...data };
  modal.value = title;
};
let seq = 0;
async function load() {
  const run = ++seq,
    t = tab.value;
  const params = new URLSearchParams(
    Object.entries(q.value).filter(([, v]) => v !== ""),
  );
  const routes = {
    我的收藏: "/favorites",
    申请记录: "/applications",
    收到申请: "/enterprise/applications",
    用户管理: "/admin/users",
    分类管理: "/admin/categories",
    操作日志: "/admin/logs",
    数据概览: "/admin/dashboard",
    企业资料: "/enterprise/profile",
  };
  let data = await api(
    routes[t] || (gov.value ? prefix.value : "") + "/jobs?" + params,
  );
  if (run !== seq) return;
  if (t === "数据概览") stats.value = data;
  else if (t === "企业资料") form.value = { ...data };
  else {
    items.value = data.records || data;
    total.value = data.total ?? data.length;
  }
}
async function go(t, reset = true) {
  if (!user.value && t !== "发现实习") return editor("登录");
  if (reset)
    Object.assign(q.value, {
      page: 1,
      keyword: "",
      city: "",
      categoryId: "",
      status: "",
      sort: "",
    });
  tab.value = t;
  items.value = [];
  await load();
}
async function search() {
  q.value.page = 1;
  await load();
}
async function init() {
  cats.value = await api(admin.value ? "/admin/categories" : "/categories");
  if (admin.value) companies.value = await api("/admin/enterprises");
  fav.value = user.value?.role === "STUDENT" ? await api("/favorites") : [];
  await go(tabs.value[0]);
}
async function task(fn, message = "操作成功") {
  if (busy.value) return;
  busy.value = true;
  try {
    await fn();
    if (message) ElMessage.success(message);
  } catch (e) {
    fail(e);
  } finally {
    busy.value = false;
  }
}
async function login(d) {
  const r = await api("/auth/login", "POST", {
    username: d.username,
    password: d.password,
  });
  if (!pages) sessionStorage.setItem("campus", r.token);
  user.value = r.user;
  modal.value = "";
  await init();
}
async function logout() {
  try {
    await api("/auth/logout", "POST");
  } finally {
    sessionStorage.removeItem("campus");
    user.value = null;
    await init();
  }
}
function toggle(j) {
  if (!user.value) return editor("登录");
  task(async () => {
    await api("/favorites/" + j.id, isFav(j) ? "DELETE" : "PUT");
    fav.value = await api("/favorites");
    if (tab.value === "我的收藏") await load();
  }, "收藏已更新");
}
async function detail(j) {
  if (j.status !== "PUBLISHED") return;
  selected.value = await api("/jobs/" + j.id);
  editor("岗位详情");
}
function apply() {
  if (!user.value) return editor("登录");
  editor("申请实习", {
    jobId: selected.value.id,
    contactPhone: pages ? "13800000000" : user.value.phone,
    selfIntroduction: pages ? "熟悉 Java 和 SQL，希望参与业务接口开发。" : "",
  });
}
function save() {
  let d = form.value,
    t = modal.value;
  task(async () => {
    if (t === "登录") return login(d);
    if (t === "注册") {
      await api("/auth/register", "POST", d);
      return login(d);
    }
    if (t === "申请实习") {
      await api("/applications", "POST", d);
      await go("申请记录");
    }
    if (t === "编辑岗位" || t === "新建岗位") {
      if (!d.title?.trim()) throw Error("请填写岗位名称");
      for (let key of ["deadline", "salaryMin", "salaryMax", "categoryId"])
        if (d[key] === "") d[key] = null;
      await api(
        prefix.value + "/jobs" + (d.id ? "/" + d.id : ""),
        d.id ? "PUT" : "POST",
        d,
      );
    }
    if (t === "岗位分类") {
      await api(
        "/admin/categories" + (d.id ? "/" + d.id : ""),
        d.id ? "PUT" : "POST",
        d,
      );
      cats.value = await api("/admin/categories");
    }
    if (t === "创建企业") {
      await api("/admin/enterprises", "POST", d);
      companies.value = await api("/admin/enterprises");
    }
    if (t === "个人资料") {
      await api("/users/me", "PUT", d);
      user.value = await api("/users/me");
    }
    if (t === "修改密码") {
      await api("/users/me/password", "PUT", d);
      sessionStorage.removeItem("campus");
      user.value = null;
      await init();
    }
    if (t === "") await api("/enterprise/profile", "PUT", d);
    modal.value = "";
    await load();
  });
}
async function action(j, a) {
  let url = prefix.value + "/jobs/" + j.id,
    body = { version: j.version };
  if (a === "reject") {
    let r = await ElMessageBox.prompt("请说明需要修改的内容", "驳回岗位", {
      inputPattern: /\S+/,
      inputErrorMessage: "请填写原因",
    }).catch(() => null);
    if (!r) return;
    body.reason = r.value;
  }
  if (
    ["delete", "offline"].includes(a) &&
    !(await ElMessageBox.confirm(
      a === "delete" ? "确认删除该岗位？" : "确认下架该岗位？",
      "操作确认",
    ).catch(() => false))
  )
    return;
  task(async () => {
    if (a === "delete") await api(url + "?version=" + j.version, "DELETE");
    else await api(url + "/" + a, "POST", body);
    await load();
  });
}
function mutate(url, method, data) {
  task(async () => {
    await api(url, method, data);
    await load();
  });
}
async function upload(e) {
  let file = e.target.files[0];
  if (!file) return;
  const body = new FormData();
  body.append("file", file);
  form.value.coverUrl = (await api("/images", "POST", body)).url;
}
onMounted(async () => {
  if (!pages && sessionStorage.getItem("campus"))
    try {
      user.value = await api("/users/me");
    } catch {}
  await init();
});
</script>
<template>
  <header>
    <div class="wrap bar">
      <strong class="brand"
        ><i><Send :size="20" /></i>职遇 <em>Campus</em></strong
      >
      <nav>
        <button v-for="t in tabs" :class="{ on: tab === t }" @click="go(t)">
          {{ t }}
        </button>
      </nav>
      <div v-if="user" class="row">
        <button
          @click="
            editor('个人资料', {
              realName: user.realName,
              phone: user.phone,
              avatar: user.avatar,
            })
          "
        >
          <UserRound :size="16" />{{ user.realName }}</button
        ><button title="退出登录" @click="logout"><LogOut :size="17" /></button>
      </div>
      <button v-else class="primary" @click="editor('登录')">
        {{ pages ? "体验角色" : "登录 / 注册" }}<ArrowUpRight :size="16" />
      </button>
    </div>
  </header>
  <main class="wrap">
    <div class="notice row" v-if="pages">
      互动演示 · 刷新重置，请勿填写真实资料
      <button
        v-for="(role, name) in {
          student: '学生',
          company: '企业',
          admin: '管理员',
        }"
        :class="{ pill: user?.username === name }"
        @click="task(() => login({ username: name }), null)"
      >
        {{ role }}
      </button>
      <a href="https://github.com/qi-1006/internship-information-system"
        >GitHub ↗</a
      >
    </div>
    <section v-if="tab === '发现实习'" class="hero">
      <svg viewBox="0 0 480 240" aria-hidden="true">
        <circle cx="325" cy="124" r="180" fill="none" stroke="#ffffff40" />
        <circle cx="325" cy="124" r="139" fill="none" stroke="#ffffff55" />
        <path
          d="M5 215Q186 212 155 133C137 93 86 150 141 166Q214 184 280 90"
          fill="none"
          stroke="#fff"
          stroke-width="2"
          stroke-dasharray="6 7"
        />
        <g transform="rotate(-9 320 110)">
          <path d="M205 80L425 37 279 179 272 115Z" fill="#94b3fc" />
          <path d="M205 80L425 37 272 115Z" fill="white" />
          <path d="M279 179L425 37 295 124Z" fill="#283a9b" />
          <path d="M295 124L425 37 372 180Z" fill="#e9f3ff" />
        </g>
        <path
          d="M156 28l5 14 15 5-15 5-5 14-5-14-15-5 15-5zM427 126l4 11 10 3-10 4-4 10-4-10-10-4 10-3z"
          fill="#dbff86"
        />
        <circle cx="236" cy="33" r="4" fill="white" />
      </svg>
      <small>INTERNSHIP &nbsp; / &nbsp; CAMPUS</small>
      <h1>找到你的下一站<span>。</span></h1>
      <form class="search" @submit.prevent="search">
        <Search :size="21" /><input
          v-model.trim="q.keyword"
          placeholder="搜索职位或公司名称"
          aria-label="搜索岗位"
        /><button class="primary">搜索岗位</button>
      </form>
    </section>
    <div v-if="tab === '发现实习'" class="filters row">
      <button
        v-for="c in [{ id: '', name: '全部方向' }, ...cats]"
        :class="{ pill: q.categoryId === c.id }"
        @click="
          q.categoryId = c.id;
          search();
        "
      >
        {{ c.name }}
      </button>
    </div>
    <div class="between heading">
      <h2>
        {{ tab === "发现实习" ? "实习机会" : tab }}
        <small v-if="tab === '发现实习' || gov">{{ total }} 个岗位</small>
      </h2>
      <div class="row" v-if="tab === '发现实习'">
        <select v-model="q.city" @change="search" aria-label="城市">
          <option value="">全部城市</option>
          <option
            v-for="c in [
              '北京',
              '上海',
              '深圳',
              '杭州',
              '成都',
              '洛阳',
              '广州',
              '武汉',
              '郑州',
              '南京',
            ]"
          >
            {{ c }}
          </option>
        </select>
        <select v-model="q.sort" @change="search" aria-label="排序">
          <option value="">最新发布</option>
          <option value="salary">日薪从高到低</option>
        </select>
      </div>
      <div v-if="gov" class="row">
        <select v-model="q.status" @change="search">
          <option value="">全部状态</option>
          <option
            v-for="s in [
              'DRAFT',
              'PENDING',
              'PUBLISHED',
              'REJECTED',
              'OFFLINE',
            ]"
            :value="s"
          >
            {{ names[s] }}
          </option></select
        ><button class="primary" @click="editor('新建岗位')">
          <Plus :size="16" />新建岗位
        </button>
      </div>
      <button
        class="primary"
        v-if="tab === '分类管理'"
        @click="editor('岗位分类')"
      >
        新增分类
      </button>
      <button
        class="primary"
        v-if="tab === '用户管理'"
        @click="editor('创建企业')"
      >
        创建企业
      </button>
    </div>
    <div class="grid" v-if="['发现实习', '我的收藏'].includes(tab)">
      <article
        v-for="j in items"
        :key="j.id"
        @click="detail(j)"
        @keydown.enter.self="detail(j)"
        tabindex="0"
      >
        <div class="between">
          <div class="row">
            <i :class="'logo l' + (j.enterpriseId % 7)"
              ><component :is="icons[(j.enterpriseId || 0) % 7]" /></i
            >{{ j.companyName || "已失效" }}
          </div>
          <button
            class="mark"
            :title="isFav(j) ? '取消收藏' : '收藏岗位'"
            @click.stop="toggle(j)"
          >
            <Bookmark :size="20" :fill="isFav(j) ? '#4962ef' : 'none'" />
          </button>
        </div>
        <h3>{{ j.title }}</h3>
        <div class="row">
          <span
            v-for="s in [cat(j.categoryId), j.workType, j.education].filter(
              Boolean,
            )"
            class="tag"
            >{{ s }}</span
          >
        </div>
        <div class="between bottom">
          <span class="row"><MapPin :size="15" />{{ j.city }}</span
          ><b>{{ money(j) }}</b>
        </div>
      </article>
    </div>
    <section v-else-if="tab === '数据概览'">
      <div class="grid">
        <div class="panel" v-for="(name, key) in labels">
          {{ name }}
          <h1>{{ stats[key] || 0 }}</h1>
        </div>
      </div>
      <div class="panel">
        <h3>各方向岗位数量</h3>
        <div v-for="c in stats.counts" class="row meter">
          {{ cat(c.cid) }}
          <div :style="{ width: (c.total / stats.jobs) * 65 + '%' }"></div>
          {{ c.total }}
        </div>
      </div>
    </section>
    <section v-else-if="tab === '企业资料'" class="panel fields">
      <label
        v-for="(label, key) in {
          companyName: '公司名称',
          industry: '行业',
          address: '地址',
          contactName: '联系人',
          contactPhone: '电话',
          introduction: '企业介绍',
        }"
        >{{ label }}<input v-model="form[key]" /></label
      ><button class="primary" @click="save">保存资料</button>
    </section>
    <div v-else class="panel list">
      <div class="between entry" v-for="r in items">
        <template v-if="gov"
          ><div>
            <strong>{{ r.title }}</strong>
            <p>
              {{ r.companyName }} · {{ r.city }} · {{ money(r) }}
              {{ r.auditComment }}
            </p>
          </div>
          <div class="row">
            <span class="tag">{{
              r.status === "PENDING" ? "待审核" : names[r.status]
            }}</span>
            <button
              @click="
                selected = r;
                editor('岗位详情');
              "
            >
              查看
            </button>
            <template v-if="admin && r.status === 'PENDING'"
              ><button class="primary" @click="action(r, 'approve')">
                通过</button
              ><button @click="action(r, 'reject')">驳回</button></template
            >
            <button
              v-if="r.status === 'PUBLISHED'"
              @click="action(r, 'offline')"
            >
              下架
            </button>
            <template v-if="!['PUBLISHED', 'PENDING'].includes(r.status)"
              ><button @click="editor('编辑岗位', r)">编辑</button
              ><button @click="action(r, 'delete')">删除</button
              ><button
                v-if="r.status === 'DRAFT'"
                class="primary"
                @click="action(r, 'submit')"
              >
                提交审核
              </button></template
            >
          </div></template
        >
        <template v-else-if="r.application">
          <div>
            <strong>{{ r.title }}</strong>
            <p>{{ r.studentName }} · {{ r.application.contactPhone }}</p>
            {{ r.application.selfIntroduction }}
          </div>
          <div class="row">
            <span class="tag">{{ names[r.application.status] }}</span>
            <button
              v-if="!company && r.application.status === 'PENDING'"
              @click="
                mutate(
                  '/applications/' + r.application.id + '/withdraw',
                  'PATCH',
                  { version: r.application.version },
                )
              "
            >
              撤回
            </button>
            <template v-if="company"
              ><button
                class="primary"
                v-for="s in r.application.status === 'PENDING'
                  ? ['REVIEWING']
                  : r.application.status === 'REVIEWING'
                    ? ['ACCEPTED', 'REJECTED']
                    : []"
                @click="
                  mutate(
                    '/enterprise/applications/' + r.application.id,
                    'PATCH',
                    { version: r.application.version, status: s },
                  )
                "
              >
                {{
                  { REVIEWING: "开始审核", ACCEPTED: "录用", REJECTED: "拒绝" }[
                    s
                  ]
                }}
              </button></template
            >
          </div>
        </template>
        <template v-else-if="tab === '分类管理'"
          ><strong>{{ r.name }}</strong>
          <div class="row">
            {{ names[r.status]
            }}<button @click="editor('岗位分类', r)">编辑</button
            ><button @click="mutate('/admin/categories/' + r.id, 'DELETE')">
              删除
            </button>
          </div></template
        >
        <template v-else-if="tab === '用户管理'"
          ><strong>{{ r.realName }} · {{ r.username }}</strong>
          <div class="row">
            {{ names[r.role] }} · {{ names[r.status]
            }}<button
              v-if="r.id !== user.id"
              @click="
                mutate('/admin/users/' + r.id + '/status', 'PATCH', {
                  status: r.status === 'ENABLED' ? 'DISABLED' : 'ENABLED',
                })
              "
            >
              {{ r.status === "ENABLED" ? "禁用" : "启用" }}
            </button>
          </div></template
        >
        <template v-else
          ><strong>{{ r.action }} · {{ r.targetType }} #{{ r.targetId }}</strong
          >用户 #{{ r.actorId }} ·
          {{ r.createdAt?.replace("T", " ") }} UTC</template
        >
      </div>
    </div>
    <p
      class="empty"
      v-if="!items.length && !['企业资料', '数据概览'].includes(tab)"
    >
      暂无相关记录
    </p>
    <ElPagination
      v-if="gov || tab === '发现实习'"
      v-model:current-page="q.page"
      :page-size="q.size"
      :total="total"
      layout="prev, pager, next"
      hide-on-single-page
      @current-change="load"
    />

    <ElDialog
      :model-value="!!modal"
      @close="modal = ''"
      :title="modal"
      width="min(540px,94vw)"
      top="6vh"
      destroy-on-close
    >
      <template v-if="modal === '岗位详情'">
        <img
          v-if="selected.coverUrl?.startsWith('/api/v1/images/')"
          :src="selected.coverUrl"
          style="width: 100%; max-height: 190px; object-fit: cover"
        />
        <h2>{{ selected.title }}</h2>
        <b>{{ money(selected) }}</b>
        <p>
          {{ selected.companyName }} · {{ selected.city }} ·
          {{ selected.workType }}
        </p>
        <h4>岗位职责</h4>
        <p>{{ selected.description }}</p>
        <h4>任职要求</h4>
        <p>{{ selected.education }} {{ selected.requirements }}</p>
        <p>{{ selected.benefits }}</p>
        <p>申请截止 {{ selected.deadline }}</p>
        <div class="row" v-if="!company && !admin">
          <button class="primary" @click="apply">
            申请实习 <ArrowRight :size="16" /></button
          ><button @click="toggle(selected)">
            {{ isFav(selected) ? "取消收藏" : "收藏岗位" }}
          </button>
        </div>
      </template>
      <form v-else class="fields" @submit.prevent="save">
        <template v-if="pages && modal === '登录'"
          ><p>选择体验身份，无需真实账号</p>
          <button
            type="button"
            v-for="(name, key) in {
              student: '学生',
              company: '企业',
              admin: '管理员',
            }"
            @click="task(() => login({ username: key }), null)"
          >
            {{ name }}
          </button></template
        >
        <template v-else>
          <template v-if="['登录', '注册', '创建企业'].includes(modal)"
            ><label
              >账号<input
                required
                v-model.trim="form.username"
                autocomplete="username"
            /></label>
            <label
              >密码<input
                required
                type="password"
                minlength="8"
                v-model="form.password"
                placeholder="至少 8 位"
            /></label>
            <label v-if="modal === '注册'"
              >姓名<input required v-model="form.realName"
            /></label>
            <label v-if="modal === '创建企业'"
              >企业名称<input required v-model="form.companyName"
            /></label>
            <button
              type="button"
              v-if="modal !== '创建企业'"
              @click="editor(modal === '登录' ? '注册' : '登录')"
            >
              {{ modal === "登录" ? "注册学生账号" : "返回登录" }}
            </button></template
          >
          <template v-else-if="modal === '个人资料'"
            ><label>姓名<input v-model="form.realName" /></label
            ><label>手机<input v-model="form.phone" /></label
            ><button type="button" @click="editor('修改密码')">
              修改密码
            </button></template
          >
          <template v-else-if="modal === '修改密码'"
            ><label
              >原密码<input type="password" v-model="form.oldPassword" /></label
            ><label
              >新密码<input type="password" v-model="form.newPassword" /></label
          ></template>
          <template v-else-if="modal === '申请实习'"
            ><label
              >联系电话<input
                v-model="form.contactPhone"
                required
                pattern="1[3-9][0-9]{9}" /></label
            ><label
              >自我介绍<textarea
                required
                v-model="form.selfIntroduction"
                maxlength="2000"
              ></textarea></label
          ></template>
          <template v-else-if="modal === '岗位分类'"
            ><label>分类名称<input v-model="form.name" required /></label
            ><select v-model="form.status">
              <option value="ENABLED">启用</option>
              <option value="DISABLED">禁用</option>
            </select></template
          >
          <template v-else>
            <label v-if="admin && !form.id"
              >企业<select required v-model="form.enterpriseId">
                <option v-for="c in companies" :value="c.id">
                  {{ c.companyName }}
                </option>
              </select></label
            >
            <label>岗位名称<input required v-model="form.title" /></label>
            <label
              >分类<select v-model="form.categoryId">
                <option v-for="c in cats" :value="c.id">{{ c.name }}</option>
              </select></label
            >
            <div class="pair">
              <label
                v-for="(label, key) in {
                  city: '城市',
                  workType: '出勤要求',
                  salaryMin: '最低日薪',
                  salaryMax: '最高日薪',
                  education: '学历',
                  deadline: '截止日期',
                }"
                >{{ label
                }}<input
                  v-model="form[key]"
                  :type="
                    key === 'deadline'
                      ? 'date'
                      : key.startsWith('salary')
                        ? 'number'
                        : 'text'
                  "
                  min="0"
              /></label>
            </div>
            <label
              v-for="(label, key) in {
                description: '岗位职责',
                requirements: '任职要求',
                benefits: '福利',
              }"
              >{{ label }}<textarea v-model="form[key]"></textarea>
            </label>
            <label v-if="!pages"
              >岗位配图（PNG / JPEG，2 MB 以内）<input
                type="file"
                accept="image/jpeg,image/png"
                @change="upload"
            /></label>
          </template>
          <button class="primary" :disabled="busy">
            {{
              modal.endsWith("岗位")
                ? "保存草稿"
                : modal === "登录" || modal === "注册"
                  ? modal
                  : "确认提交"
            }}
          </button></template
        >
      </form></ElDialog
    >
  </main>
  <footer>职遇 Campus &nbsp; · &nbsp; 校园实习信息平台</footer>
</template>
