import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import App from './App.vue'
import router from './router'
import { accessDirective } from './app/permission'
import './styles/aura.css'
import './styles/aura-element.css'
import './styles/aura-list.css'
import './styles/layout.css'
import './styles/gb-player.css'
import './styles/gb-playback.css'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })
app.directive('access', accessDirective)
app.mount('#app')
