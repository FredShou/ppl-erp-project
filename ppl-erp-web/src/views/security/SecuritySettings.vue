<script setup lang="ts">
import { ref } from 'vue'
import { ElTabs, ElTabPane } from 'element-plus'
import Users from './Users.vue'
import PermissionEntries from './PermissionEntries.vue'
import Sessions from './Sessions.vue'

const tab = ref('users')
const focusedUser = ref<number>()

function showUser(id: number) {
  focusedUser.value = id
  tab.value = 'users'
}
</script>

<template>
  <section aria-labelledby="security-title">
    <h1 id="security-title">权限配置</h1>
    <ElTabs v-model="tab" class="security-tabs">
      <ElTabPane name="users" label="用户管理">
        <Users :active="tab === 'users'" v-model:focused-user="focusedUser" />
      </ElTabPane>
      <ElTabPane name="roles" label="角色 / 安全设置" lazy>
        <PermissionEntries section="roles" :active="tab === 'roles'" @show-user="showUser" />
      </ElTabPane>
      <ElTabPane name="groups" label="用户组" lazy>
        <PermissionEntries section="groups" :active="tab === 'groups'" @show-user="showUser" />
      </ElTabPane>
      <ElTabPane name="sessions" label="在线会话" lazy><Sessions :active="tab === 'sessions'" /></ElTabPane>
    </ElTabs>
  </section>
</template>

<style scoped>
h1 { margin: 0 0 16px; font-size: 25px; }
.security-tabs :deep(.el-tabs__header) { margin-bottom: 18px; }
.security-tabs :deep(.el-tabs__content) { overflow: visible; }
</style>
