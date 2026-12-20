<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowRight, Document, FolderOpened, Lock, User } from '@element-plus/icons-vue'
import { canAdmin } from '../auth'
import { businessGroups, canReadSetting, settingsGroups } from '../settings'
import { hasAnyRouteUnsaved, isRouteUnsaved } from '../unsavedChanges'

defineEmits<{ navigate: [] }>()

function hasGroupUnsaved(routes: readonly { path: string }[]): boolean {
  return hasAnyRouteUnsaved(routes.map((route) => route.path))
}

const catalogGroups = computed(() => businessGroups.map(({ title, defaultOpen, routes }) => ({
  title,
  defaultOpen,
  routes: routes.filter(({ meta }) => canReadSetting(meta.permission)),
})).filter(({ routes }) => routes.length))

const groups = computed(() => settingsGroups.map(({ title, defaultOpen, routes }) => ({
  title,
  defaultOpen,
  routes: routes.filter(({ meta }) => canReadSetting(meta.permission)),
})).filter(({ routes }) => routes.length))
</script>

<template>
  <nav class="erp-nav" aria-label="主导航">
    <template v-if="catalogGroups.length">
      <h2 class="nav-heading">目录</h2>
      <details v-for="group in catalogGroups" :key="group.title" class="nav-section" :open="group.defaultOpen">
        <summary class="nav-group">
          <FolderOpened aria-hidden="true" />
          <span class="nav-label">{{ group.title }}</span>
          <span
            v-if="hasGroupUnsaved(group.routes)"
            class="nav-dirty-dot nav-dirty-dot--group"
            title="有未保存的编辑内容"
            aria-label="有未保存的编辑内容"
          />
          <ArrowRight class="nav-chevron" aria-hidden="true" />
        </summary>
        <ul class="nav-links">
          <li v-for="item in group.routes" :key="item.path">
            <RouterLink class="nav-link" :to="item.path" @click="$emit('navigate')">
              <Document aria-hidden="true" />
              <span class="nav-label">{{ item.meta.title }}</span>
              <span
                v-if="isRouteUnsaved(item.path)"
                class="nav-dirty-dot"
                title="有未保存的编辑内容"
                aria-label="有未保存的编辑内容"
              />
            </RouterLink>
          </li>
        </ul>
      </details>
    </template>

    <template v-if="groups.length">
      <h2 class="nav-heading" :class="{ 'nav-heading--spaced': catalogGroups.length }">系统设置</h2>
      <details v-for="group in groups" :key="group.title" class="nav-section" :open="group.defaultOpen">
        <summary class="nav-group">
          <FolderOpened aria-hidden="true" />
          <span class="nav-label">{{ group.title }}</span>
          <span
            v-if="hasGroupUnsaved(group.routes)"
            class="nav-dirty-dot nav-dirty-dot--group"
            title="有未保存的编辑内容"
            aria-label="有未保存的编辑内容"
          />
          <ArrowRight class="nav-chevron" aria-hidden="true" />
        </summary>
        <ul class="nav-links">
          <li v-for="item in group.routes" :key="item.path">
            <RouterLink class="nav-link" :to="item.path" @click="$emit('navigate')">
              <Document aria-hidden="true" />
              <span class="nav-label">{{ item.meta.title }}</span>
              <span
                v-if="isRouteUnsaved(item.path)"
                class="nav-dirty-dot"
                title="有未保存的编辑内容"
                aria-label="有未保存的编辑内容"
              />
            </RouterLink>
          </li>
        </ul>
      </details>
    </template>

    <details v-if="canAdmin()" class="nav-section nav-admin">
      <summary class="nav-group">
        <Lock aria-hidden="true" />
        <span class="nav-label">系统管理</span>
        <span
          v-if="isRouteUnsaved('/security')"
          class="nav-dirty-dot nav-dirty-dot--group"
          title="有未保存的编辑内容"
          aria-label="有未保存的编辑内容"
        />
        <ArrowRight class="nav-chevron" aria-hidden="true" />
      </summary>
      <RouterLink class="nav-link" to="/security" @click="$emit('navigate')">
        <User aria-hidden="true" />
        <span class="nav-label">权限配置</span>
        <span
          v-if="isRouteUnsaved('/security')"
          class="nav-dirty-dot"
          title="有未保存的编辑内容"
          aria-label="有未保存的编辑内容"
        />
      </RouterLink>
    </details>
  </nav>
</template>

<style scoped>
.erp-nav { padding: 20px 12px; }
.nav-heading { margin: 0 10px 14px; font-size: 15px; font-weight: 700; }
.nav-heading--spaced { margin-top: 20px; padding-top: 14px; border-top: 1px solid rgba(125, 151, 196, .24); }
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
.nav-label { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.nav-dirty-dot {
  flex: none;
  width: 8px;
  height: 8px;
  margin-left: auto;
  border-radius: 50%;
  background: #ef4444;
  box-shadow: 0 0 0 2px rgba(239, 68, 68, .28);
}
.nav-dirty-dot--group { margin-left: 0; }
.nav-section[open] > .nav-group .nav-dirty-dot--group { display: none; }
.nav-link.router-link-active .nav-dirty-dot {
  box-shadow: 0 0 0 2px rgba(255, 255, 255, .45);
}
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
