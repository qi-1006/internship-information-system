import { createApp } from "vue";
import App from "./App.vue";
import "element-plus/dist/index.css";
import "./style.css";
import { ElMessage } from "element-plus";
const app = createApp(App);
app.config.errorHandler = (e) => ElMessage.error(e.message || "操作失败");
app.mount("#app");
