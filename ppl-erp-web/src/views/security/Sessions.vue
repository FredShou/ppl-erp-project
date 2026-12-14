<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElAlert, ElButton, ElMessage, ElMessageBox, ElPagination, ElTable, ElTableColumn, ElTag, vLoading } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { securityApi } from '../../api/security'
import type { LoginSession } from '../../api/security'
import { canSuperAdmin } from '../../auth'

const props = defineProps<{ active: boolean }>()
const records = ref<LoginSession[]>([])
const page = ref(1)
const total = ref(0)
const loading = ref(false)
const revoking = ref(false)
const error = ref('')
const dateFormat = new Intl.DateTimeFormat('zh-CN', {
  dateStyle: 'short', timeStyle: 'medium', timeZone: 'Asia/Shanghai',
})

async function load() {
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    let result = await securityApi.sessions(page.value)
    const lastPage = Math.max(1, Math.ceil(result.total / 20))
    if (page.value > lastPage) {
      page.value = lastPage
      result = await securityApi.sessions(page.value)
    }
    records.value = result.records
    total.value = result.total
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '会话加载失败'
  } finally {
    loading.value = false
  }
}

async function revoke(session: LoginSession) {
  if (!canRevoke(session) || revoking.value || loading.value) return
  revoking.value = true
  try {
    if (!await ElMessageBox.confirm(`结束「${session.username}」的这次登录会话？`, '结束会话', {
      type: 'warning', confirmButtonText: '结束会话', cancelButtonText: '取消',
    }).then(() => true, () => false)) return
    await securityApi.revokeSession(session.id)
    ElMessage.success('会话已结束')
    await load()
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '结束会话失败'
  } finally {
    revoking.value = false
  }
}

function canRevoke(session: LoginSession) {
  return !session.current && !session.superAdministrator && (!session.administrator || canSuperAdmin())
}
watch(() => props.active, (active) => { if (active) void load() }, { immediate: true })
</script>

<template>
  <section class="security-panel" aria-label="在线会话">
    <div class="security-heading">
      <h2>在线会话</h2>
      <ElButton :icon="Refresh" :loading="loading" :disabled="revoking" @click="load">刷新</ElButton>
    </div>
    <ElAlert v-if="error" class="security-feedback" :title="error" type="error" :closable="false" show-icon />
    <ElTable v-loading="loading" :data="records" row-key="id" empty-text="暂无在线会话">
      <ElTableColumn label="用户名" min-width="136" show-overflow-tooltip>
        <template #default="{ row }">
          {{ row.username }} <ElTag v-if="row.current" size="small" type="success">当前会话</ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn label="浏览器客户端" prop="client" min-width="160" show-overflow-tooltip />
      <ElTableColumn label="IP 地址" prop="ip" min-width="120" show-overflow-tooltip />
      <ElTableColumn label="登录时间" min-width="156">
        <template #default="{ row }">{{ dateFormat.format(new Date(row.createdAt)) }}</template>
      </ElTableColumn>
      <ElTableColumn label="最后活动（北京时间）" min-width="173">
        <template #default="{ row }">{{ dateFormat.format(new Date(row.lastAccessAt)) }}</template>
      </ElTableColumn>
      <ElTableColumn label="操作" width="102">
        <template #default="{ row }">
          <ElButton v-if="canRevoke(row as LoginSession)" type="danger" link :disabled="revoking"
                    @click="revoke(row as LoginSession)">结束会话</ElButton>
        </template>
      </ElTableColumn>
    </ElTable>
    <ElPagination v-if="total > 20" class="security-pager" small layout="prev, pager, next" :disabled="loading || revoking"
                  :page-size="20" :total="total" v-model:current-page="page" @current-change="load" />
  </section>
</template>

<style scoped src="./security.css"></style>
