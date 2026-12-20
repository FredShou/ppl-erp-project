<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  ElButton, ElConfigProvider, ElDialog, ElDrawer, ElDropdown, ElDropdownItem, ElDropdownMenu, ElMessage, ElMessageBox,
} from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { Menu, ArrowRight, ArrowDown, User, Fold, Expand } from '@element-plus/icons-vue'
import pplIcon from './assets/ppl-icon.png'
import { clearIdentity, identity, logout } from './auth'
import PasswordChangeForm from './components/PasswordChangeForm.vue'
import WorkspaceNavigation from './components/WorkspaceNavigation.vue'
import { clearAllUnsavedChanges, hasAnyUnsavedChanges } from './unsavedChanges'

const route = useRoute()
const router = useRouter()
const sidebarCollapsed = ref(false)
const mobileNavigation = ref(false)

const passwordOpen = ref(false)
const passwordSaving = ref(false)

function onBeforeUnload(event: BeforeUnloadEvent) {
  if (!hasAnyUnsavedChanges.value) return
  event.preventDefault()
  event.returnValue = ''
}

onMounted(() => {
  window.addEventListener('beforeunload', onBeforeUnload)
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', onBeforeUnload)
})

watch(
  () => identity.value?.username,
  (nextUsername, prevUsername) => {
    if (!nextUsername || (prevUsername && nextUsername !== prevUsername)) {
      clearAllUnsavedChanges()
    }
  },
)

async function accountCommand(command: string) {
  if (command === 'password') {
    passwordOpen.value = true
    return
  }
  if (hasAnyUnsavedChanges.value) {
    try {
      await ElMessageBox.confirm(
        '当前有未保存的编辑内容，退出登录后将丢失，确定继续退出吗？',
        '未保存提示',
        { type: 'warning', confirmButtonText: '确定退出', cancelButtonText: '取消' },
      )
    } catch {
      return
    }
  }
  try {
    await logout()
    clearAllUnsavedChanges()
    mobileNavigation.value = false
    await router.replace({ name: 'login' })
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '退出失败')
  }
}

async function passwordChanged() {
  passwordOpen.value = false
  clearIdentity()
  ElMessage.success('密码已修改，请使用新密码登录')
  await router.replace({ name: 'login' })
}
</script>

<template>
  <ElConfigProvider :locale="zhCn">
    <RouterView v-if="route.name === 'login' || route.name === 'change-password'" />
    <div v-else-if="identity" :key="identity.username" class="erp-shell" :class="{ 'erp-shell--sidebar-collapsed': sidebarCollapsed }">
      <aside v-show="!sidebarCollapsed" id="erp-sidebar" class="erp-sidebar">
        <RouterLink to="/" class="brand" aria-label="PPL ERP 首页">
          <img class="brand-icon" :src="pplIcon" alt="" width="32" height="32" />
          PPL ERP
        </RouterLink>
        <WorkspaceNavigation />
      </aside>

      <ElDrawer v-model="mobileNavigation" title="PPL ERP" direction="ltr" size="min(240px, 85vw)">
        <template #header>
          <span class="drawer-brand">
            <img class="brand-icon" :src="pplIcon" alt="" width="32" height="32" />
            PPL ERP
          </span>
        </template>
        <WorkspaceNavigation @navigate="mobileNavigation = false" />
      </ElDrawer>

      <div class="erp-workspace">
        <header class="erp-header">
          <button class="menu-button sidebar-toggle" type="button" aria-controls="erp-sidebar"
                  :aria-expanded="!sidebarCollapsed"
                  @click="sidebarCollapsed = !sidebarCollapsed">
            <Expand v-if="sidebarCollapsed" aria-hidden="true" />
            <Fold v-else aria-hidden="true" />
            {{ sidebarCollapsed ? '展开侧栏' : '收起侧栏' }}
          </button>
          <button class="menu-button mobile-menu-button" type="button" aria-label="打开导航"
                  @click="mobileNavigation = true">
            <Menu aria-hidden="true" />
          </button>
          <nav class="breadcrumbs" aria-label="当前位置">
            <template v-if="route.meta.settings">
              <span class="settings-crumb">系统设置</span><ArrowRight class="settings-crumb" aria-hidden="true" />
            </template>
            <template v-if="route.meta.category">
              <span class="category-crumb">{{ route.meta.category }}</span><ArrowRight class="category-crumb" aria-hidden="true" />
            </template>
            <span aria-current="page">{{ route.meta.title }}</span>
          </nav>
          <ElDropdown class="account-menu" trigger="click" @command="accountCommand">
            <ElButton text :icon="User" :title="identity.username" class="account-button">
              <span class="account-name">{{ identity.displayName }}</span>
              <ArrowDown class="account-arrow" aria-hidden="true" />
            </ElButton>
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem command="password">修改密码</ElDropdownItem>
                <ElDropdownItem command="logout" divided>退出登录</ElDropdownItem>
              </ElDropdownMenu>
            </template>
          </ElDropdown>
        </header>
        <main class="erp-main">
          <RouterView v-slot="{ Component }">
            <KeepAlive :include="['SampleOrders']">
              <component :is="Component" />
            </KeepAlive>
          </RouterView>
        </main>
      </div>

      <ElDialog v-model="passwordOpen" title="修改密码" width="min(460px, 92vw)" :close-on-click-modal="!passwordSaving"
                :close-on-press-escape="!passwordSaving" :show-close="!passwordSaving">
        <PasswordChangeForm v-if="passwordOpen" v-model:saving="passwordSaving" @changed="passwordChanged">
          <template #secondary>
            <ElButton :disabled="passwordSaving" @click="passwordOpen = false">取消</ElButton>
          </template>
        </PasswordChangeForm>
      </ElDialog>
    </div>
  </ElConfigProvider>
</template>

<style scoped>
.account-menu { flex-shrink: 0; margin-left: auto; }
.account-name { max-width: 145px; overflow: hidden; text-overflow: ellipsis; }
.account-arrow { width: 12px; margin-left: 6px; }
@media (max-width: 420px) {
  .account-button.is-text { padding-inline: 6px; }
  .account-name { max-width: 60px; }
  .breadcrumbs .settings-crumb { display: none; }
}
@media (max-width: 360px) {
  .breadcrumbs .category-crumb { display: none; }
}
</style>
