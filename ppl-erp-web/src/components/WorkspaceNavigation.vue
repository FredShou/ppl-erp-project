<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowRight, Document, FolderOpened, Lock, User } from '@element-plus/icons-vue'
import { canAdmin } from '../auth'
import { canReadSetting, settingsGroups } from '../settings'

defineEmits<{ navigate: [] }>()

const groups = computed(() => settingsGroups.map(({ title, defaultOpen, routes }) => ({
  title,
  defaultOpen,
  routes: routes.filter(({ meta }) => canReadSetting(meta.permission)),
})).filter(({ routes }) => routes.length))
</script>

<template>
  <nav class="erp-nav" aria-label="主导航">
    <h2 class="nav-heading">系统设置</h2>
    <details v-for="group in groups" :key="group.title" class="nav-section" :open="group.defaultOpen">
      <summary class="nav-group">
        <FolderOpened aria-hidden="true" />{{ group.title }}
        <ArrowRight class="nav-chevron" aria-hidden="true" />
      </summary>
      <ul class="nav-links">
        <li v-for="item in group.routes" :key="item.path">
          <RouterLink class="nav-link" :to="item.path" @click="$emit('navigate')">
            <Document aria-hidden="true" />{{ item.meta.title }}
          </RouterLink>
        </li>
      </ul>
    </details>

    <details v-if="canAdmin()" class="nav-section nav-admin">
      <summary class="nav-group">
        <Lock aria-hidden="true" />系统管理
        <ArrowRight class="nav-chevron" aria-hidden="true" />
      </summary>
      <RouterLink class="nav-link" to="/security" @click="$emit('navigate')">
        <User aria-hidden="true" />权限配置
      </RouterLink>
    </details>
  </nav>
</template>

<style scoped>
.erp-nav { padding: 20px 12px; }
.nav-heading { margin: 0 10px 14px; font-size: 15px; font-weight: 700; }
.nav-section + .nav-section { margin-top: 14px; }
.nav-group, .nav-link { display: flex; align-items: center; gap: 9px; }
.nav-group {
  min-height: 28px;
  padding: 0 10px;
  border-radius: 6px;
  font-size: 13px;
  font-weight: 600;
  list-style: none;
  cursor: pointer;
}
.nav-group::-webkit-details-marker { display: none; }
.nav-section[open] > .nav-group { margin-bottom: 4px; }
.nav-group svg, .nav-link svg { flex: 0 0 16px; width: 16px; height: 16px; }
.nav-group .nav-chevron { flex-basis: 12px; width: 12px; height: 12px; margin-left: auto; }
.nav-section[open] > .nav-group .nav-chevron { transform: rotate(90deg); }
.nav-links { margin: 0; padding: 0; list-style: none; }

.nav-link {
  min-height: 36px;
  padding: 0 12px 0 27px;
  border-radius: 6px;
  font-size: 14px;
  text-decoration: none;
}

.nav-group:hover, .nav-link:hover { background: rgba(125, 151, 196, .16); }
.nav-link.router-link-active { color: #fff; background: #245bda; }
.nav-admin { border-top: 1px solid rgba(125, 151, 196, .24); padding-top: 12px; }
</style>
